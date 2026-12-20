package com.bravia.remote

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bravia.remote.data.Prefs
import com.bravia.remote.data.SavedTv
import com.bravia.remote.model.AppShortcut
import com.bravia.remote.model.Appearance
import com.bravia.remote.model.Capabilities
import com.bravia.remote.model.CapabilityResolver
import com.bravia.remote.model.Key
import com.bravia.remote.model.LayoutConfig
import com.bravia.remote.model.NamedLayout
import com.bravia.remote.model.TvApp
import com.bravia.remote.net.BraviaClient
import com.bravia.remote.net.BraviaException
import com.bravia.remote.net.Kind
import com.bravia.remote.net.Ssdp
import com.bravia.remote.net.Wol
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Link { NONE, CONNECTING, ONLINE, STANDBY, AUTH_ERROR, UNREACHABLE }

data class TvState(
    val ip: String = "",
    val psk: String = "",
    val mac: String = "",
    val model: String = "",
    val link: Link = Link.NONE,
    val detail: String = "",
    val caps: Capabilities = Capabilities(),
)

data class DiscoveredTv(val ip: String, val name: String)

data class Discovery(
    val searching: Boolean = false,
    val results: List<DiscoveredTv> = emptyList(),
    val searched: Boolean = false,
    val error: String? = null,
)

private const val UNREACHABLE_TEXT =
    "The TV isn't answering. It may be fully off, on another network, or the IP address changed."
private const val AUTH_TEXT =
    "The TV rejected the Pre-Shared Key. On the TV: Settings > Network > Home network setup > IP control."
private const val STANDBY_TEXT = "The TV is in standby. Power it on to use the other keys."

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)

    val appearance: StateFlow<Appearance> =
        prefs.appearance.stateIn(viewModelScope, SharingStarted.Eagerly, Appearance())
    val layout: StateFlow<LayoutConfig> =
        prefs.layout.stateIn(viewModelScope, SharingStarted.Eagerly, LayoutConfig())
    val namedLayouts: StateFlow<List<NamedLayout>> =
        prefs.namedLayouts.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _tv = MutableStateFlow(TvState())
    val tv: StateFlow<TvState> = _tv.asStateFlow()

    private val _disc = MutableStateFlow(Discovery())
    val discovery: StateFlow<Discovery> = _disc.asStateFlow()

    private val _msg = MutableSharedFlow<String>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val messages: SharedFlow<String> = _msg.asSharedFlow()

    /** null until saved settings are read; true when no TV has been set up yet. */
    val needsSetup = MutableStateFlow<Boolean?>(null)

    private var client: BraviaClient? = null
    private var capsLoaded = false

    init {
        viewModelScope.launch {
            val saved = prefs.tv.first()
            needsSetup.value = saved.ip.isBlank()
            if (saved.ip.isNotBlank()) {
                _tv.update { it.copy(ip = saved.ip, psk = saved.psk, mac = saved.mac, model = saved.model) }
                connectInternal(saved.ip, saved.psk)
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(7000)
                poll()
            }
        }
    }

    private fun say(text: String) {
        _msg.tryEmit(text)
    }

    private fun setLink(link: Link, detail: String) {
        _tv.update { it.copy(link = link, detail = detail) }
    }

    // ---- connection ------------------------------------------------------------------------

    fun connect(ip: String, psk: String) {
        val cleanIp = ip.trim().removePrefix("http://").trimEnd('/')
        if (cleanIp.isBlank()) {
            say("Enter the TV's IP address first.")
            return
        }
        viewModelScope.launch {
            connectInternal(cleanIp, psk.trim())
            needsSetup.value = false
            say(summary(_tv.value))
        }
    }

    private fun summary(s: TvState): String = when (s.link) {
        Link.ONLINE -> {
            val keys = if (s.caps.listFromTv) "${s.caps.listSize} remote codes read from the TV"
            else "the TV gave no code list, using Sony's standard codes (unverified)"
            val apps = if (s.caps.appsSupported == true) "${s.caps.apps.size} apps available" else "app launching not available"
            "Connected: $keys; $apps."
        }
        Link.STANDBY -> "Reachable, but the TV is in standby."
        Link.AUTH_ERROR -> AUTH_TEXT
        Link.UNREACHABLE -> UNREACHABLE_TEXT
        else -> s.detail
    }

    private suspend fun connectInternal(ip: String, psk: String) {
        val c = BraviaClient(ip, psk)
        client = c
        capsLoaded = false
        _tv.update { it.copy(ip = ip, psk = psk, link = Link.CONNECTING, detail = "Contacting the TV...", caps = Capabilities()) }
        try {
            val info = c.interfaceInfo()
            val name = info.modelName.ifBlank { info.productName }
            if (name.isNotBlank()) _tv.update { it.copy(model = name) }
        } catch (e: BraviaException) {
            if (e.kind == Kind.UNREACHABLE) {
                setLink(Link.UNREACHABLE, UNREACHABLE_TEXT)
                persistTv()
                return
            }
            // The TV answered but not to this call; carry on and let the next calls decide.
        }
        refreshAfterContact(c)
        persistTv()
    }

    private suspend fun persistTv() {
        val s = _tv.value
        prefs.saveTv(SavedTv(s.ip, s.psk, s.mac, s.model))
    }

    private suspend fun refreshAfterContact(c: BraviaClient) {
        try {
            val active: Boolean? = try {
                c.powerActive()
            } catch (e: BraviaException) {
                if (e.kind == Kind.UNSUPPORTED || e.kind == Kind.OTHER) null else throw e
            }
            if (active == false) {
                setLink(Link.STANDBY, STANDBY_TEXT)
                ensureFallbackCaps()
                return
            }
            loadCapabilities(c)
            setLink(Link.ONLINE, "Connected")
        } catch (e: BraviaException) {
            applyError(e)
        }
    }

    private fun applyError(e: BraviaException) {
        when (e.kind) {
            Kind.UNREACHABLE -> setLink(Link.UNREACHABLE, UNREACHABLE_TEXT)
            Kind.AUTH -> setLink(Link.AUTH_ERROR, AUTH_TEXT)
            Kind.STANDBY -> {
                setLink(Link.STANDBY, STANDBY_TEXT)
                ensureFallbackCaps()
            }
            else -> {
                setLink(Link.ONLINE, "Connected, but the TV reported: ${e.message}")
                ensureFallbackCaps()
            }
        }
    }

    private fun ensureFallbackCaps() {
        if (_tv.value.caps.statuses.isEmpty()) {
            val (codes, statuses) = CapabilityResolver.resolve(null)
            _tv.update { it.copy(caps = Capabilities(codes = codes, statuses = statuses)) }
        }
    }

    private suspend fun loadCapabilities(c: BraviaClient) {
        var listed: Map<String, String>? = null
        try {
            listed = c.remoteCodes().takeIf { it.isNotEmpty() }
        } catch (e: BraviaException) {
            if (e.kind == Kind.UNREACHABLE || e.kind == Kind.AUTH || e.kind == Kind.STANDBY) throw e
        }
        val (codes, statuses) = CapabilityResolver.resolve(listed)

        var apps: List<TvApp> = emptyList()
        var appsSupported = false
        var note = ""
        try {
            apps = c.applications()
            appsSupported = apps.isNotEmpty()
            if (!appsSupported) note = "The TV returned an empty application list."
        } catch (e: BraviaException) {
            if (e.kind == Kind.UNREACHABLE || e.kind == Kind.STANDBY) throw e
            note = if (e.kind == Kind.UNSUPPORTED || e.kind == Kind.AUTH) {
                "This TV does not offer the app-control interface."
            } else {
                e.message ?: ""
            }
        }

        var mac = _tv.value.mac
        var model = _tv.value.model
        try {
            val si = c.systemInfo()
            if (si.mac.isNotBlank()) mac = si.mac
            if (model.isBlank() && si.model.isNotBlank()) model = si.model
        } catch (e: BraviaException) {
            if (e.kind == Kind.UNREACHABLE) throw e
        }

        _tv.update {
            it.copy(
                mac = mac,
                model = model,
                caps = Capabilities(
                    codes = codes,
                    statuses = statuses,
                    listFromTv = listed != null,
                    listSize = listed?.size ?: 0,
                    apps = apps,
                    appsSupported = appsSupported,
                    appsNote = note,
                ),
            )
        }
        capsLoaded = true
    }

    private suspend fun poll() {
        val c = client ?: return
        val link = _tv.value.link
        if (link == Link.NONE || link == Link.CONNECTING || link == Link.AUTH_ERROR) return
        try {
            c.interfaceInfo()
        } catch (e: BraviaException) {
            if (e.kind == Kind.UNREACHABLE) {
                if (link != Link.UNREACHABLE) setLink(Link.UNREACHABLE, UNREACHABLE_TEXT)
                return
            }
        }
        try {
            val active = c.powerActive()
            if (!active) {
                if (link != Link.STANDBY) setLink(Link.STANDBY, STANDBY_TEXT)
                ensureFallbackCaps()
            } else {
                if (!capsLoaded) loadCapabilities(c)
                if (link != Link.ONLINE) setLink(Link.ONLINE, "Connected")
            }
        } catch (e: BraviaException) {
            if (e.kind == Kind.AUTH || e.kind == Kind.UNREACHABLE || e.kind == Kind.STANDBY) applyError(e)
        }
    }

    fun forget() {
        viewModelScope.launch {
            client = null
            capsLoaded = false
            _tv.value = TvState()
            prefs.clearTv()
            needsSetup.value = true
            say("TV forgotten.")
        }
    }

    // ---- discovery -------------------------------------------------------------------------

    fun discover() {
        viewModelScope.launch {
            _disc.value = Discovery(searching = true)
            try {
                val hits = Ssdp.discover(getApplication<Application>())
                val probed = hits.map { h ->
                    async {
                        val name = try {
                            BraviaClient(h.ip, "").interfaceInfo().let { it.modelName.ifBlank { it.productName } }
                        } catch (e: BraviaException) {
                            ""
                        }
                        val sonyService = h.st.contains("sony-com", ignoreCase = true)
                        if (name.isBlank() && !sonyService) null else DiscoveredTv(h.ip, name.ifBlank { "Sony device" })
                    }
                }.awaitAll().filterNotNull()
                _disc.value = Discovery(searching = false, results = probed, searched = true)
            } catch (e: Exception) {
                _disc.value = Discovery(searching = false, searched = true, error = "Search failed: ${e.message}")
            }
        }
    }

    // ---- commands --------------------------------------------------------------------------

    fun press(key: Key) {
        viewModelScope.launch { sendKey(key) }
    }

    private fun unsupportedText(key: Key, caps: Capabilities): String = when {
        caps.statuses.isEmpty() -> "Not connected yet. Open the TV tab to connect."
        caps.listFromTv -> "${key.label} isn't supported: this TV's own remote-code list doesn't include it."
        else -> "${key.label} isn't available: no known code for this key."
    }

    private suspend fun sendKey(key: Key, quiet: Boolean = false): Boolean {
        val st = _tv.value
        val c = client
        if (st.ip.isBlank() || c == null) {
            if (!quiet) say("Set up your TV first (TV tab).")
            return false
        }
        val code = st.caps.codes[key]
        if (!st.caps.keyEnabled(key) || code == null) {
            if (!quiet) say(unsupportedText(key, st.caps))
            return false
        }
        return try {
            c.sendIrcc(code)
            true
        } catch (e: BraviaException) {
            if (!quiet) onCommandError(key.label, e)
            false
        }
    }

    private fun onCommandError(label: String, e: BraviaException) {
        when (e.kind) {
            Kind.UNREACHABLE -> {
                setLink(Link.UNREACHABLE, UNREACHABLE_TEXT)
                say("The TV isn't reachable.")
            }
            Kind.AUTH -> {
                setLink(Link.AUTH_ERROR, AUTH_TEXT)
                say("The TV rejected the Pre-Shared Key.")
            }
            Kind.STANDBY -> {
                setLink(Link.STANDBY, STANDBY_TEXT)
                say("The TV is in standby. Turn it on first.")
            }
            Kind.UNSUPPORTED -> say("$label was rejected: this TV doesn't support it.")
            Kind.OTHER -> say("$label failed: ${e.message}")
        }
    }

    fun togglePower() {
        viewModelScope.launch {
            val st = _tv.value
            val c = client
            if (st.ip.isBlank() || c == null) {
                say("Set up your TV first (TV tab).")
                return@launch
            }
            val active: Boolean? = try {
                c.powerActive()
            } catch (e: BraviaException) {
                when (e.kind) {
                    Kind.UNREACHABLE -> null
                    Kind.AUTH -> {
                        onCommandError("Power", e)
                        return@launch
                    }
                    else -> st.link == Link.ONLINE
                }
            }
            when (active) {
                true -> powerOff(c)
                false -> powerOn(c, st.mac)
                null -> wake(st.mac)
            }
            delay(2500)
            poll()
        }
    }

    private suspend fun powerOff(c: BraviaClient) {
        try {
            c.setPower(false)
            say("Power-off command sent.")
            return
        } catch (e: BraviaException) {
            if (e.kind == Kind.UNREACHABLE) {
                onCommandError("Power", e)
                return
            }
        }
        val key = if (_tv.value.caps.keyEnabled(Key.POWER_OFF)) Key.POWER_OFF else Key.POWER
        if (sendKey(key)) say("Power-off command sent.")
    }

    private suspend fun powerOn(c: BraviaClient, mac: String) {
        try {
            c.setPower(true)
            say("Power-on command sent.")
            return
        } catch (e: BraviaException) {
            // fall through to the remote key and then Wake-on-LAN
        }
        val key = if (_tv.value.caps.keyEnabled(Key.POWER_ON)) Key.POWER_ON else Key.POWER
        if (sendKey(key, quiet = true)) {
            say("Power-on command sent.")
            return
        }
        wake(mac)
    }

    private suspend fun wake(mac: String) {
        if (mac.isBlank()) {
            say(
                "The TV isn't reachable and its MAC address isn't known yet, so it can't be woken. " +
                    "Turn it on once, connect, and the app will remember the address.",
            )
            return
        }
        try {
            Wol.send(mac)
            say("TV not answering: sent a Wake-on-LAN packet. This only works if Remote Start is on.")
        } catch (e: Exception) {
            say("Wake-on-LAN failed: ${e.message}")
        }
    }

    fun launch(shortcut: AppShortcut) {
        viewModelScope.launch {
            val st = _tv.value
            val c = client
            if (st.ip.isBlank() || c == null) {
                say("Set up your TV first (TV tab).")
                return@launch
            }
            val app = st.caps.appFor(shortcut)
            if (app != null) {
                launchApp(c, app)
                return@launch
            }
            val fk = shortcut.fallbackKey
            if (fk != null && st.caps.keyEnabled(fk)) {
                if (sendKey(fk)) say("${shortcut.label}: sent the TV's ${fk.label} key.")
                return@launch
            }
            say(
                if (st.caps.appsSupported == true) "${shortcut.label} isn't installed on this TV."
                else "This TV doesn't expose app launching over the network, so ${shortcut.label} can't be opened from here.",
            )
        }
    }

    fun launch(app: TvApp) {
        viewModelScope.launch {
            val c = client
            if (c == null) {
                say("Set up your TV first (TV tab).")
                return@launch
            }
            launchApp(c, app)
        }
    }

    private suspend fun launchApp(c: BraviaClient, app: TvApp) {
        try {
            c.launch(app)
            say("Launch request accepted by the TV: ${app.title}.")
        } catch (e: BraviaException) {
            when (e.kind) {
                Kind.UNSUPPORTED, Kind.OTHER -> say("${app.title} couldn't be launched: ${e.message}")
                else -> onCommandError(app.title, e)
            }
        }
    }

    // ---- appearance & layout ---------------------------------------------------------------

    fun setAppearance(a: Appearance) {
        viewModelScope.launch { prefs.saveAppearance(a) }
    }

    fun setLayout(l: LayoutConfig) {
        viewModelScope.launch { prefs.saveLayout(l) }
    }

    fun restoreDefaultLayout() {
        setLayout(LayoutConfig())
        say("Default layout restored.")
    }

    fun saveNamedLayout(name: String) {
        val n = name.trim()
        if (n.isBlank()) {
            say("Give the layout a name first.")
            return
        }
        viewModelScope.launch {
            val list = namedLayouts.value.filter { it.name != n } + NamedLayout(n, layout.value)
            prefs.saveNamed(list)
            say("Layout \"$n\" saved.")
        }
    }

    fun applyNamedLayout(n: NamedLayout) {
        setLayout(n.layout)
        say("Layout \"${n.name}\" applied.")
    }

    fun deleteNamedLayout(n: NamedLayout) {
        viewModelScope.launch { prefs.saveNamed(namedLayouts.value.filter { it.name != n.name }) }
    }
}
