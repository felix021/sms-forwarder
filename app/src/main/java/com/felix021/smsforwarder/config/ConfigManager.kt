package com.felix021.smsforwarder.config

import com.felix021.smsforwarder.model.ForwardRule
import org.yaml.snakeyaml.DumperOptions
import org.yaml.snakeyaml.Yaml
import java.io.File

class ConfigManager(private val configFile: File) {

    private val yaml: Yaml = Yaml(DumperOptions().apply {
        defaultFlowStyle = DumperOptions.FlowStyle.BLOCK
        isPrettyFlow = true
    })

    fun load(): AppConfig {
        if (!configFile.exists()) return AppConfig()
        return try {
            parseYaml(configFile.readText())
        } catch (e: Exception) {
            AppConfig()
        }
    }

    fun save(config: AppConfig) {
        val map = mapOf(
            "rules" to config.rules.map { rule ->
                mapOf(
                    "name" to rule.name,
                    "patterns" to rule.patterns,
                    "webhook" to rule.webhook,
                    "enabled" to rule.enabled
                )
            },
            "remote_config_url" to config.remoteConfigUrl,
            "keepalive" to if (config.keepalive != null) {
                mapOf(
                    "aggressive_start" to config.keepalive.aggressiveStart,
                    "aggressive_end" to config.keepalive.aggressiveEnd
                )
            } else null,
            "debug_log" to config.debugLog
        )
        configFile.writeText(yaml.dump(map))
    }

    fun parseYaml(yamlString: String): AppConfig {
        val data = yaml.load<Map<String, Any>>(yamlString) ?: return AppConfig()
        val rulesRaw = (data["rules"] as? List<*>) ?: emptyList<Any>()
        val rules = rulesRaw.mapNotNull { item ->
            val map = item as? Map<*, *> ?: return@mapNotNull null
            ForwardRule(
                name = map["name"] as? String ?: "",
                patterns = (map["patterns"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                webhook = map["webhook"] as? String ?: "",
                enabled = map["enabled"] as? Boolean ?: true
            )
        }
        val keepaliveRaw = data["keepalive"] as? Map<*, *>
        val keepalive = if (keepaliveRaw != null) {
            KeepaliveConfig(
                aggressiveStart = keepaliveRaw["aggressive_start"] as? String ?: "10:00",
                aggressiveEnd = keepaliveRaw["aggressive_end"] as? String ?: "21:00"
            )
        } else null
        return AppConfig(
            rules = rules,
            remoteConfigUrl = data["remote_config_url"] as? String ?: "",
            keepalive = keepalive,
            debugLog = data["debug_log"] as? Boolean ?: false
        )
    }
}
