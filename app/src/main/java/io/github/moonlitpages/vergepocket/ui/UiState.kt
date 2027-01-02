package io.github.moonlitpages.vergepocket.ui

import io.github.moonlitpages.vergepocket.core.ChatMessage
import io.github.moonlitpages.vergepocket.core.ExitProbeResult
import io.github.moonlitpages.vergepocket.core.ProfileMeta
import io.github.moonlitpages.vergepocket.core.ValidationReport
import io.github.moonlitpages.vergepocket.data.AppSettings
import io.github.moonlitpages.vergepocket.engine.TrafficSample
import io.github.moonlitpages.vergepocket.vpn.VpnPhase
import io.github.moonlitpages.vergepocket.vpn.ExitGuardStatus

data class GroupView(
    val name: String,
    val type: String,
    val members: List<String>,
    val selected: String?,
    val selectable: Boolean,
    /** Last delay recorded by the core for the selected leaf, if any. */
    val selectedDelayMs: Int? = null,
)

data class TikTokConnectionView(
    val host: String,
    val network: String,
    val rule: String,
    val chains: List<String>,
)

data class TikTokDiagnosticsState(
    val loading: Boolean = false,
    val error: String? = null,
    val targetGroup: String? = null,
    val selectedNode: String? = null,
    val delayMs: Int? = null,
    val connections: List<TikTokConnectionView> = emptyList(),
    val totalConnections: Int = 0,
    val refreshedAt: Long = 0L,
)

data class ProviderInfoView(
    val name: String,
    val type: String,
    val vehicleType: String,
    val count: Int,
    val updatedAt: String,
)

data class ProviderDiagnosticsState(
    val loading: Boolean = false,
    val error: String? = null,
    val providers: List<ProviderInfoView> = emptyList(),
    val refreshErrors: List<String> = emptyList(),
    val refreshedAt: Long = 0L,
)

data class OpenedProfile(
    val meta: ProfileMeta,
    val yaml: String,
    val report: ValidationReport,
    val messages: List<ChatMessage> = emptyList(),
    val chatBusy: Boolean = false,
    /** True while a non-English draft is being enhanced/translated before sending. */
    val chatEnhancing: Boolean = false,
    /** Enhanced English prompt waiting to be placed in the composer for user review. */
    val enhancedPrompt: String? = null,
    /** Last enhancement failure shown inline on the chat composer (retry or send original). */
    val enhanceError: String? = null,
)

data class ExitProbeState(
    val busy: Boolean = false,
    val result: ExitProbeResult? = null,
    val error: String? = null,
)

data class UiState(
    val bootstrapped: Boolean = false,
    val profiles: List<ProfileMeta> = emptyList(),
    val active: ProfileMeta? = null,
    val activeYaml: String = "",
    val activeReport: ValidationReport? = null,
    val settings: AppSettings = AppSettings(),
    val phase: VpnPhase = VpnPhase.Stopped,
    val exitGuard: ExitGuardStatus = ExitGuardStatus(),
    val traffic: TrafficSample = TrafficSample(),
    val groups: List<GroupView> = emptyList(),
    val tiktokDiagnostics: TikTokDiagnosticsState = TikTokDiagnosticsState(),
    val providerDiagnostics: ProviderDiagnosticsState = ProviderDiagnosticsState(),
    val opened: OpenedProfile? = null,
    val apiKeyStored: Boolean = false,
    val apiKeyAvailable: Boolean = false,
    val message: String? = null,
    val importFailure: String? = null,
    val busy: Boolean = false,
    val exitProbe: ExitProbeState = ExitProbeState(),
)
