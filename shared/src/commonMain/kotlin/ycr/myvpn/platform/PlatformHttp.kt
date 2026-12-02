package ycr.myvpn.platform

import io.ktor.client.HttpClient

expect fun createHttpClient(): HttpClient

expect suspend fun tcpPing(host: String, port: Int, timeoutMs: Int = 3000): Int?
