package com.felix021.smsforwarder.config

import com.felix021.smsforwarder.model.ForwardRule
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File

class ConfigManagerTest {

    private lateinit var configFile: File
    private lateinit var configManager: ConfigManager

    @Before
    fun setup() {
        configFile = File.createTempFile("config", ".yaml")
        configFile.deleteOnExit()
        configManager = ConfigManager(configFile)
    }

    @Test
    fun `save and load config round-trips correctly`() {
        val config = AppConfig(
            rules = listOf(
                ForwardRule(
                    name = "Test Rule",
                    patterns = listOf("\\d{6}", "验证码"),
                    webhook = "https://open.feishu.cn/open-apis/bot/v2/hook/test",
                    enabled = true
                )
            ),
            remoteConfigUrl = "https://example.com/config.yaml"
        )

        configManager.save(config)
        val loaded = configManager.load()

        assertEquals(1, loaded.rules.size)
        assertEquals("Test Rule", loaded.rules[0].name)
        assertEquals(listOf("\\d{6}", "验证码"), loaded.rules[0].patterns)
        assertEquals("https://open.feishu.cn/open-apis/bot/v2/hook/test", loaded.rules[0].webhook)
        assertTrue(loaded.rules[0].enabled)
        assertEquals("https://example.com/config.yaml", loaded.remoteConfigUrl)
    }

    @Test
    fun `load returns empty config when file does not exist`() {
        val missingFile = File("/tmp/nonexistent_config_${System.nanoTime()}.yaml")
        val manager = ConfigManager(missingFile)
        val config = manager.load()

        assertTrue(config.rules.isEmpty())
        assertEquals("", config.remoteConfigUrl)
    }

    @Test
    fun `parseYaml parses valid yaml string`() {
        val yaml = """
            rules:
              - name: "Code"
                patterns:
                  - "\\d{4}"
                webhook: "https://hook.example.com"
                enabled: true
            remote_config_url: "https://remote.example.com"
        """.trimIndent()

        val config = configManager.parseYaml(yaml)
        assertEquals(1, config.rules.size)
        assertEquals("Code", config.rules[0].name)
        assertEquals("https://remote.example.com", config.remoteConfigUrl)
    }
}
