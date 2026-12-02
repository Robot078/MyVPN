package ycr.myvpn.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import ycr.myvpn.platform.AppPaths

private val Context.ycrStateDataStore by preferencesDataStore(name = "ycr_state")
private val STATE_KEY = stringPreferencesKey("app_state_json")

private class AndroidStateStore(private val context: Context) : StateStore {

    override suspend fun read(): String? =
        runCatching { context.ycrStateDataStore.data.first()[STATE_KEY] }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }

    override suspend fun write(text: String) {
        context.ycrStateDataStore.edit { preferences -> preferences[STATE_KEY] = text }
    }
}

actual fun createStateStore(): StateStore {
    val context = AppPaths.contextOrNull()
        ?: error("AppPaths.init(context) must be called before creating the state store")
    return AndroidStateStore(context)
}
