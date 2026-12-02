package ycr.myvpn.core

/**
 * Platform persistence for the app state document.
 * Android uses Preferences DataStore; desktop keeps state.json.
 */
interface StateStore {
    suspend fun read(): String?
    suspend fun write(text: String)
}

expect fun createStateStore(): StateStore
