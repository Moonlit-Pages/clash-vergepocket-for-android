package io.github.moonlitpages.vergepocket.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "vergepocket_settings")

data class AppSettings(
    val activeProfileId: String = "",
    val mode: String = "rule",
    val apiBaseUrl: String = "https://api.openai.com/v1",
    val apiModel: String = "",
    val startOnBoot: Boolean = false,
    /** ISO 3166-1 alpha-2 target country for the TikTok location assistant; blank means unset. */
    val targetCountry: String = "",
    /**
     * Target country whose mock GPS should be restored when the system clears
     * test providers (for example after a reboot). Blank means the user does
     * not want mock GPS (or removed it explicitly).
     */
    val mockGpsCountry: String = "",
    /** Whether the user dismissed the first-run setup guide. */
    val onboardingDone: Boolean = false,
    /** JSON of a user-authored TargetCountryProfile; used when targetCountry == CUSTOM. */
    val customTargetProfile: String = "",
    /** Opt-in: also change the whole-device language/region to the target profile. */
    val syncSystemLocale: Boolean = false,
    /** System locale list captured before the first automatic switch, for one-tap restore. */
    val previousSystemLocales: String = "",
    /** Opt-in: route DoH through the target proxy group and reject all IPv6 at the TUN. */
    val dnsLeakGuard: Boolean = false,
    /** Preferred TikTok exit group name; blank means auto (PROXY, then first select). */
    val tiktokExitGroup: String = "",
    /** In-app UI language: "system", "zh", "en" or "ja". */
    val uiLanguage: String = "system",
    /** Selected major city id within targetCountry; blank means the country's default city. */
    val targetCityId: String = "",
    /** JP/US TikTok target-group health guard (same-country nodes first, else reject TikTok only). */
    val exitHealthGuardEnabled: Boolean = true,
    /** Enhance non-English chat prompts to English before sending (default on). */
    val enhancePromptBeforeSend: Boolean = true,
)

class SettingsStore(context: Context) {
    private val appContext = context.applicationContext

    val settings: Flow<AppSettings> = appContext.dataStore.data.map { prefs ->
        AppSettings(
            activeProfileId = prefs[ACTIVE_PROFILE] ?: "",
            mode = prefs[MODE] ?: "rule",
            apiBaseUrl = prefs[API_BASE_URL] ?: "https://api.openai.com/v1",
            apiModel = prefs[API_MODEL] ?: "",
            startOnBoot = prefs[START_ON_BOOT] ?: false,
            targetCountry = prefs[TARGET_COUNTRY] ?: "",
            mockGpsCountry = prefs[MOCK_GPS_COUNTRY] ?: "",
            onboardingDone = prefs[ONBOARDING_DONE] ?: false,
            customTargetProfile = prefs[CUSTOM_TARGET_PROFILE] ?: "",
            syncSystemLocale = prefs[SYNC_SYSTEM_LOCALE] ?: false,
            previousSystemLocales = prefs[PREVIOUS_SYSTEM_LOCALES] ?: "",
            dnsLeakGuard = prefs[DNS_LEAK_GUARD] ?: false,
            tiktokExitGroup = prefs[TIKTOK_EXIT_GROUP] ?: "",
            uiLanguage = prefs[UI_LANGUAGE] ?: "system",
            targetCityId = prefs[TARGET_CITY] ?: "",
            exitHealthGuardEnabled = prefs[EXIT_HEALTH_GUARD] ?: true,
            enhancePromptBeforeSend = prefs[ENHANCE_PROMPT] ?: true,
        )
    }

    suspend fun setActiveProfile(id: String) {
        appContext.dataStore.edit { it[ACTIVE_PROFILE] = id }
    }

    suspend fun setMode(mode: String) {
        appContext.dataStore.edit { it[MODE] = mode }
    }

    suspend fun setApiConfig(baseUrl: String, model: String) {
        appContext.dataStore.edit {
            it[API_BASE_URL] = baseUrl.trim()
            it[API_MODEL] = model.trim()
        }
    }

    suspend fun setStartOnBoot(enabled: Boolean) {
        appContext.dataStore.edit { it[START_ON_BOOT] = enabled }
    }

    suspend fun setTargetCountry(code: String) {
        appContext.dataStore.edit { it[TARGET_COUNTRY] = code.trim().uppercase() }
    }

    suspend fun setMockGpsCountry(code: String) {
        appContext.dataStore.edit { it[MOCK_GPS_COUNTRY] = code.trim().uppercase() }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        appContext.dataStore.edit { it[ONBOARDING_DONE] = done }
    }

    suspend fun setCustomTargetProfile(json: String) {
        appContext.dataStore.edit { it[CUSTOM_TARGET_PROFILE] = json }
    }

    suspend fun setSyncSystemLocale(enabled: Boolean) {
        appContext.dataStore.edit { it[SYNC_SYSTEM_LOCALE] = enabled }
    }

    suspend fun setPreviousSystemLocales(tags: String) {
        appContext.dataStore.edit {
            if (tags.isBlank()) it.remove(PREVIOUS_SYSTEM_LOCALES) else it[PREVIOUS_SYSTEM_LOCALES] = tags.trim()
        }
    }

    suspend fun setDnsLeakGuard(enabled: Boolean) {
        appContext.dataStore.edit { it[DNS_LEAK_GUARD] = enabled }
    }

    suspend fun setTiktokExitGroup(group: String) {
        appContext.dataStore.edit { it[TIKTOK_EXIT_GROUP] = group.trim() }
    }

    suspend fun setUiLanguage(language: String) {
        appContext.dataStore.edit { it[UI_LANGUAGE] = language.trim().lowercase() }
    }

    suspend fun setTargetCity(cityId: String) {
        appContext.dataStore.edit { it[TARGET_CITY] = cityId.trim() }
    }

    suspend fun setExitHealthGuard(enabled: Boolean) {
        appContext.dataStore.edit { it[EXIT_HEALTH_GUARD] = enabled }
    }

    suspend fun setEnhancePromptBeforeSend(enabled: Boolean) {
        appContext.dataStore.edit { it[ENHANCE_PROMPT] = enabled }
    }

    companion object {
        private val ACTIVE_PROFILE = stringPreferencesKey("active_profile_id")
        private val MODE = stringPreferencesKey("mode")
        private val API_BASE_URL = stringPreferencesKey("api_base_url")
        private val API_MODEL = stringPreferencesKey("api_model")
        private val START_ON_BOOT = booleanPreferencesKey("start_on_boot")
        private val TARGET_COUNTRY = stringPreferencesKey("target_country")
        private val MOCK_GPS_COUNTRY = stringPreferencesKey("mock_gps_country")
        private val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        private val CUSTOM_TARGET_PROFILE = stringPreferencesKey("custom_target_profile")
        private val SYNC_SYSTEM_LOCALE = booleanPreferencesKey("sync_system_locale")
        private val PREVIOUS_SYSTEM_LOCALES = stringPreferencesKey("previous_system_locales")
        private val DNS_LEAK_GUARD = booleanPreferencesKey("dns_leak_guard")
        private val TIKTOK_EXIT_GROUP = stringPreferencesKey("tiktok_exit_group")
        private val UI_LANGUAGE = stringPreferencesKey("ui_language")
        private val TARGET_CITY = stringPreferencesKey("target_city")
        private val EXIT_HEALTH_GUARD = booleanPreferencesKey("exit_health_guard")
        private val ENHANCE_PROMPT = booleanPreferencesKey("enhance_prompt_before_send")
    }
}
