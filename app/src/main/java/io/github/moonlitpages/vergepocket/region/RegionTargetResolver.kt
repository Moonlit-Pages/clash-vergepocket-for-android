package io.github.moonlitpages.vergepocket.region

import io.github.moonlitpages.vergepocket.region.data.TargetCities
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfile
import io.github.moonlitpages.vergepocket.region.data.TargetCountryProfiles

/**
 * Pure resolution of the selected country/custom profile plus an optional major
 * city. Kept outside RegionViewModel so the city/archive fallback rules can be
 * tested without Android or DataStore.
 */
object RegionTargetResolver {
    fun resolve(
        targetCountry: String,
        customTargetProfile: String,
        targetCityId: String,
    ): TargetCountryProfile? {
        val custom = targetCountry == TargetCountryProfiles.CUSTOM_KEY
        val base = if (custom) {
            TargetCountryProfiles.decodeCustom(customTargetProfile)
        } else {
            TargetCountryProfiles.forCode(targetCountry)
        }
        return base?.let {
            TargetCities.apply(it, targetCityId, allowPresets = true, includeOwnCity = custom)
        }
    }

    /** The country code used for exit/guard matching (a custom profile uses its own code). */
    fun countryCode(targetCountry: String, customTargetProfile: String): String {
        val code = if (targetCountry == TargetCountryProfiles.CUSTOM_KEY) {
            TargetCountryProfiles.decodeCustom(customTargetProfile)?.code.orEmpty()
        } else {
            targetCountry
        }
        return code.trim().uppercase()
    }
}
