package ycr.myvpn

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.system.Os
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ycr.myvpn.core.Logs
import ycr.myvpn.core.ensureGeoIp
import java.io.File
import java.io.FileDescriptor
import java.net.HttpURLConnection
import java.net.URL
import kotlin.time.Duration.Companion.milliseconds

@SuppressLint("VpnServicePolicy")
class YcrVpnService : VpnService() {

    companion object {
        const val ACTION_START = "ycr.vpn.action.START"
        const val ACTION_STOP = "ycr.vpn.action.STOP"
        const val EXTRA_CONFIG = "ycr.vpn.extra.CONFIG"
        const val EXTRA_PERAPP_MODE = "ycr.vpn.extra.PERAPP_MODE"
        const val EXTRA_PACKAGES = "ycr.vpn.extra.PACKAGES"
        const val EXTRA_SILENT = "ycr.vpn.extra.SILENT"
        private const val CHANNEL_ID = "vpn"
        private const val TUN_MARKER = "# ycr:tun"
        internal const val NOTIFICATION_ID = 1001

        /**
         * Foreground-service notifications outlive a killed process on some ROMs; clear
         * any leftover record when the app or service starts, and on every stop path.
         */
        fun cancelNotification(context: Context) {
            runCatching {
                context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var connectJob: Job? = null
    private var tun: ParcelFileDescriptor? = null
    private var core: Process? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        cancelNotification(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                startForegroundNotification("HANDSHAKE")
                val configPath = intent.getStringExtra(EXTRA_CONFIG)
                val perAppMode = intent.getStringExtra(EXTRA_PERAPP_MODE) ?: "allow"
                val packages = intent.getStringArrayListExtra(EXTRA_PACKAGES)?.toList().orEmpty()
                val silent = intent.getBooleanExtra(EXTRA_SILENT, false)
                if (configPath == null) {
                    fail(IllegalStateException("missing core config"))
                    return START_NOT_STICKY
                }
                connectJob?.cancel()
                connectJob = scope.launch {
                    runCatching {
                        startTunnel(configPath, perAppMode, packages, silent)
                    }.onSuccess {
                        AndroidTunnel.complete(Result.success(Unit))
                        updateNotification("TUNNEL ACTIVE")
                        Logs.i("vpn", "android tunnel active")
                    }.onFailure { error ->
                        Logs.e("vpn", "android tunnel failed: ${error.message}")
                        AndroidTunnel.complete(Result.failure(error))
                        stopTunnel(cancelJob = false)
                    }
                }
            }
            ACTION_STOP -> stopTunnel()
            else -> stopTunnel()
        }
        return START_NOT_STICKY
    }

    private suspend fun startTunnel(
        configPath: String,
        perAppMode: String,
        packages: List<String>,
        silent: Boolean,
    ) {
        cleanupTunnel()

        val binary = File(applicationInfo.nativeLibraryDir, "libmihomo.so")
        check(binary.exists()) { "mihomo binary missing at ${binary.absolutePath}" }
        binary.setExecutable(true)

        val configFile = File(configPath)
        val coreDir = configFile.parentFile ?: File(filesDir, "core")
        val geoFile = File(coreDir, "geoip.metadb")
        runCatching { ensureGeoIp(geoFile.absolutePath) }
            .onSuccess { Logs.i("core", "geoip.metadb ready at ${geoFile.absolutePath}") }
            .onFailure { Logs.w("core", "geoip copy failed: ${it.message}") }

        val builder = Builder()
            .setSession("YCR VPN")
            .setMtu(1500)
            // Outside the fake-ip pool (198.18.0.0/16) so a fake IP can never collide
            // with the interface address. DNS answers are hijacked inside the tunnel.
            .addAddress("172.19.0.1", 30)
            .addRoute("0.0.0.0", 0)
            .addDnsServer("1.1.1.1")
            .addDnsServer("8.8.8.8")
            .setBlocking(true)
        // No IPv6 address/route on purpose: the proxy nodes do not carry IPv6
        // reliably, and advertising IPv6 makes apps (Chrome included) dial AAAA
        // destinations first, which then stall or get reset.

        if (perAppMode == "allow" && packages.isNotEmpty()) {
            packages.forEach { pkg ->
                runCatching { builder.addAllowedApplication(pkg) }
                    .onFailure { Logs.w("vpn", "allow $pkg failed: ${it.message}") }
            }
        } else {
            // Global TUN (allow-list empty) or deny-list mode: exclude our own app
            // so the core's outbound sockets never loop back into tun0.
            if (perAppMode == "allow") {
                Logs.w("vpn", "allow-list empty · using global TUN (own app excluded)")
            }
            packages.forEach { pkg ->
                runCatching { builder.addDisallowedApplication(pkg) }
                    .onFailure { Logs.w("vpn", "deny $pkg failed: ${it.message}") }
            }
            runCatching { builder.addDisallowedApplication(packageName) }
        }

        val configureIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        builder.setConfigureIntent(configureIntent)

        val fd = builder.establish() ?: error("VpnService.establish() returned null")
        tun = fd
        // Android's process spawn closes inherited non-stdio fds (CLOEXEC_DEFAULT), so the tun
        // descriptor has to ride on one of fd 0/1/2. fd 2 (stderr) is the only one that actually
        // works here: ProcessBuilder.redirectError(INHERIT) hands our dup2'd tun to the child,
        // whereas redirectInput(INHERIT) on fd 0 makes gvisor fail with "configure tun interface:
        // permission denied". mihomo logs to stdout (-> core.log) and never writes stderr itself.
        writeConfigWithTun(configFile, 2)
        Logs.i("vpn", "tun established · fd=${fd.fd} · perApp=$perAppMode(${packages.size})")

        val logFile = File(coreDir, "core.log")
        val savedStderr = runCatching { Os.dup(FileDescriptor.err) }.getOrNull()
        runCatching { Os.dup2(fd.fileDescriptor, 2) }
        val process = try {
            ProcessBuilder(
                binary.absolutePath,
                "-d", coreDir.absolutePath,
                "-f", configFile.absolutePath,
            )
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .redirectOutput(
                    if (silent) ProcessBuilder.Redirect.to(File("/dev/null"))
                    else ProcessBuilder.Redirect.appendTo(logFile),
                )
                .start()
        } finally {
            savedStderr?.let {
                runCatching { Os.dup2(it, 2) }
                runCatching { Os.close(it) }
            }
        }
        core = process
        Logs.i("core", "android mihomo started · log=$logFile")
        waitForApi(process, 30_000)
    }

    /**
     * mihomo owns the TUN in this setup: it reads/writes the VpnService descriptor,
     * hijacks DNS and matches domain rules itself, so no tun2socks relay is needed.
     */
    private fun writeConfigWithTun(configFile: File, fd: Int) {
        val base = configFile.readText().substringBefore(TUN_MARKER).trimEnd()
        val block = buildString {
            append('\n').append('\n').append(TUN_MARKER).append('\n')
            append("tun:\n")
            append("  enable: true\n")
            append("  file-descriptor: ").append(fd).append('\n')
            append("  stack: gvisor\n")
            append("  mtu: 1500\n")
            append("  dns-hijack:\n")
            append("    - any:53\n")
            append("  auto-route: false\n")
            append("  auto-redirect: false\n")
            append("  auto-detect-interface: false\n")
        }
        configFile.writeText(base + block)
    }

    private suspend fun waitForApi(process: Process, timeoutMs: Long) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (!process.isAlive) error("mihomo exited during startup · check core.log")
            val ok = runCatching {
                val conn = URL("http://127.0.0.1:${AndroidTunnel.apiPort}/version")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 800
                conn.readTimeout = 800
                conn.setRequestProperty("Authorization", "Bearer ${AndroidTunnel.secret}")
                val code = conn.responseCode
                conn.disconnect()
                code == 200
            }.getOrDefault(false)
            if (ok) return
            delay(250.milliseconds)
        }
        error("mihomo API timeout")
    }

    private fun stopTunnel(cancelJob: Boolean = true) {
        if (cancelJob) {
            connectJob?.cancel()
            connectJob = null
        }
        cleanupTunnel()
        AndroidTunnel.markStopped()
        runCatching {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        cancelNotification(this)
        Logs.i("vpn", "android tunnel stopped")
    }

    private fun cleanupTunnel() {
        runCatching { tun?.close() }
        tun = null
        runCatching { core?.destroy() }
        core = null
    }

    private fun fail(error: Throwable) {
        AndroidTunnel.complete(Result.failure(error))
        Logs.e("vpn", error.message ?: "vpn start failed")
        stopTunnel(cancelJob = false)
    }

    override fun onRevoke() {
        Logs.w("vpn", "VPN permission revoked")
        stopTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel(cancelJob = false)
        scope.coroutineContext[Job]?.cancel()
        super.onDestroy()
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "YCR VPN",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Tunnel status"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun startForegroundNotification(state: String) {
        val notification = buildNotification(state)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(state: String) {
        runCatching {
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(state))
        }
    }

    private fun buildNotification(state: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this,
            2,
            Intent(this, YcrVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_vpn)
            .setContentTitle("YCR VPN · $state")
            .setContentText("Tap to open console")
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_stat_vpn), "断开", stop).build())
            .build()
    }
}
