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
    private const val IPV6_REJECT_RULE = "IP-CIDR6,::/0,REJECT,no-resolve"

    fun forVpn(
        config: ClashConfig,
        mode: String,
        dnsLeakGuard: Boolean = false,
        rejectTikTokDomains: List<String> = emptyList(),
    ): ClashConfig {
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
        // The core stays IPv4-preferred, but the Android TUN captures IPv6
        // too and rejects it at the top of the rules so dual-stack sockets
        // cannot bypass the tunnel on the underlying network.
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
        val extraRules = mutableListOf<String>()
        if (rejectTikTokDomains.isNotEmpty()) {
            extraRules += rejectTikTokDomains.map { "DOMAIN-SUFFIX,$it,REJECT" }
        }
        extraRules += IPV6_REJECT_RULE
        if (dnsLeakGuard) {
            val group = targetProxyGroup(root)
            if (group != null) {
                val bootstrap = (dns["default-nameserver"] as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.filter { it.isNotBlank() }
                    ?.takeIf { it.isNotEmpty() }
                    ?: listOf("223.5.5.5", "119.29.29.29")
                dns["nameserver"] = arrayListOf("https://1.1.1.1/dns-query", "https://1.0.0.1/dns-query")
                dns["respect-rules"] = true
                dns["proxy-server-nameserver"] = ArrayList(bootstrap)
                // Privacy mode: avoid fallback/policy/direct resolvers that
                // would make some queries bypass the proxy path.
                dns.remove("fallback")
                dns.remove("fallback-filter")
                dns.remove("nameserver-policy")
                dns.remove("direct-nameserver")
                dns.remove("direct-nameserver-follow-policy")
                root["dns"] = dns
                extraRules += listOf(
                    "IP-CIDR,1.1.1.1/32,$group,no-resolve",
                    "IP-CIDR,1.0.0.1/32,$group,no-resolve",
                )
            }
        }
        addRulesAtTop(root, extraRules)
        return ClashConfig(root)
    }

    /** Same preference as the TikTok target group: PROXY, then first select, then first group. */
    private fun targetProxyGroup(root: Map<String, Any?>): String? {
        val groups = (root["proxy-groups"] as? List<*>)?.filterIsInstance<Map<*, *>>() ?: return null
        val group = groups.firstOrNull { it["name"] == "PROXY" }
            ?: groups.firstOrNull { it["type"] == "select" }
            ?: groups.firstOrNull()
        return group?.get("name") as? String
    }

    @Suppress("UNCHECKED_CAST")
    private fun addRulesAtTop(root: MutableMap<String, Any?>, rulesToAdd: List<String>) {
        val current = when (val raw = root["rules"]) {
            null -> ArrayList<Any?>().also { root["rules"] = it }
            is MutableList<*> -> raw as MutableList<Any?>
            is List<*> -> ArrayList<Any?>(raw).also { root["rules"] = it }
            else -> return
        }
        val missing = rulesToAdd.filterNot { rule ->
            current.any { it is String && it.trim().equals(rule, ignoreCase = true) }
        }
        if (missing.isNotEmpty()) current.addAll(0, missing)
    }
}
