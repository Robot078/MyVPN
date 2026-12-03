package ycr.myvpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import ycr.myvpn.core.AppBackend
import ycr.myvpn.core.ClashApi
import ycr.myvpn.core.ConnectionInfo
import ycr.myvpn.core.DnsOverride
import ycr.myvpn.core.FeedState
import ycr.myvpn.core.Logs
import ycr.myvpn.core.TrafficSnapshot
import ycr.myvpn.core.TunnelState
import java.io.File
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

class AndroidBackend(private val context: Context) : AppBackend {

    override val available: Boolean
        get() = File(context.applicationInfo.nativeLibraryDir, "libmihomo.so").exists()

    override val tunnelState: StateFlow<TunnelState> = AndroidTunnel.state

    override val connectedSince: StateFlow<Long?> = AndroidTunnel.connectedSince

    override suspend fun connect(
        feed: FeedState,
        rawConfig: String,
        mode: String,
        perAppMode: String,
        perAppPackages: List<String>,
        allowLan: Boolean,
        dns: DnsOverride,
        sniffDomains: Boolean,
        logLevel: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            check(available) { "mihomo core binary missing in nativeLibraryDir" }
            check(VpnService.prepare(context) == null) { "VPN permission not granted" }

            val coreDir = File(context.filesDir, "core").apply { mkdirs() }
            val apiPort = freePort()
            val mixedPort = freePort()
            val secret = UUID.randomUUID().toString().replace("-", "")
            AndroidTunnel.apiPort = apiPort
            AndroidTunnel.mixedPort = mixedPort
            AndroidTunnel.secret = secret
            AndroidTunnel.lastError = null

            val config = MihomoConfig.build(rawConfig, mode, mixedPort, apiPort, secret, allowLan, logLevel, dns, sniffDomains)
            val configFile = File(coreDir, "config.yaml").apply { writeText(config) }

            Logs.i(
                "vpn",
                "starting VpnService · feed=${feed.name} · mode=$mode · perApp=$perAppMode(${perAppPackages.size})",
            )

            val deferred = AndroidTunnel.begin()
            val intent = Intent(context, YcrVpnService::class.java).apply {
                action = YcrVpnService.ACTION_START
                putExtra(YcrVpnService.EXTRA_CONFIG, configFile.absolutePath)
                putExtra(YcrVpnService.EXTRA_PERAPP_MODE, perAppMode)
                putStringArrayListExtra(YcrVpnService.EXTRA_PACKAGES, ArrayList(perAppPackages))
                putExtra(YcrVpnService.EXTRA_SILENT, logLevel.equals("SILENT", ignoreCase = true))
            }
            context.startForegroundService(intent)

            val result = withTimeoutOrNull(35_000) { deferred.await() }
                ?: Result.failure(IllegalStateException("VPN start timeout · ${AndroidTunnel.lastError ?: "see logcat"}"))
            result.getOrThrow()
            Unit
        }.onFailure {
            Logs.e("vpn", "android connect failed: ${it.message}")
            runCatching {
                context.startService(
                    Intent(context, YcrVpnService::class.java).setAction(YcrVpnService.ACTION_STOP),
                )
            }
        }
    }

    override suspend fun disconnect(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.startService(
                Intent(context, YcrVpnService::class.java).setAction(YcrVpnService.ACTION_STOP),
            )
            Logs.i("vpn", "VpnService stop requested")
        }
    }

    override suspend fun setSystemProxy(enabled: Boolean): Result<Unit> = Result.success(Unit)

    override suspend fun setMode(rule: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (AndroidTunnel.state.value != TunnelState.CONNECTED) return@runCatching
            val body = "{\"mode\":\"${if (rule) "rule" else "global"}\"}"
            val (code, text) = api("PATCH", "/configs", body)
            if (code !in 200..299) error("mode switch failed: HTTP $code $text")
        }
    }

    override suspend fun selectNode(group: String, node: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (AndroidTunnel.state.value != TunnelState.CONNECTED) return@runCatching
            val path = "/proxies/" + URLEncoder.encode(group, Charsets.UTF_8).replace("+", "%20")
            val (code, text) = api("PUT", path, "{\"name\":${jsonString(node)}}")
            if (code !in 200..299) error("select failed: HTTP $code $text")
        }
    }

    override suspend fun testDelay(node: String, timeoutMs: Int): Int? = withContext(Dispatchers.IO) {
        runCatching {
            if (AndroidTunnel.state.value != TunnelState.CONNECTED) return@runCatching null
            val name = URLEncoder.encode(node, Charsets.UTF_8).replace("+", "%20")
            val url = URLEncoder.encode("https://www.gstatic.com/generate_204", Charsets.UTF_8)
            val (code, text) = api("GET", "/proxies/$name/delay?url=$url&timeout=$timeoutMs", null, timeoutMs + 1000)
            if (code !in 200..299) return@runCatching null
            Regex("\"delay\"\\s*:\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull()
        }.getOrNull()
    }

    override suspend fun proxySelections(): Map<String, String> = withContext(Dispatchers.IO) {
        runCatching {
            if (AndroidTunnel.state.value != TunnelState.CONNECTED) return@runCatching emptyMap()
            val (code, text) = api("GET", "/proxies", null, 3000)
            if (code !in 200..299) emptyMap() else ClashApi.parseSelections(text)
        }.getOrDefault(emptyMap())
    }

    override suspend fun connectionList(): List<ConnectionInfo> = withContext(Dispatchers.IO) {
        runCatching {
            if (AndroidTunnel.state.value != TunnelState.CONNECTED) return@runCatching emptyList()
            val (code, text) = api("GET", "/connections", null, 1500)
            if (code !in 200..299) {
                emptyList()
            } else {
                val (proxyCode, proxyText) = api("GET", "/proxies", null, 1500)
                val types = if (proxyCode in 200..299) ClashApi.parseProxyTypes(proxyText) else emptyMap()
                ClashApi.parseConnectionList(text, types)
            }
        }.getOrDefault(emptyList())
    }

    override suspend fun traffic(): TrafficSnapshot? = withContext(Dispatchers.IO) {
        runCatching {
            if (AndroidTunnel.state.value != TunnelState.CONNECTED) return@runCatching null
            val (code, text) = api("GET", "/connections", null, 1200)
            if (code !in 200..299) return@runCatching null
            ClashApi.parseConnections(text)
        }.getOrNull()
    }

    override fun shutdown() {
        runCatching {
            context.startService(
                Intent(context, YcrVpnService::class.java).setAction(YcrVpnService.ACTION_STOP),
            )
        }
    }

    private fun freePort(): Int = ServerSocket(0).use { it.localPort }

    private fun api(
        method: String,
        path: String,
        body: String?,
        timeout: Int = 3000,
    ): Pair<Int, String> {
        val conn = URL("http://127.0.0.1:${AndroidTunnel.apiPort}$path").openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = timeout
        conn.readTimeout = timeout
        conn.setRequestProperty("Authorization", "Bearer ${AndroidTunnel.secret}")
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val text = runCatching {
            (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
        }.getOrDefault("")
        conn.disconnect()
        return code to text
    }

    private fun jsonString(value: String): String = buildString {
        append('"')
        value.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(char)
            }
        }
        append('"')
    }
}
