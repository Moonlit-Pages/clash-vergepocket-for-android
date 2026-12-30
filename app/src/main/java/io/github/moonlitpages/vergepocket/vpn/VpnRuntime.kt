package io.github.moonlitpages.vergepocket.vpn

import kotlinx.coroutines.flow.MutableStateFlow

sealed interface VpnPhase {
    data object Stopped : VpnPhase
    data object Starting : VpnPhase
    data class Running(val profileName: String) : VpnPhase
    data class Failed(val message: String) : VpnPhase
}

object VpnRuntime {
    val phase = MutableStateFlow<VpnPhase>(VpnPhase.Stopped)
    val notice = MutableStateFlow<String?>(null)
}
