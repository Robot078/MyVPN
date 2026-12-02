package ycr.myvpn.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.buffer
import ycr.myvpn.platform.AppPaths

private class JvmStateStore : StateStore {
    private val path = AppPaths.dataDir / "state.json"

    override suspend fun read(): String? = withContext(Dispatchers.IO) {
        runCatching {
            if (!FileSystem.SYSTEM.exists(path)) null
            else FileSystem.SYSTEM.source(path).buffer().use { it.readUtf8() }
        }.getOrNull()
    }

    override suspend fun write(text: String) {
        withContext(Dispatchers.IO) {
            FileSystem.SYSTEM.createDirectories(AppPaths.dataDir)
            FileSystem.SYSTEM.sink(path).buffer().use { it.writeUtf8(text) }
        }
    }
}

actual fun createStateStore(): StateStore = JvmStateStore()
