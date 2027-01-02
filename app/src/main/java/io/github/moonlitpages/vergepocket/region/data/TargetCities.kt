package io.github.moonlitpages.vergepocket.region.data

/** A selectable reference city within a target country. */
data class TargetCity(
    val id: String,
    val name: String,
    val timezone: String,
    val latitude: Double,
    val longitude: Double,
)

/**
 * Curated major cities for the most common target countries. Countries without
 * a curated list keep their single profile city. Selecting a city changes only
 * the reference coordinates and timezone; country code, language, SIM carrier
 * and VPN exit matching stay unchanged.
 */
object TargetCities {
    private val CURATED: Map<String, List<TargetCity>> = mapOf(
        "US" to listOf(
            TargetCity("US-NYC", "纽约", "America/New_York", 40.7128, -74.0060),
            TargetCity("US-LAX", "洛杉矶", "America/Los_Angeles", 34.0522, -118.2437),
            TargetCity("US-CHI", "芝加哥", "America/Chicago", 41.8781, -87.6298),
            TargetCity("US-HOU", "休斯敦", "America/Chicago", 29.7604, -95.3698),
            TargetCity("US-PHX", "菲尼克斯", "America/Phoenix", 33.4484, -112.0740),
            TargetCity("US-MIA", "迈阿密", "America/New_York", 25.7617, -80.1918),
            TargetCity("US-SEA", "西雅图", "America/Los_Angeles", 47.6062, -122.3321),
            TargetCity("US-SFO", "旧金山", "America/Los_Angeles", 37.7749, -122.4194),
            TargetCity("US-BOS", "波士顿", "America/New_York", 42.3601, -71.0589),
            TargetCity("US-IAD", "华盛顿", "America/New_York", 38.9072, -77.0369),
        ),
        "JP" to listOf(
            TargetCity("JP-TYO", "东京", "Asia/Tokyo", 35.6762, 139.6503),
            TargetCity("JP-OSA", "大阪", "Asia/Tokyo", 34.6937, 135.5023),
            TargetCity("JP-NGO", "名古屋", "Asia/Tokyo", 35.1815, 136.9066),
            TargetCity("JP-FUK", "福冈", "Asia/Tokyo", 33.5904, 130.4017),
            TargetCity("JP-CTS", "札幌", "Asia/Tokyo", 43.0618, 141.3545),
        ),
        "GB" to listOf(
            TargetCity("GB-LON", "伦敦", "Europe/London", 51.5074, -0.1278),
            TargetCity("GB-MAN", "曼彻斯特", "Europe/London", 53.4808, -2.2426),
            TargetCity("GB-BHM", "伯明翰", "Europe/London", 52.4862, -1.8904),
            TargetCity("GB-EDI", "爱丁堡", "Europe/London", 55.9533, -3.1883),
            TargetCity("GB-GLA", "格拉斯哥", "Europe/London", 55.8642, -4.2518),
        ),
        "CA" to listOf(
            TargetCity("CA-YTO", "多伦多", "America/Toronto", 43.6532, -79.3832),
            TargetCity("CA-YVR", "温哥华", "America/Vancouver", 49.2827, -123.1207),
            TargetCity("CA-YUL", "蒙特利尔", "America/Toronto", 45.5017, -73.5673),
            TargetCity("CA-YYC", "卡尔加里", "America/Edmonton", 51.0447, -114.0719),
            TargetCity("CA-YOW", "渥太华", "America/Toronto", 45.4215, -75.6972),
        ),
        "AU" to listOf(
            TargetCity("AU-SYD", "悉尼", "Australia/Sydney", -33.8688, 151.2093),
            TargetCity("AU-MEL", "墨尔本", "Australia/Melbourne", -37.8136, 144.9631),
            TargetCity("AU-BNE", "布里斯班", "Australia/Brisbane", -27.4698, 153.0251),
            TargetCity("AU-PER", "珀斯", "Australia/Perth", -31.9539, 115.8570),
            TargetCity("AU-ADL", "阿德莱德", "Australia/Adelaide", -34.9285, 138.6007),
        ),
        "DE" to listOf(
            TargetCity("DE-BER", "柏林", "Europe/Berlin", 52.5200, 13.4050),
            TargetCity("DE-MUC", "慕尼黑", "Europe/Berlin", 48.1351, 11.5820),
            TargetCity("DE-FRA", "法兰克福", "Europe/Berlin", 50.1109, 8.6821),
            TargetCity("DE-HAM", "汉堡", "Europe/Berlin", 53.5511, 9.9937),
            TargetCity("DE-CGN", "科隆", "Europe/Berlin", 50.9375, 6.9603),
        ),
        "FR" to listOf(
            TargetCity("FR-PAR", "巴黎", "Europe/Paris", 48.8566, 2.3522),
            TargetCity("FR-LYS", "里昂", "Europe/Paris", 45.7640, 4.8357),
            TargetCity("FR-MRS", "马赛", "Europe/Paris", 43.2965, 5.3698),
            TargetCity("FR-TLS", "图卢兹", "Europe/Paris", 43.6047, 1.4442),
            TargetCity("FR-NCE", "尼斯", "Europe/Paris", 43.7102, 7.2620),
        ),
        "IT" to listOf(
            TargetCity("IT-ROM", "罗马", "Europe/Rome", 41.9028, 12.4964),
            TargetCity("IT-MIL", "米兰", "Europe/Rome", 45.4642, 9.1900),
            TargetCity("IT-NAP", "那不勒斯", "Europe/Rome", 40.8518, 14.2681),
            TargetCity("IT-TRN", "都灵", "Europe/Rome", 45.0703, 7.6869),
        ),
        "ES" to listOf(
            TargetCity("ES-MAD", "马德里", "Europe/Madrid", 40.4168, -3.7038),
            TargetCity("ES-BCN", "巴塞罗那", "Europe/Madrid", 41.3874, 2.1686),
            TargetCity("ES-VLC", "瓦伦西亚", "Europe/Madrid", 39.4699, -0.3763),
            TargetCity("ES-SVQ", "塞维利亚", "Europe/Madrid", 37.3891, -5.9845),
        ),
        "KR" to listOf(
            TargetCity("KR-SEL", "首尔", "Asia/Seoul", 37.5665, 126.9780),
            TargetCity("KR-PUS", "釜山", "Asia/Seoul", 35.1796, 129.0756),
            TargetCity("KR-ICN", "仁川", "Asia/Seoul", 37.4563, 126.7052),
            TargetCity("KR-TAE", "大邱", "Asia/Seoul", 35.8714, 128.6014),
        ),
        "TW" to listOf(
            TargetCity("TW-TPE", "台北", "Asia/Taipei", 25.0330, 121.5654),
            TargetCity("TW-KHH", "高雄", "Asia/Taipei", 22.6273, 120.3014),
            TargetCity("TW-TXG", "台中", "Asia/Taipei", 24.1477, 120.6736),
            TargetCity("TW-TNN", "台南", "Asia/Taipei", 22.9999, 120.2269),
        ),
        "CN" to listOf(
            TargetCity("CN-SHA", "上海", "Asia/Shanghai", 31.2304, 121.4737),
            TargetCity("CN-BJS", "北京", "Asia/Shanghai", 39.9042, 116.4074),
            TargetCity("CN-CAN", "广州", "Asia/Shanghai", 23.1291, 113.2644),
            TargetCity("CN-SZX", "深圳", "Asia/Shanghai", 22.5431, 114.0579),
            TargetCity("CN-CTU", "成都", "Asia/Shanghai", 30.5728, 104.0668),
        ),
    )

    fun hasCuratedCities(code: String): Boolean = CURATED.containsKey(code.trim().uppercase())

    fun forProfile(
        profile: TargetCountryProfile,
        allowPresets: Boolean = true,
        includeOwnCity: Boolean = false,
    ): List<TargetCity> {
        val curated = if (allowPresets) CURATED[profile.code.trim().uppercase()] else null
        val own = TargetCity(
            id = "OWN-${profile.code.trim().uppercase()}",
            name = profile.city,
            timezone = profile.timezone,
            latitude = profile.latitude,
            longitude = profile.longitude,
        )
        return when {
            curated.isNullOrEmpty() -> listOf(own)
            includeOwnCity -> listOf(own) + curated.filterNot { it.name == own.name }
            else -> curated
        }
    }

    fun selected(
        profile: TargetCountryProfile,
        cityId: String,
        allowPresets: Boolean = true,
        includeOwnCity: Boolean = false,
    ): TargetCity {
        val cities = forProfile(profile, allowPresets, includeOwnCity)
        return cities.firstOrNull { it.id == cityId } ?: cities.first()
    }

    /** Applies the selected city's name, timezone and coordinates to a copy of the profile. */
    fun apply(
        profile: TargetCountryProfile,
        cityId: String,
        allowPresets: Boolean = true,
        includeOwnCity: Boolean = false,
    ): TargetCountryProfile {
        val city = selected(profile, cityId, allowPresets, includeOwnCity)
        return profile.copy(
            city = city.name,
            timezone = city.timezone,
            latitude = city.latitude,
            longitude = city.longitude,
        )
    }
}
