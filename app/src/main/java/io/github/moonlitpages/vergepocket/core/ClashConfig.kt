package io.github.moonlitpages.vergepocket.core

/**
 * Editable view over a Clash/Mihomo YAML document. Unknown top-level keys and
 * unknown per-entry fields are preserved because the source of truth is an
 * ordered generic map, not a lossy fixed data class.
 */
class ClashConfig(root: Map<String, Any?>) {
    val root: LinkedHashMap<String, Any?> = deepCopyMap(root)

    fun toYaml(): String = YamlCodec.dump(root)
    fun copy(): ClashConfig = ClashConfig(root)

    fun proxyEntries(): List<Map<String, Any?>> = mapEntries("proxies")
    fun groupEntries(): List<Map<String, Any?>> = mapEntries("proxy-groups")
    fun ruleEntries(): List<String> = (root["rules"] as? List<*>)?.filterIsInstance<String>() ?: emptyList()

    fun upsertProxy(proxy: Map<String, Any?>, originalName: String? = null) = upsertEntry("proxies", proxy, originalName)
    fun removeProxy(name: String) = removeEntry("proxies", name)
    fun upsertGroup(group: Map<String, Any?>, originalName: String? = null) = upsertEntry("proxy-groups", group, originalName)
    fun removeGroup(name: String) = removeEntry("proxy-groups", name)

    fun addRule(rule: String) {
        val list = mutableSection("rules")
        list.add(rule.trim())
    }

    fun updateRule(index: Int, rule: String) {
        val list = mutableSection("rules")
        if (index !in list.indices) throw IndexOutOfBoundsException("规则不存在")
        list[index] = rule.trim()
    }

    fun removeRule(index: Int) {
        val list = mutableSection("rules")
        if (index !in list.indices) throw IndexOutOfBoundsException("规则不存在")
        list.removeAt(index)
    }

    fun moveRule(index: Int, delta: Int) {
        val list = mutableSection("rules")
        val target = index + delta
        if (index !in list.indices || target !in list.indices) return
        val value = list.removeAt(index)
        list.add(target, value)
    }

    fun string(key: String): String? = root[key] as? String
    fun int(key: String): Int? = (root[key] as? Number)?.toInt()
    fun bool(key: String): Boolean? = root[key] as? Boolean

    fun setValue(key: String, value: Any?) {
        if (value == null) root.remove(key) else root[key] = deepCopy(value)
    }

    @Suppress("UNCHECKED_CAST")
    fun mutableSection(key: String): MutableList<Any?> {
        return when (val current = root[key]) {
            null -> ArrayList<Any?>().also { root[key] = it }
            is MutableList<*> -> current as MutableList<Any?>
            is List<*> -> ArrayList(current).also { root[key] = it }
            else -> throw IllegalStateException("$key 必须是 YAML 列表")
        }
    }

    private fun mapEntries(key: String): List<Map<String, Any?>> {
        val value = root[key] as? List<*> ?: return emptyList()
        @Suppress("UNCHECKED_CAST")
        return value.filterIsInstance<Map<String, Any?>>()
    }

    private fun upsertEntry(key: String, entry: Map<String, Any?>, originalName: String?) {
        val list = mutableSection(key)
        val name = entry["name"] as? String
        if (originalName != null) {
            list.removeAll { it is Map<*, *> && it["name"] == originalName && it["name"] != name }
        }
        val index = list.indexOfFirst { it is Map<*, *> && name != null && it["name"] == name }
        if (index >= 0) list[index] = LinkedHashMap(entry) else list.add(LinkedHashMap(entry))
    }

    private fun removeEntry(key: String, name: String) {
        mutableSection(key).removeAll { it is Map<*, *> && it["name"] == name }
    }

    companion object {
        val TEMPLATE_YAML = """
            mixed-port: 7890
            allow-lan: false
            mode: rule
            log-level: info
            ipv6: false
            dns:
              enable: true
              ipv6: false
              enhanced-mode: fake-ip
              fake-ip-range: 198.18.0.1/16
              default-nameserver:
                - 223.5.5.5
                - 119.29.29.29
              nameserver:
                - 223.5.5.5
                - 119.29.29.29
            proxies: []
            proxy-groups:
              - name: PROXY
                type: select
                proxies:
                  - DIRECT
            rules:
              - MATCH,PROXY
        """.trimIndent()

        fun parse(text: String): ClashConfig = ClashConfig(YamlCodec.parse(text))
        fun template(): ClashConfig = parse(TEMPLATE_YAML)
        fun fromRoot(root: Map<String, Any?>): ClashConfig = ClashConfig(root)
    }
}

/** Builds the effective profile handed to the embedded core. */
object RuntimeConfigBuilder {
    fun forVpn(config: ClashConfig, mode: String): ClashConfig {
        val root = deepCopyMap(config.root)
        // The Android app owns the TUN fd and the controller is not needed.
        root.remove("tun")
        root.remove("external-controller")
        root.remove("external-controller-tls")
        root.remove("external-controller-unix")
        root.remove("external-controller-pipe")
        root.remove("external-controller-cors")
        root.remove("secret")
        root["mode"] = mode
        // The VPN interface is IPv4-only in this client.
        root["ipv6"] = false
        root["log-level"] = config.string("log-level") ?: "info"

        val dns = when (val existing = root["dns"]) {
            is Map<*, *> -> deepCopy(existing) as LinkedHashMap<String, Any?>
            else -> LinkedHashMap()
        }
        dns["enable"] = true
        dns["ipv6"] = false
        if (dns["enhanced-mode"] == null) dns["enhanced-mode"] = "fake-ip"
        if (dns["fake-ip-range"] == null) dns["fake-ip-range"] = "198.18.0.1/16"
        if ((dns["nameserver"] as? List<*>)?.isEmpty() != false) {
            dns["nameserver"] = arrayListOf("223.5.5.5", "119.29.29.29")
        }
        val defaultDns = dns["default-nameserver"]
        if (defaultDns !is List<*> || defaultDns.isEmpty()) dns["default-nameserver"] = arrayListOf("223.5.5.5", "119.29.29.29")
        root["dns"] = dns
        return ClashConfig(root)
    }
}
