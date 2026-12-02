package ycr.myvpn

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ycr.myvpn.core.AppBackend
import ycr.myvpn.core.AppRepository
import ycr.myvpn.core.UnavailableBackend
import ycr.myvpn.ui.AppRoot

@Composable
fun App(backend: AppBackend = UnavailableBackend) {
    val repository = remember { AppRepository() }
    AppRoot(repository, backend)
}
