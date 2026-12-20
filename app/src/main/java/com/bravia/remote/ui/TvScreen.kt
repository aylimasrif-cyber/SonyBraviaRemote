package com.bravia.remote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bravia.remote.Discovery
import com.bravia.remote.Link
import com.bravia.remote.TvState
import com.bravia.remote.model.Key
import com.bravia.remote.model.KeyStatus

@Composable
fun TvScreen(
    tv: TvState,
    disc: Discovery,
    onConnect: (ip: String, psk: String) -> Unit,
    onDiscover: () -> Unit,
    onForget: () -> Unit,
) {
    val rc = LocalRemote.current
    var ip by rememberSaveable(tv.ip) { mutableStateOf(tv.ip) }
    var psk by rememberSaveable(tv.psk) { mutableStateOf(tv.psk) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "Your TV",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = rc.onSurface,
            modifier = Modifier.padding(top = 12.dp),
        )

        // ---- status -------------------------------------------------------------------
        Panel(Modifier.fillMaxWidth(), title = "Connection") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(linkColor(tv.link), 12.dp)
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (tv.ip.isBlank()) "No TV set up" else tv.model.ifBlank { "Sony Bravia" },
                        color = rc.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (tv.ip.isBlank()) "Enter an address below or search the network." else "${linkText(tv.link)}  -  ${tv.ip}",
                        color = rc.muted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            if (tv.detail.isNotBlank() && tv.link != Link.ONLINE && tv.link != Link.NONE) {
                Text(
                    tv.detail,
                    color = rc.muted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (tv.ip.isNotBlank()) {
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onConnect(tv.ip, tv.psk) }, enabled = tv.link != Link.CONNECTING) {
                        Text("Test connection")
                    }
                    TextButton(onClick = onForget) { Text("Forget TV") }
                }
            }
        }

        // ---- manual entry ----------------------------------------------------------------
        Panel(Modifier.fillMaxWidth(), title = "Connect") {
            OutlinedTextField(
                value = ip,
                onValueChange = { ip = it },
                label = { Text("TV IP address") },
                placeholder = { Text("192.168.1.50") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = psk,
                onValueChange = { psk = it },
                label = { Text("Pre-Shared Key") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Button(
                onClick = { onConnect(ip, psk) },
                enabled = tv.link != Link.CONNECTING,
                modifier = Modifier.padding(top = 12.dp),
            ) { Text("Save and connect") }
        }

        // ---- discovery -------------------------------------------------------------------
        Panel(Modifier.fillMaxWidth(), title = "Find TVs on this network") {
            OutlinedButton(onClick = onDiscover, enabled = !disc.searching) {
                if (disc.searching) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    androidx.compose.material3.Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                }
                Spacer(Modifier.size(8.dp))
                Text(if (disc.searching) "Searching..." else "Search")
            }
            if (disc.error != null) {
                Text(disc.error, color = rc.muted, modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
            if (disc.searched && !disc.searching && disc.results.isEmpty() && disc.error == null) {
                Text(
                    "No Sony TV answered. Check that the phone is on the same Wi-Fi as the TV and that the TV's " +
                        "network standby / Remote Start is on, or enter the IP address manually (find it on the TV under " +
                        "Settings > Network > Network status).",
                    color = rc.muted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            for (found in disc.results) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(found.name, color = rc.onSurface, fontWeight = FontWeight.Medium)
                        Text(found.ip, color = rc.muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(onClick = {
                        ip = found.ip
                        onConnect(found.ip, psk)
                    }) { Text("Use") }
                }
            }
        }

        // ---- capabilities ----------------------------------------------------------------
        if (tv.caps.statuses.isNotEmpty()) {
            val caps = tv.caps
            Panel(Modifier.fillMaxWidth(), title = "What this TV supports") {
                Text(
                    if (caps.listFromTv) "Key list: read from your TV (${caps.listSize} codes). Only these keys are enabled."
                    else "Key list: the TV did not provide one, so Sony's standard codes are used. These are UNVERIFIED until you try them.",
                    color = rc.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    when (caps.appsSupported) {
                        true -> "App launching: available (${caps.apps.size} apps)."
                        false -> "App launching: not available. ${caps.appsNote}"
                        null -> "App launching: not checked yet."
                    },
                    color = rc.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 6.dp),
                )
                val unsupported = Key.entries.filter {
                    caps.statuses[it] == KeyStatus.UNSUPPORTED && it != Key.POWER_ON && it != Key.POWER_OFF
                }
                if (unsupported.isNotEmpty()) {
                    Text(
                        "Not supported (buttons are dimmed): " + unsupported.joinToString { it.label },
                        color = rc.muted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        // ---- help --------------------------------------------------------------------------
        Panel(Modifier.fillMaxWidth(), title = "Set up the TV (one time)") {
            val steps = listOf(
                "1. On the TV open Settings > Network > Home network setup.",
                "2. IP control > Authentication: choose \"Normal and Pre-Shared Key\".",
                "3. IP control > Pre-Shared Key: set a key (for example 0000) and type the same key above.",
                "4. Turn Remote Start on. This lets the app wake the TV from standby.",
                "5. Keep the phone on the same Wi-Fi as the TV. No internet is needed.",
            )
            steps.forEach {
                Text(it, color = rc.muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp))
            }
            Text(
                "Permissions: the app only uses network access (to talk to the TV and search for it with SSDP " +
                    "multicast). It never asks for location, contacts or storage, and nothing leaves your home network.",
                color = rc.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        Spacer(Modifier.size(8.dp))
    }
}
