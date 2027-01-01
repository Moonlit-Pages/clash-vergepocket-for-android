package io.github.moonlitpages.vergepocket.core

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

/**
 * File-backed profile storage. Everything stays in the app's private data
 * directory; no profile, subscription URL or chat is sent anywhere unless the
 * user explicitly invokes the AI feature or a subscription refresh.
 */
class ConfigRepository(dataDir: File) {
    private val root = File(dataDir, "profiles")
    private val indexFile = File(root, "profiles.json")
    private val configsDir = File(root, "configs")
    private val chatsDir = File(root, "chats")
    private val historyDir = File(root, "history")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    init {
        root.mkdirs()
        configsDir.mkdirs()
        chatsDir.mkdirs()
        historyDir.mkdirs()
    }

    @Synchronized
    fun loadProfiles(): List<ProfileMeta> {
        if (!indexFile.exists()) return emptyList()
        return try {
            json.decodeFromString(ListSerializer(ProfileMeta.serializer()), indexFile.readText(Charsets.UTF_8))
        } catch (e: Exception) {
            // Keep the unreadable index aside instead of silently overwriting it.
            runCatching { indexFile.renameTo(File(root, "profiles.corrupt-${System.currentTimeMillis()}.json")) }
            emptyList()
        }
    }

    @Synchronized
    fun ensureInitialized(): List<ProfileMeta> {
        val existing = loadProfiles()
        if (existing.isNotEmpty()) return existing
        val now = System.currentTimeMillis()
        val meta = ProfileMeta(id = newId(), name = "默认配置", source = ProfileSource.TEMPLATE, createdAt = now, updatedAt = now)
        writeConfig(meta.id, ClashConfig.TEMPLATE_YAML)
        saveProfiles(listOf(meta))
        return listOf(meta)
    }

    @Synchronized
    fun create(
        name: String,
        yaml: String,
        source: ProfileSource,
        sourceUrl: String? = null,
        subscription: SubscriptionUserInfo? = null,
    ): ProfileMeta {
        require(name.isNotBlank()) { "配置名称不能为空" }
        require(name.length <= 60) { "配置名称不能超过 60 个字符" }
        require(yaml.isNotBlank() && yaml.length <= YamlCodec.MAX_CHARS) { "配置文件为空或过大" }
        val existing = loadProfiles().toMutableList()
        val now = System.currentTimeMillis()
        val meta = ProfileMeta(
            id = newId(),
            name = name.trim(),
            source = source,
            sourceUrl = sourceUrl?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = now,
            updatedAt = now,
            subscription = subscription,
        )
        writeConfig(meta.id, yaml)
        existing += meta
        saveProfiles(existing)
        return meta
    }

    @Synchronized
    fun readYaml(id: String): String? {
        val file = configFile(id)
        if (!file.exists()) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    @Synchronized
    fun writeYaml(
        id: String,
        yaml: String,
        source: ProfileSource? = null,
        sourceUrl: String? = null,
        keepHistory: Boolean = true,
        subscription: SubscriptionUserInfo? = null,
    ): ProfileMeta {
        require(yaml.isNotBlank() && yaml.length <= YamlCodec.MAX_CHARS) { "配置文件为空或过大" }
        val all = loadProfiles().toMutableList()
        val index = all.indexOfFirst { it.id == id }
        require(index >= 0) { "配置不存在" }
        val previous = readYaml(id)
        if (keepHistory && previous != null && previous != yaml) backup(id, previous)
        writeConfig(id, yaml)
        val updated = all[index].copy(
            updatedAt = System.currentTimeMillis(),
            source = source ?: all[index].source,
            sourceUrl = sourceUrl?.trim()?.takeIf { it.isNotEmpty() } ?: all[index].sourceUrl,
            subscription = subscription ?: all[index].subscription,
        )
        all[index] = updated
        saveProfiles(all)
        return updated
    }

    @Synchronized
    fun rename(id: String, newName: String): ProfileMeta {
        require(newName.isNotBlank()) { "配置名称不能为空" }
        require(newName.length <= 60) { "配置名称不能超过 60 个字符" }
        val all = loadProfiles().toMutableList()
        val index = all.indexOfFirst { it.id == id }
        require(index >= 0) { "配置不存在" }
        val updated = all[index].copy(name = newName.trim(), updatedAt = System.currentTimeMillis())
        all[index] = updated
        saveProfiles(all)
        return updated
    }

    @Synchronized
    fun delete(id: String): List<ProfileMeta> {
        val all = loadProfiles().filterNot { it.id == id }.toMutableList()
        configFile(id).delete()
        File(chatsDir, "$id.json").delete()
        File(historyDir, id).deleteRecursively()
        saveProfiles(all)
        return all
    }

    @Synchronized
    fun loadChat(id: String): List<ChatMessage> {
        val file = File(chatsDir, "$id.json")
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString(ListSerializer(ChatMessage.serializer()), file.readText(Charsets.UTF_8))
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun saveChat(id: String, messages: List<ChatMessage>) {
        val trimmed = messages.takeLast(60)
        atomicWrite(File(chatsDir, "$id.json"), json.encodeToString(ListSerializer(ChatMessage.serializer()), trimmed))
    }

    @Synchronized
    fun clearChat(id: String) {
        File(chatsDir, "$id.json").delete()
    }

    private fun configFile(id: String) = File(configsDir, "${safeId(id)}.yaml")
    private fun backup(id: String, previous: String) {
        val dir = File(historyDir, id)
        dir.mkdirs()
        val file = File(dir, "${System.currentTimeMillis()}-${System.nanoTime()}.yaml")
        runCatching { atomicWrite(file, previous) }
        dir.listFiles()?.sortedBy { it.name }?.dropLast(10)?.forEach { it.delete() }
    }

    private fun writeConfig(id: String, yaml: String) {
        atomicWrite(configFile(id), yaml)
    }

    private fun atomicWrite(file: File, content: String) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: Exception) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun saveProfiles(profiles: List<ProfileMeta>) {
        atomicWrite(indexFile, json.encodeToString(ListSerializer(ProfileMeta.serializer()), profiles))
    }

    private fun newId(): String {
        val existing = loadProfiles().map { it.id }.toSet()
        var id: String
        do {
            id = UUID.randomUUID().toString().replace("-", "").take(12)
        } while (id in existing)
        return id
    }

    private fun safeId(id: String): String {
        require(id.matches(Regex("[A-Za-z0-9_-]+"))) { "非法配置标识" }
        return id
    }
}
