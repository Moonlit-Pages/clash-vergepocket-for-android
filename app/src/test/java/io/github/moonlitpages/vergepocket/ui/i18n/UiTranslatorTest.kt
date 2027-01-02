package io.github.moonlitpages.vergepocket.ui.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class UiTranslatorTest {
    @Test
    fun resolvesExplicitPreferenceAndSystemLanguageFallbacks() {
        assertEquals("en", UiTranslator.resolveLanguage("en", "zh-CN"))
        assertEquals("ja", UiTranslator.resolveLanguage("ja", "en-US"))
        assertEquals("zh", UiTranslator.resolveLanguage("zh", "ja-JP"))
        assertEquals("en", UiTranslator.resolveLanguage("system", "en-GB"))
        assertEquals("ja", UiTranslator.resolveLanguage("system", "ja-JP"))
        assertEquals("zh", UiTranslator.resolveLanguage("system", "fr-FR"))
        assertEquals("zh", UiTranslator.resolveLanguage("unknown", "zh-CN"))
        assertEquals("zh", UiTranslator.resolveLanguage("system", "zh-Hans-CN"))
    }

    @Test
    fun translatesCuratedStaticUiTerms() {
        assertEquals("Home", UiTranslator.translate("首页", "en"))
        assertEquals("Profiles", UiTranslator.translate("配置", "en"))
        assertEquals("Start proxy", UiTranslator.translate("启动代理", "en"))
        assertEquals("プロキシを起動", UiTranslator.translate("启动代理", "ja"))
        assertEquals("Settings", UiTranslator.translate("设置", "en"))
        assertEquals("設定", UiTranslator.translate("设置", "ja"))
        assertEquals("Interface language", UiTranslator.translate("界面语言", "en"))
        assertEquals("表示言語", UiTranslator.translate("界面语言", "ja"))
        assertEquals("Proxy connected", UiTranslator.translate("代理已连接", "en"))
        assertEquals("TIKTOK REGION UNLOCK", UiTranslator.translate("TIKTOK 区域解锁", "en").uppercase(Locale.ROOT))
        assertEquals(
            "OPENAI COMPATIBLE CONVERSATIONAL INTERFACE",
            UiTranslator.translate("OpenAI 兼容对话接口", "en").uppercase(Locale.ROOT),
        )
        assertEquals("Starting proxy...", UiTranslator.translate("正在启动代理…", "en"))
        assertEquals("Stop", UiTranslator.translate("停止", "en"))
        assertEquals("VPN ステータス", UiTranslator.translate("VPN 状态", "ja"))
    }

    @Test
    fun translatesTemplatesAndNestedFallbackLabels() {
        assertEquals("Target policy group: Proxy", UiTranslator.translate("目标策略组：Proxy", "en"))
        assertEquals("現在のノード: 日本03", UiTranslator.translate("当前节点：日本03", "ja"))
        assertEquals(
            "Current node latency: 1062 ms (just detected)",
            UiTranslator.translate("当前节点延迟：1062 ms（刚刚探测）", "en"),
        )
        assertEquals(
            "Current configuration: 测试配置",
            UiTranslator.translate("当前配置：测试配置", "en"),
        )
    }

    @Test
    fun translatesMultilineTextAndKeepsUnknownOrDisabledTextIntact() {
        assertEquals(
            "Start proxy\nStop proxy",
            UiTranslator.translate("启动代理\n停止代理", "en"),
        )
        assertEquals("启动代理", UiTranslator.translate("启动代理", "zh"))
        assertEquals("启动代理", UiTranslator.translate("启动代理", "en", localize = false))
        assertEquals("未收录的字符串", UiTranslator.translate("未收录的字符串", "en"))
    }

    @Test
    fun translatesTheMultilineTikTokCacheCleanupGuide() {
        val content = "1. 点下方“打开应用信息”进入系统应用详情页。\n" +
            "2. 找到“存储”或“存储和缓存”。\n" +
            "3. 只点“清除缓存”；不要点“清除存储 / 清除数据”，否则可能丢失登录态和本地草稿。\n" +
            "4. 返回桌面重新打开 TikTok。\n" +
            "当前包：com.ss.android.ugc.trill。若应用详情页布局因 OEM 不同，请按系统实际按钮文字操作。"
        val english = UiTranslator.translate(content, "en")
        assertTrue(english.startsWith("1. Tap \"Open app info\""))
        assertTrue(english.contains("Current package: com.ss.android.ugc.trill."))
        assertEquals(5, english.split("\n").size)
        assertTrue(UiTranslator.translate(content, "ja").startsWith("1. 下の"))
    }

    @Test
    fun dictionariesHaveMatchingKeysAndPlaceholders() {
        val placeholders = Regex("<(\\d+)>")
        assertTrue(UiTranslations.en.size > 1000)
        assertEquals(UiTranslations.en.keys, UiTranslations.ja.keys)
        for (key in UiTranslations.en.keys) {
            for (map in listOf(UiTranslations.en, UiTranslations.ja)) {
                val value = map.getValue(key)
                assertTrue("blank translation for $key", value.isNotBlank())
                assertEquals(
                    "placeholder mismatch for $key",
                    placeholders.findAll(key).map { it.groupValues[1] }.sorted().toList(),
                    placeholders.findAll(value).map { it.groupValues[1] }.sorted().toList(),
                )
            }
        }
    }
}
