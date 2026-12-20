package com.bravia.remote.net

import com.bravia.remote.model.TvApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

enum class Kind { UNREACHABLE, AUTH, UNSUPPORTED, STANDBY, OTHER }

class BraviaException(val kind: Kind, message: String, val code: Int = 0) : Exception(message)

data class InterfaceInfo(val productName: String, val modelName: String, val interfaceVersion: String)

data class SystemInfo(val model: String, val name: String, val mac: String)

/**
 * Talks to a Sony BRAVIA over the local network:
 *  - IRCC-IP (SOAP, /sony/IRCC) to send remote-control key codes
 *  - the JSON "scalar web API" (/sony/system, /sony/appControl, ...) for status, key list and apps
 * Authentication is the Pre-Shared Key sent as the X-Auth-PSK header.
 */
class BraviaClient(private val host: String, private val psk: String) {

    @Volatile
    private var irccPath = "/sony/IRCC"

    // ---- low level -------------------------------------------------------------------------

    private fun post(
        path: String,
        body: String,
        contentType: String,
        soapAction: String? = null,
        auth: Boolean = true,
    ): String {
        val conn = URL("http://$host$path").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 3500
            conn.readTimeout = 5000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", contentType)
            if (auth && psk.isNotBlank()) conn.setRequestProperty("X-Auth-PSK", psk)
            if (soapAction != null) conn.setRequestProperty("SOAPACTION", soapAction)
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val status = conn.responseCode
            val text = (if (status in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() } ?: ""
            when {
                status in 200..299 -> return text
                status == 401 || status == 403 ->
                    throw BraviaException(Kind.AUTH, "The TV refused the Pre-Shared Key (HTTP $status).")
                status == 404 -> throw BraviaException(Kind.UNSUPPORTED, "Not available on this TV (HTTP 404).")
                else -> throw BraviaException(Kind.OTHER, "The TV answered HTTP $status.", status)
            }
        } catch (e: BraviaException) {
            throw e
        } catch (e: IOException) {
            throw BraviaException(Kind.UNREACHABLE, e.message ?: "Network error")
        } finally {
            conn.disconnect()
        }
    }

    private fun kindFor(code: Int): Kind = when (code) {
        40005, 40004 -> Kind.STANDBY // display is turned off / cannot run in this state
        12, 14, 15, 404 -> Kind.UNSUPPORTED // not implemented / unsupported version / unsupported operation
        else -> Kind.OTHER
    }

    private suspend fun rpc(
        service: String,
        method: String,
        params: JSONArray = JSONArray(),
        version: String = "1.0",
        auth: Boolean = true,
    ): JSONArray = withContext(Dispatchers.IO) {
        val body = JSONObject().put("method", method).put("id", 1).put("params", params).put("version", version)
        val raw = post("/sony/$service", body.toString(), "application/json", auth = auth)
        val json = try {
            JSONObject(raw)
        } catch (e: JSONException) {
            throw BraviaException(Kind.OTHER, "Unexpected reply from the TV.")
        }
        json.optJSONArray("error")?.let {
            val code = it.optInt(0)
            throw BraviaException(kindFor(code), it.optString(1, "Error $code"), code)
        }
        json.optJSONArray("result") ?: JSONArray()
    }

    // ---- IRCC ------------------------------------------------------------------------------

    suspend fun sendIrcc(code: String) = withContext(Dispatchers.IO) {
        val xml = "<?xml version=\"1.0\"?>" +
            "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" " +
            "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body>" +
            "<u:X_SendIRCC xmlns:u=\"urn:schemas-sony-com:service:IRCC:1\">" +
            "<IRCCCode>$code</IRCCCode></u:X_SendIRCC></s:Body></s:Envelope>"
        val action = "\"urn:schemas-sony-com:service:IRCC:1#X_SendIRCC\""
        val ct = "text/xml; charset=UTF-8"
        try {
            post(irccPath, xml, ct, action)
        } catch (e: BraviaException) {
            if (e.kind != Kind.UNSUPPORTED) throw e
            // Sony documents /sony/ircc, older models answer on /sony/IRCC - try the other spelling.
            val alt = if (irccPath == "/sony/IRCC") "/sony/ircc" else "/sony/IRCC"
            post(alt, xml, ct, action)
            irccPath = alt
        }
        Unit
    }

    // ---- JSON API --------------------------------------------------------------------------

    /** Needs no authentication, so it also tells us whether the TV is reachable at all. */
    suspend fun interfaceInfo(): InterfaceInfo {
        val r = rpc("system", "getInterfaceInformation", auth = false)
        val o = r.optJSONObject(0) ?: throw BraviaException(Kind.OTHER, "Empty reply from the TV.")
        return InterfaceInfo(
            o.optString("productName"),
            o.optString("modelName"),
            o.optString("interfaceVersion"),
        )
    }

    /** true = awake, false = standby. */
    suspend fun powerActive(): Boolean {
        val r = rpc("system", "getPowerStatus")
        return r.optJSONObject(0)?.optString("status") == "active"
    }

    suspend fun setPower(on: Boolean) {
        rpc("system", "setPowerStatus", JSONArray().put(JSONObject().put("status", on)))
    }

    suspend fun systemInfo(): SystemInfo {
        val r = rpc("system", "getSystemInformation")
        val o = r.optJSONObject(0) ?: throw BraviaException(Kind.OTHER, "Empty reply from the TV.")
        return SystemInfo(o.optString("model"), o.optString("name"), o.optString("macAddr"))
    }

    /** The TV's own list of remote codes: name -> IRCC code. */
    suspend fun remoteCodes(): Map<String, String> {
        val r = rpc("system", "getRemoteControllerInfo")
        val list = r.optJSONArray(1) ?: return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (i in 0 until list.length()) {
            val o = list.optJSONObject(i) ?: continue
            val name = o.optString("name")
            val value = o.optString("value")
            if (name.isNotBlank() && value.isNotBlank()) map[name] = value
        }
        return map
    }

    suspend fun applications(): List<TvApp> {
        val r = rpc("appControl", "getApplicationList")
        val list = r.optJSONArray(0) ?: return emptyList()
        return (0 until list.length()).mapNotNull {
            val o = list.optJSONObject(it) ?: return@mapNotNull null
            val title = o.optString("title")
            val uri = o.optString("uri")
            if (title.isBlank() || uri.isBlank()) null else TvApp(title, uri)
        }
    }

    suspend fun launch(app: TvApp) {
        rpc("appControl", "setActiveApp", JSONArray().put(JSONObject().put("uri", app.uri)))
    }
}
