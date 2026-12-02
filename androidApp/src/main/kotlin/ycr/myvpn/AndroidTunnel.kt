package ycr.myvpn

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ycr.myvpn.core.TunnelState

object AndroidTunnel {
    @Volatile var apiPort: Int = 0
    @Volatile var mixedPort: Int = 0
    @Volatile var secret: String = ""
    @Volatile var lastError: String? = null

    private val _state = MutableStateFlow(TunnelState.IDLE)
    val state: StateFlow<TunnelState> = _state.asStateFlow()

    private val _connectedSince = MutableStateFlow<Long?>(null)
    val connectedSince: StateFlow<Long?> = _connectedSince.asStateFlow()

    private var pending: CompletableDeferred<Result<Unit>>? = null

    @Synchronized
    fun begin(): CompletableDeferred<Result<Unit>> {
        val deferred = CompletableDeferred<Result<Unit>>()
        pending = deferred
        _state.value = TunnelState.CONNECTING
        return deferred
    }

    @Synchronized
    fun complete(result: Result<Unit>) {
        _state.value = if (result.isSuccess) TunnelState.CONNECTED else TunnelState.ERROR
        _connectedSince.value = if (result.isSuccess) System.currentTimeMillis() else null
        lastError = result.exceptionOrNull()?.message
        pending?.complete(result)
        pending = null
    }

    fun markStopped() {
        _state.value = TunnelState.IDLE
        _connectedSince.value = null
    }
}
