package io.github.moonlitpages.vergepocket.core

/** Field-level validation that complements the YAML syntax check. */
object ConfigValidator {
    data class ParseOutcome(val config: ClashConfig?, val report: ValidationReport)

    private val portKeys = setOf("port", "socks-port", "mixed-port", "redir-port", "tproxy-port")
    private val boolKeys = setOf("allow-lan", "ipv6", "tcp-concurrent", "unified-delay", "geodata-mode")
    private val builtInTargets = setOf("DIRECT", "REJECT", "REJECT-DROP", "PASS", "COMPATIBLE", "GLOBAL")
    private val groupTypes = setOf("select", "url-test", "fallback", "load-balance", "relay")
    private val proxyTypes = setOf(
        "ss", "ssr", "vmess", "vless", "trojan", "hysteria", "hysteria2", "tuic", "wireguard",
        "http", "socks5", "snell", "ssh", "mieru", "anytls", "trust",
    )
    private val credentialRequirements = mapOf(
        "ss" to listOf("cipher", "password"),
        "ssr" to listOf("cipher", "password", "protocol", "obfs"),
        "vmess" to listOf("uuid"),
        "vless" to listOf("uuid"),
        "trojan" to listOf("password"),
        "hysteria" to listOf("auth-str"),
        "hysteria2" to listOf("password"),
        "wireguard" to listOf("private-key"),
        "snell" to listOf("psk"),
    )
    private val logicalRuleTypes = setOf("AND", "OR", "NOT", "SUB-RULE")
    private val knownRuleTypes = setOf(
        "DOMAIN", "DOMAIN-SUFFIX", "DOMAIN-KEYWORD", "DOMAIN-REGEX", "DOMAIN-WILDCARD", "GEOSITE",
        "GEOIP", "SRC-GEOIP", "IP-ASN", "SRC-IP-ASN", "IP-CIDR", "IP-CIDR6", "SRC-IP-CIDR",
        "IP-SUFFIX", "SRC-IP-SUFFIX", "SRC-PORT", "DST-PORT", "IN-PORT", "DSCP", "PROCESS-NAME",
        "PROCESS-PATH", "PROCESS-NAME-REGEX", "PROCESS-PATH-REGEX", "PROCESS-NAME-WILDCARD",
        "PROCESS-PATH-WILDCARD", "NETWORK", "UID", "IN-TYPE", "IN-USER", "IN-NAME", "REMATCH-NAME",
        "AND", "OR", "NOT", "RULE-SET", "MATCH", "SUB-RULE",
    )

    fun validateText(text: String): ParseOutcome {
        return try {
            val config = ClashConfig.parse(text)
            ParseOutcome(config, validate(config))
        } catch (e: ConfigParseException) {
            ParseOutcome(null, ValidationReport(listOf(Issue(Severity.ERROR, "", e.message ?: "YAML 解析失败"))))
        } catch (e: Exception) {
            ParseOutcome(null, ValidationReport(listOf(Issue(Severity.ERROR, "", "YAML 解析失败：${(e.message ?: "未知错误").take(200)}"))))
        }
    }

    fun validate(config: ClashConfig): ValidationReport {
        val issues = ArrayList<Issue>()
        fun err(path: String, message: String) {
            issues += Issue(Severity.ERROR, path, message)
        }
        fun warn(path: String, message: String) {
            issues += Issue(Severity.WARNING, path, message)
        }

        val root = config.root
        for (key in portKeys) {
            if (!root.containsKey(key)) continue
            val value = root[key]
            val number = value as? Number
            if (number == null || number.toDouble() != number.toLong().toDouble() || number.toLong() !in 0..65535) {
                err(key, "必须是 0 到 65535 的整数")
            }
        }
        for (key in boolKeys) {
            if (root.containsKey(key) && root[key] !is Boolean) err(key, "必须是布尔值 true/false")
        }
        root["mode"]?.let { if (it !is String || it !in setOf("rule", "global", "direct")) err("mode", "只能是 rule、global 或 direct") }
        root["log-level"]?.let {
            if (it !is String || it !in setOf("debug", "info", "warning", "error", "silent")) {
                err("log-level", "只能是 debug、info、warning、error 或 silent")
            }
        }

        val dns = root["dns"]
        if (dns != null) {
            if (dns !is Map<*, *>) err("dns", "必须是对象")
            else {
                for (key in listOf("nameserver", "fallback", "default-nameserver", "fake-ip-filter")) {
                    if (!dns.containsKey(key)) continue
                    val list = dns[key]
                    if (list !is List<*> || list.any { it !is String || it.isBlank() }) err("dns.$key", "必须是字符串列表")
                }
                if (dns["enable"] != null && dns["enable"] !is Boolean) err("dns.enable", "必须是布尔值")
            }
        }

        val proxyProviders = root["proxy-providers"]
        val hasProviders = proxyProviders is Map<*, *> && proxyProviders.isNotEmpty()
        val rawProxies = root["proxies"]
        val proxyNames = LinkedHashSet<String>()
        val parsedProxies = ArrayList<Map<*, *>>()
        if (rawProxies == null) {
            if (!hasProviders) warn("proxies", "缺少 proxies 段，配置只能使用直连或内置策略")
        } else if (rawProxies !is List<*>) {
            err("proxies", "必须是列表")
        } else {
            if (rawProxies.isEmpty() && !hasProviders) warn("proxies", "没有任何代理节点，仅能使用 DIRECT/REJECT")
            rawProxies.forEachIndexed { index, item ->
                val path = "proxies[$index]"
                if (item !is Map<*, *>) {
                    err(path, "每个代理节点必须是对象")
                    return@forEachIndexed
                }
                parsedProxies += item
                val name = item["name"] as? String
                if (name.isNullOrBlank()) err("$path.name", "必填，且必须是非空字符串")
                else if (!proxyNames.add(name)) err("$path.name", "代理节点名称重复：$name")
                val type = item["type"] as? String
                if (type.isNullOrBlank()) {
                    err("$path.type", "必填，例如 ss、vmess、vless、trojan 或 hysteria2")
                } else if (type !in proxyTypes) {
                    warn("$path.type", "不是本应用内置校验覆盖的类型：$type；仍会交给内核校验")
                }
                if ((item["server"] as? String).isNullOrBlank()) err("$path.server", "必填，服务器地址")
                val port = item["port"] as? Number
                if (port == null || port.toDouble() != port.toLong().toDouble() || port.toLong() !in 1..65535) {
                    err("$path.port", "必填，必须是 1 到 65535 的整数")
                }
                credentialRequirements[type]?.forEach { required ->
                    val value = item[required]
                    if (value == null || (value is String && value.isBlank())) {
                        err("$path.$required", "类型 $type 缺少必填字段 $required")
                    }
                }
            }
        }

        val rawGroups = root["proxy-groups"]
        val groupNames = LinkedHashSet<String>()
        val groupMaps = ArrayList<Map<*, *>>()
        if (rawGroups == null) {
            warn("proxy-groups", "缺少 proxy-groups 段")
        } else if (rawGroups !is List<*>) {
            err("proxy-groups", "必须是列表")
        } else {
            if (rawGroups.isEmpty()) warn("proxy-groups", "没有任何策略组")
            rawGroups.forEachIndexed { index, item ->
                val path = "proxy-groups[$index]"
                if (item !is Map<*, *>) {
                    err(path, "每个策略组必须是对象")
                    return@forEachIndexed
                }
                groupMaps += item
                val name = item["name"] as? String
                if (name.isNullOrBlank()) err("$path.name", "必填，且必须是非空字符串")
                else {
                    if (!groupNames.add(name)) err("$path.name", "策略组名称重复：$name")
                    if (proxyNames.contains(name)) err("$path.name", "名称与代理节点重复：$name")
                }
                val type = item["type"] as? String
                if (type.isNullOrBlank()) err("$path.type", "必填")
                else if (type !in groupTypes) err("$path.type", "不支持的类型：$type（支持 select、url-test、fallback、load-balance、relay）")
                if (type in setOf("url-test", "fallback", "load-balance") && (item["url"] as? String).isNullOrBlank()) {
                    warn("$path.url", "建议填写健康检查 URL，例如 https://www.gstatic.com/generate_204")
                }
            }
        }

        val hasDynamicMembers = groupMaps.any {
            it["use"] != null || it["include-all"] == true || it["include-all-proxies"] == true || it["include-all-providers"] == true
        }
        val looseTargets = hasProviders || hasDynamicMembers || root.containsKey("rule-providers")
        val knownTargets = proxyNames + groupNames + builtInTargets

        groupMaps.forEachIndexed { index, group ->
            val path = "proxy-groups[$index]"
            if (group["include-all"] != null && group["include-all"] !is Boolean) err("$path.include-all", "必须是布尔值")
            val name = group["name"] as? String
            val rawMembers = group["proxies"]
            val hasUse = group["use"] is List<*> && (group["use"] as List<*>).isNotEmpty()
            val dynamic = hasUse || group["include-all"] == true || group["include-all-proxies"] == true ||
                group["include-all-providers"] == true
            val members = ArrayList<String>()
            if (rawMembers != null && rawMembers !is List<*>) {
                err("$path.proxies", "必须是成员名称的列表")
            } else if (rawMembers is List<*>) {
                rawMembers.forEachIndexed { memberIndex, member ->
                    if (member !is String || member.isBlank()) {
                        err("$path.proxies[$memberIndex]", "成员必须是非空字符串")
                    } else {
                        members += member
                        if (member == name) err("$path.proxies[$memberIndex]", "策略组不能引用自身：$member")
                        else if (member !in knownTargets) {
                            if (looseTargets) warn("$path.proxies[$memberIndex]", "成员 $member 未在 proxies/proxy-groups 中声明（可能来自 provider）")
                            else err("$path.proxies[$memberIndex]", "成员不存在：$member")
                        }
                    }
                }
            }
            if (members.isEmpty() && !dynamic) {
                err("$path.proxies", "策略组至少需要一个成员（或使用 use / include-all）")
            }
        }

        detectGroupCycles(groupMaps, issues)

        val rawRules = root["rules"]
        if (rawRules == null) {
            warn("rules", "缺少 rules 段，可能没有分流规则")
        } else if (rawRules !is List<*>) {
            err("rules", "必须是字符串列表")
        } else {
            if (rawRules.isEmpty()) warn("rules", "没有任何规则")
            var hasMatch = false
            rawRules.forEachIndexed { index, item ->
                val path = "rules[$index]"
                if (item !is String || item.isBlank()) {
                    err(path, "规则必须是非空字符串，例如 DOMAIN-SUFFIX,example.com,PROXY")
                    return@forEachIndexed
                }
                val parts = item.split(',').map { it.trim() }
                val type = parts[0].uppercase()
                if (type !in knownRuleTypes) {
                    warn(path, "未识别的规则类型 $type，将交给内核判断")
                    return@forEachIndexed
                }
                if (type == "MATCH") {
                    hasMatch = true
                    if (parts.size < 2 || parts[1].isEmpty()) {
                        err(path, "MATCH 格式应为 MATCH,策略")
                    } else {
                        val target = parts[1]
                        if (target !in knownTargets && !looseTargets) err(path, "规则目标不存在：$target")
                    }
                } else if (type in logicalRuleTypes) {
                    // Nested logical rules are parsed by the core; only require a basic shape.
                    if (parts.size < 2) err(path, "$type 规则格式不完整")
                    if (type == "SUB-RULE" && parts.size < 3) err(path, "SUB-RULE 规则格式应为 SUB-RULE,子规则名,策略")
                } else if (type == "RULE-SET") {
                    if (parts.size < 3 || parts[1].isEmpty()) err(path, "RULE-SET 格式应为 RULE-SET,规则集名称,策略")
                    else if (parts[2] !in knownTargets && !looseTargets) err(path, "规则目标不存在：${parts[2]}")
                } else {
                    if (parts.size < 3 || parts[1].isEmpty()) {
                        err(path, "$type 规则格式应为 类型,内容,策略[,选项]")
                    } else {
                        val target = parts[2]
                        if (target !in knownTargets && !looseTargets) err(path, "规则目标不存在：$target")
                        validatePayload(type, parts[1], path, ::err)
                    }
                }
            }
            if (rawRules.isNotEmpty() && !hasMatch) warn("rules", "规则末尾没有 MATCH 兜底规则，未匹配流量将使用内核默认行为")
        }

        return ValidationReport(issues)
    }

    private fun validatePayload(type: String, payload: String, path: String, err: (String, String) -> Unit) {
        if (type in setOf("DST-PORT", "SRC-PORT", "IN-PORT")) {
            val range = payload.split('-', '/')
            if (range.any { it.toIntOrNull()?.let { n -> n !in 0..65535 } != false }) {
                err(path, "$type 的端口必须是 0 到 65535 的整数")
            }
        }
        if (type == "NETWORK" && payload.lowercase() !in setOf("tcp", "udp")) {
            err(path, "NETWORK 的内容只能是 tcp 或 udp")
        }
        if (type in setOf("IP-CIDR", "IP-CIDR6", "SRC-IP-CIDR") && !payload.contains("/")) {
            err(path, "$type 的 CIDR 必须包含 / 前缀长度，例如 1.1.1.1/32")
        }
    }

    private fun detectGroupCycles(groups: List<Map<*, *>>, issues: MutableList<Issue>) {
        val edges = HashMap<String, List<String>>()
        for (group in groups) {
            val name = group["name"] as? String ?: continue
            val members = (group["proxies"] as? List<*>)?.filterIsInstance<String>().orEmpty()
            edges[name] = members
        }
        val state = HashMap<String, Int>()
        var reported = false
        fun visit(node: String): Boolean {
            when (state[node]) {
                1 -> {
                    if (!reported) {
                        issues += Issue(Severity.ERROR, "proxy-groups", "策略组之间存在循环引用：$node")
                        reported = true
                    }
                    return true
                }
                2 -> return false
            }
            state[node] = 1
            for (next in edges[node].orEmpty()) {
                if (edges.containsKey(next) && visit(next)) return true
            }
            state[node] = 2
            return false
        }
        for (name in edges.keys) if (visit(name)) break
    }
}
