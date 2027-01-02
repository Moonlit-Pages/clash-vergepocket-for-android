package io.github.moonlitpages.vergepocket.region.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.ZoneId
import java.util.Locale

/**
 * One deterministic "target country" profile used by the location-consistency
 * assistant. Values are intentionally static and public: timezone, TikTok app
 * language/region, a representative city coordinate and a carrier name already
 * present in [PresetCarriers]. They are hints for consistent signals, not a
 * claim that TikTok will accept the device or recommend local videos.
 */
@Serializable
data class TargetCountryProfile(
    val code: String,
    val name: String,
    val timezone: String,
    val city: String,
    val locale: String,
    val latitude: Double,
    val longitude: Double,
    val defaultCarrier: String?,
    val nodeAliases: List<String>,
)

/** Profiles cover exactly the countries offered by the SIM override UI. */
object TargetCountryProfiles {
    const val CUSTOM_KEY = "CUSTOM"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val codePattern = Regex("^[A-Z]{2}$")
    private val localePattern = Regex("^[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8})*$")

    private data class Raw(
        val code: String,
        val timezone: String,
        val city: String,
        val locale: String,
        val latitude: Double,
        val longitude: Double,
        val aliases: List<String>,
    )

    private val raw = listOf(
        Raw("CN", "Asia/Shanghai", "上海", "zh-CN", 31.2304, 121.4737, listOf("中国", "China", "大陆", "CN", "Shanghai", "Beijing")),
        Raw("HK", "Asia/Hong_Kong", "香港", "zh-HK", 22.3193, 114.1694, listOf("香港", "Hong Kong", "HK", "HKG")),
        Raw("MO", "Asia/Macau", "澳门", "zh-MO", 22.1987, 113.5439, listOf("澳门", "Macau", "Macao", "MO")),
        Raw("TW", "Asia/Taipei", "台北", "zh-TW", 25.0330, 121.5654, listOf("台湾", "臺灣", "Taiwan", "TW", "Taipei", "台北")),
        Raw("JP", "Asia/Tokyo", "东京", "ja-JP", 35.6762, 139.6503, listOf("日本", "Japan", "JP", "东京", "Tokyo", "大阪", "Osaka")),
        Raw("KR", "Asia/Seoul", "首尔", "ko-KR", 37.5665, 126.9780, listOf("韩国", "韓國", "Korea", "KR", "首尔", "Seoul")),
        Raw("US", "America/New_York", "纽约", "en-US", 40.7128, -74.0060, listOf("美国", "美國", "United States", "USA", "US", "纽约", "New York", "洛杉矶", "Los Angeles", "旧金山", "San Francisco", "圣何塞", "San Jose", "西雅图", "Seattle", "芝加哥", "Chicago", "达拉斯", "Dallas", "迈阿密", "Miami", "硅谷", "Silicon Valley", "华盛顿", "Washington", "波士顿", "Boston")),
        Raw("GB", "Europe/London", "伦敦", "en-GB", 51.5074, -0.1278, listOf("英国", "英國", "United Kingdom", "UK", "GB", "伦敦", "London")),
        Raw("DE", "Europe/Berlin", "柏林", "de-DE", 52.5200, 13.4050, listOf("德国", "德國", "Germany", "DE", "柏林", "Berlin", "法兰克福", "Frankfurt")),
        Raw("FR", "Europe/Paris", "巴黎", "fr-FR", 48.8566, 2.3522, listOf("法国", "法國", "France", "FR", "巴黎", "Paris")),
        Raw("IT", "Europe/Rome", "罗马", "it-IT", 41.9028, 12.4964, listOf("意大利", "义大利", "Italy", "IT", "罗马", "Rome", "米兰", "Milan")),
        Raw("ES", "Europe/Madrid", "马德里", "es-ES", 40.4168, -3.7038, listOf("西班牙", "Spain", "ES", "马德里", "Madrid")),
        Raw("PT", "Europe/Lisbon", "里斯本", "pt-PT", 38.7223, -9.1393, listOf("葡萄牙", "Portugal", "PT", "里斯本", "Lisbon")),
        Raw("RU", "Europe/Moscow", "莫斯科", "ru-RU", 55.7558, 37.6173, listOf("俄罗斯", "俄羅斯", "Russia", "RU", "莫斯科", "Moscow")),
        Raw("IN", "Asia/Kolkata", "新德里", "en-IN", 28.6139, 77.2090, listOf("印度", "India", "IN", "新德里", "New Delhi", "孟买", "Mumbai")),
        Raw("AU", "Australia/Sydney", "悉尼", "en-AU", -33.8688, 151.2093, listOf("澳大利亚", "澳洲", "Australia", "AU", "悉尼", "Sydney")),
        Raw("NZ", "Pacific/Auckland", "奥克兰", "en-NZ", -36.8485, 174.7633, listOf("新西兰", "New Zealand", "NZ", "奥克兰", "Auckland")),
        Raw("SG", "Asia/Singapore", "新加坡", "en-SG", 1.3521, 103.8198, listOf("新加坡", "Singapore", "SG")),
        Raw("MY", "Asia/Kuala_Lumpur", "吉隆坡", "ms-MY", 3.1390, 101.6869, listOf("马来西亚", "Malaysia", "MY", "吉隆坡", "Kuala Lumpur")),
        Raw("TH", "Asia/Bangkok", "曼谷", "th-TH", 13.7563, 100.5018, listOf("泰国", "Thailand", "TH", "曼谷", "Bangkok")),
        Raw("VN", "Asia/Ho_Chi_Minh", "胡志明市", "vi-VN", 10.8231, 106.6297, listOf("越南", "Vietnam", "VN", "胡志明", "Ho Chi Minh")),
        Raw("ID", "Asia/Jakarta", "雅加达", "id-ID", -6.2088, 106.8456, listOf("印尼", "印度尼西亚", "Indonesia", "ID", "雅加达", "Jakarta")),
        Raw("PH", "Asia/Manila", "马尼拉", "en-PH", 14.5995, 120.9842, listOf("菲律宾", "Philippines", "PH", "马尼拉", "Manila")),
        Raw("CA", "America/Toronto", "多伦多", "en-CA", 43.6532, -79.3832, listOf("加拿大", "Canada", "CA", "多伦多", "Toronto", "温哥华", "Vancouver")),
        Raw("MX", "America/Mexico_City", "墨西哥城", "es-MX", 19.4326, -99.1332, listOf("墨西哥", "Mexico", "MX", "墨西哥城", "Mexico City")),
        Raw("BR", "America/Sao_Paulo", "圣保罗", "pt-BR", -23.5505, -46.6333, listOf("巴西", "Brazil", "BR", "圣保罗", "Sao Paulo", "São Paulo")),
        Raw("AR", "America/Argentina/Buenos_Aires", "布宜诺斯艾利斯", "es-AR", -34.6037, -58.3816, listOf("阿根廷", "Argentina", "AR", "布宜诺斯艾利斯", "Buenos Aires")),
        Raw("ZA", "Africa/Johannesburg", "约翰内斯堡", "en-ZA", -26.2041, 28.0473, listOf("南非", "South Africa", "ZA", "约翰内斯堡", "Johannesburg")),
    )

    val all: List<TargetCountryProfile> = CountryPresets.countries.mapNotNull { country ->
        val entry = raw.firstOrNull { it.code == country.code } ?: return@mapNotNull null
        val carrier = PresetCarriers.presets
            .firstOrNull { it.region == entry.code && it.name != "自定义" }
            ?.displayName
        TargetCountryProfile(
            code = country.code,
            name = country.name,
            timezone = entry.timezone,
            city = entry.city,
            locale = entry.locale,
            latitude = entry.latitude,
            longitude = entry.longitude,
            defaultCarrier = carrier,
            nodeAliases = entry.aliases,
        )
    }

    private val byCode = all.associateBy { it.code }

    fun forCode(code: String): TargetCountryProfile? = byCode[code.trim().uppercase()]

    fun encode(profile: TargetCountryProfile): String = json.encodeToString(profile)

    fun decodeCustom(text: String): TargetCountryProfile? {
        if (text.isBlank()) return null
        return runCatching {
            validateCustom(json.decodeFromString<TargetCountryProfile>(text))
        }.getOrNull()
    }

    /**
     * Normalizes and validates a user-authored profile. Country code must be
     * two ASCII letters, timezone a valid IANA id, locale a BCP-47-like tag,
     * coordinates finite in range. The user's name/code are added as aliases.
     */
    fun validateCustom(raw: TargetCountryProfile): TargetCountryProfile? {
        val code = raw.code.trim().uppercase()
        if (!codePattern.matches(code)) return null
        val timezone = raw.timezone.trim()
        if (timezone.isEmpty() || runCatching { ZoneId.of(timezone) }.isFailure) return null
        val locale = raw.locale.trim()
        if (!localePattern.matches(locale) || Locale.forLanguageTag(locale).language.isBlank()) return null
        if (!raw.latitude.isFinite() || raw.latitude !in -90.0..90.0) return null
        if (!raw.longitude.isFinite() || raw.longitude !in -180.0..180.0) return null
        val name = raw.name.trim().ifBlank { code }
        val city = raw.city.trim().ifBlank { code }
        val carrier = raw.defaultCarrier?.trim()?.takeIf { it.isNotEmpty() }
        val aliases = (raw.nodeAliases + name + code)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        return raw.copy(
            code = code,
            name = name,
            timezone = timezone,
            city = city,
            locale = locale,
            defaultCarrier = carrier,
            nodeAliases = aliases,
        )
    }

    /** Two-letter flag emoji for a country code, or an empty string. */
    fun flagOf(code: String): String {
        val upper = code.trim().uppercase()
        if (upper.length != 2 || upper.any { it !in 'A'..'Z' }) return ""
        val base = 0x1F1E6
        return buildString {
            appendCodePoint(base + (upper[0] - 'A'))
            appendCodePoint(base + (upper[1] - 'A'))
        }
    }
}

/**
 * Best-effort matching of proxy node names to a country. Node names are chosen
 * by the subscription provider and never guarantee the real exit location.
 */
object CountryNodeMatcher {
    fun matches(nodeName: String, profile: TargetCountryProfile): Boolean {
        val flag = TargetCountryProfiles.flagOf(profile.code)
        if (flag.isNotEmpty() && nodeName.contains(flag)) return true
        val lower = nodeName.lowercase()
        return (listOf(profile.name) + profile.nodeAliases).any { alias ->
            val needle = alias.trim().lowercase()
            if (needle.isEmpty()) return@any false
            if (needle.all { it.code < 128 }) {
                Regex("(?<![a-z])" + Regex.escape(needle) + "(?![a-z])").containsMatchIn(lower)
            } else {
                lower.contains(needle)
            }
        }
    }

    fun matches(nodeName: String, countryCode: String): Boolean {
        val profile = TargetCountryProfiles.forCode(countryCode) ?: return false
        return matches(nodeName, profile)
    }

    fun candidates(nodeNames: List<String>, countryCode: String): List<String> =
        nodeNames.filter { matches(it, countryCode) }
}

/** A view of one core proxy/group entry, enough to plan a select switch. */
data class ExitGroup(
    val name: String,
    val type: String,
    val members: List<String>,
    val selected: String?,
)

data class ExitSwitch(val group: String, val member: String)

data class ExitPlan(val switches: List<ExitSwitch>, val selectedNode: String)

/**
 * Chooses a leaf node matching the target country inside the TikTok egress
 * group (or one nested select group). Only select groups can be switched;
 * url-test/fallback groups are left to the core.
 */
object CountryExitPlanner {
    const val SELECTOR_TYPE = "Selector"

    fun plan(
        targetGroupName: String,
        groups: Map<String, ExitGroup>,
        countryCode: String,
    ): ExitPlan? = TargetCountryProfiles.forCode(countryCode)?.let { plan(targetGroupName, groups, it) }

    fun plan(
        targetGroupName: String,
        groups: Map<String, ExitGroup>,
        profile: TargetCountryProfile,
    ): ExitPlan? = plans(targetGroupName, groups, profile).firstOrNull()

    /** All same-country selectable leaf plans in stable preference order. */
    fun plans(
        targetGroupName: String,
        groups: Map<String, ExitGroup>,
        profile: TargetCountryProfile,
    ): List<ExitPlan> {
        val root = groups[targetGroupName] ?: return emptyList()
        if (root.type != SELECTOR_TYPE) return emptyList()
        fun isGroup(name: String): Boolean = groups[name]?.members?.isNotEmpty() == true
        fun matchingLeaves(group: ExitGroup): List<String> =
            group.members.filter { !isGroup(it) && CountryNodeMatcher.matches(it, profile) }

        val result = mutableListOf<ExitPlan>()
        matchingLeaves(root).forEach { leaf ->
            result += ExitPlan(listOf(ExitSwitch(root.name, leaf)), leaf)
        }

        val subGroups = buildList {
            root.selected?.takeIf { isGroup(it) }?.let { add(it) }
            root.members.filterTo(this) { isGroup(it) && it != root.selected }
        }
        for (subName in subGroups) {
            val sub = groups[subName] ?: continue
            if (sub.type != SELECTOR_TYPE) continue
            matchingLeaves(sub).forEach { leaf ->
                result += ExitPlan(
                    switches = listOf(
                        ExitSwitch(sub.name, leaf),
                        ExitSwitch(root.name, sub.name),
                    ),
                    selectedNode = leaf,
                )
            }
        }
        return result
    }
}
