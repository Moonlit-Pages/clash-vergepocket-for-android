package io.github.moonlitpages.vergepocket.ui

import io.github.moonlitpages.vergepocket.core.ChatMessage
import io.github.moonlitpages.vergepocket.core.ExitProbeResult
import io.github.moonlitpages.vergepocket.core.ProfileMeta
import io.github.moonlitpages.vergepocket.core.ValidationReport
import io.github.moonlitpages.vergepocket.data.AppSettings
import io.github.moonlitpages.vergepocket.engine.TrafficSample
import io.github.moonlitpages.vergepocket.vpn.VpnPhase

data class GroupView(
    val name: String,
    val type: String,
    val members: List<String>,
    val selected: String?,
    val selectable: Boolean,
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
    val traffic: TrafficSample = TrafficSample(),
    val groups: List<GroupView> = emptyList(),
    val opened: OpenedProfile? = null,
    val apiKeyStored: Boolean = false,
    val apiKeyAvailable: Boolean = false,
    val message: String? = null,
    val importFailure: String? = null,
    val busy: Boolean = false,
    val exitProbe: ExitProbeState = ExitProbeState(),
)
