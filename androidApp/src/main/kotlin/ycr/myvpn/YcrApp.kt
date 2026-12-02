package ycr.myvpn

import android.app.Application
import ycr.myvpn.platform.AppPaths

class YcrApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppPaths.init(this)
        // A foreground-service notification can survive a killed process; clear it on
        // cold start so a disconnected VPN never leaves a stale notification behind.
        YcrVpnService.cancelNotification(this)
    }
}
