package io.github.moonlitpages.vergepocket.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ConfigRepositoryTest {
    private lateinit var dir: File
    private lateinit var repo: ConfigRepository

    @Before
    fun setUp() {
        dir = Files.createTempDirectory("vergepocket-repo-test").toFile()
        repo = ConfigRepository(dir)
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun firstRunCreatesAValidDefaultProfile() {
        val profiles = repo.ensureInitialized()
        assertEquals(1, profiles.size)
        val meta = profiles.first()
        assertEquals(ProfileSource.TEMPLATE, meta.source)
        val yaml = repo.readYaml(meta.id)
        assertNotNull(yaml)
        assertTrue(ConfigValidator.validateText(yaml!!).report.ok)
        // A second call must not create another default profile.
        assertEquals(1, repo.ensureInitialized().size)
    }

    @Test
    fun createReadWriteRenameAndDeleteRoundTrip() {
        val meta = repo.create("Imported", TestFixtures.SAMPLE_YAML, ProfileSource.IMPORT)
        assertEquals(TestFixtures.SAMPLE_YAML, repo.readYaml(meta.id))
        assertEquals(listOf(meta.id), repo.loadProfiles().map { it.id })

        val updated = repo.writeYaml(meta.id, TestFixtures.SAMPLE_YAML.replace("mixed-port: 7890", "mixed-port: 7891"))
        assertEquals(7891, ClashConfig.parse(repo.readYaml(meta.id)!!).int("mixed-port"))
        assertEquals(ProfileSource.IMPORT, updated.source)

        val guard = File(dir, "profiles/${meta.id}.yaml")
        assertFalse("profile ids must not escape the workspace directory", guard.exists())

        val renamed = repo.rename(meta.id, "Renamed")
        assertEquals("Renamed", renamed.name)
        assertEquals("Renamed", repo.loadProfiles().first().name)

        repo.delete(meta.id)
        assertTrue(repo.loadProfiles().isEmpty())
        assertNull(repo.readYaml(meta.id))
    }

    @Test
    fun historyIsCreatedAndPrunedToTenEntries() {
        val meta = repo.create("History", TestFixtures.SAMPLE_YAML, ProfileSource.MANUAL)
        for (i in 1..14) {
            repo.writeYaml(meta.id, TestFixtures.SAMPLE_YAML.replace("mixed-port: 7890", "mixed-port: ${7890 + i}"))
        }
        val history = File(dir, "profiles/history/${meta.id}").listFiles()?.filter { it.name.endsWith(".yaml") }.orEmpty()
        assertEquals(10, history.size)
        val finalYaml = repo.readYaml(meta.id)!!
        assertEquals(7904, ClashConfig.parse(finalYaml).int("mixed-port"))
    }

    @Test
    fun chatHistoryIsPersistedAndTrimmed() {
        val meta = repo.create("Chat", ClashConfig.TEMPLATE_YAML, ProfileSource.CHAT)
        val messages = (0 until 70).map { i ->
            ChatMessage(
                role = if (i % 2 == 0) "user" else "assistant",
                content = "message-$i",
                at = i.toLong(),
            )
        }
        repo.saveChat(meta.id, messages)
        val loaded = repo.loadChat(meta.id)
        assertEquals(60, loaded.size)
        assertEquals("message-10", loaded.first().content)
        assertEquals("message-69", loaded.last().content)
        repo.clearChat(meta.id)
        assertTrue(repo.loadChat(meta.id).isEmpty())
    }

    @Test
    fun subscriptionMetadataIsKeptLocalAndPreservedAcrossWrites() {
        val url = "https://subscriptions.example.com/path-with-token?token=unit-test-token"
        val meta = repo.create("Sub", TestFixtures.SAMPLE_YAML, ProfileSource.SUBSCRIPTION, url)
        val updated = repo.writeYaml(meta.id, TestFixtures.SAMPLE_YAML, source = ProfileSource.CHAT)
        assertEquals(url, updated.sourceUrl)
        assertEquals(ProfileSource.CHAT, updated.source)
        // Reload from disk to prove the URL was persisted only in private metadata.
        assertEquals(url, repo.loadProfiles().first().sourceUrl)
    }

    @Test
    fun invalidNamesAndOversizedYamlAreRejected() {
        try {
            repo.create(" ", TestFixtures.SAMPLE_YAML, ProfileSource.MANUAL)
            throw AssertionError("expected failure")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("名称"))
        }
        try {
            repo.create("Big", "a".repeat(YamlCodec.MAX_CHARS + 1), ProfileSource.MANUAL)
            throw AssertionError("expected failure")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("过大") || e.message!!.contains("为空"))
        }
    }

    @Test
    fun subscriptionUsageIsPersistedAndKeptOnLaterWrites() {
        val info = SubscriptionInfoFormat.parse("upload=100; download=200; total=1000; expire=1798761600")!!
        val meta = repo.create(
            "Sub Usage",
            TestFixtures.SAMPLE_YAML,
            ProfileSource.SUBSCRIPTION,
            "https://subscriptions.example.com/sub",
            info,
        )
        val loaded = repo.loadProfiles().first { it.id == meta.id }.subscription!!
        assertEquals(100L, loaded.upload)
        assertEquals(200L, loaded.download)
        assertEquals(1000L, loaded.total)
        assertEquals(1_798_761_600L, loaded.expire)

        val updated = repo.writeYaml(meta.id, TestFixtures.SAMPLE_YAML, source = ProfileSource.CHAT)
        assertNotNull(updated.subscription)
        assertEquals(1000L, updated.subscription!!.total)
        val newer = SubscriptionInfoFormat.parse("upload=300; download=400; total=1000; expire=1798761600")!!
        val refreshed = repo.writeYaml(
            meta.id,
            TestFixtures.SAMPLE_YAML + "\n",
            source = ProfileSource.SUBSCRIPTION,
            subscription = newer,
        )
        assertEquals(700L, (refreshed.subscription!!.upload ?: 0L) + (refreshed.subscription!!.download ?: 0L))
    }
}
