package io.github.moonlitpages.vergepocket.vpn

import kotlinx.coroutines.flow.MutableStateFlow

sealed interface VpnPhase {
    data object Stopped : VpnPhase
    data object Starting : VpnPhase
    data class Running(val profileName: String) : VpnPhase
    data class Failed(val message: String) : VpnPhase
}

data class ExitGuardStatus(
    val active: Boolean = false,
    val rejectingTikTok: Boolean = false,
    val country: String = "",
    val currentLeaf: String? = null,
    val chosenLeaf: String? = null,
    val currentDelayMs: Int? = null,
)

object VpnRuntime {
    val phase = MutableStateFlow<VpnPhase>(VpnPhase.Stopped)
    val notice = MutableStateFlow<String?>(null)
    val exitGuardStatus = MutableStateFlow(ExitGuardStatus())

    /** Read by VergeVpnService when building the runtime YAML (same app process). */
    @Volatile
    var exitGuardRejectTikTok: Boolean = false
}
