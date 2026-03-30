# SMS Forwarder Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build an Android app that monitors incoming SMS, matches against regex rules, and forwards to Feishu bot webhooks.

**Architecture:** Foreground service keeps the app alive. Manifest-registered BroadcastReceiver catches SMS. Rule engine evaluates regex patterns. OkHttp pushes to Feishu, WorkManager handles retries. Room stores logs. YAML config with remote sync.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, Room, OkHttp, WorkManager, SnakeYAML, Navigation Compose

---

## File Structure

```
app/
├── build.gradle.kts
├── src/main/
│   ├── AndroidManifest.xml
│   ├── java/com/felix021/smsforwarder/
│   │   ├── SmsForwarderApp.kt              — Application class, DI init
│   │   ├── MainActivity.kt                 — Single activity, Compose host
│   │   ├── model/
│   │   │   ├── ForwardRule.kt              — Rule data class
│   │   │   └── SmsLogEntry.kt             — Log entry data class + Room entity
│   │   ├── config/
│   │   │   ├── AppConfig.kt               — Top-level config data class
│   │   │   └── ConfigManager.kt           — YAML read/write/remote sync
│   │   ├── engine/
│   │   │   └── RuleEngine.kt              — Regex matching logic
│   │   ├── push/
│   │   │   ├── FeishuPusher.kt            — Build card JSON, POST via OkHttp
│   │   │   └── PushRetryWorker.kt         — WorkManager retry worker
│   │   ├── db/
│   │   │   ├── AppDatabase.kt             — Room database
│   │   │   └── SmsLogDao.kt              — DAO for log entries
│   │   ├── receiver/
│   │   │   ├── SmsReceiver.kt             — BroadcastReceiver for SMS_RECEIVED
│   │   │   └── BootReceiver.kt            — BroadcastReceiver for BOOT_COMPLETED
│   │   ├── service/
│   │   │   └── SmsForwarderService.kt     — Foreground service
│   │   └── ui/
│   │       ├── navigation/
│   │       │   └── AppNavigation.kt       — NavHost + routes
│   │       ├── log/
│   │       │   ├── LogScreen.kt           — Main log list screen
│   │       │   └── LogViewModel.kt        — ViewModel for logs
│   │       ├── rules/
│   │       │   ├── RulesScreen.kt         — Rule list + add/edit/delete
│   │       │   └── RulesViewModel.kt      — ViewModel for rules
│   │       └── settings/
│   │           ├── SettingsScreen.kt      — Remote URL, battery guide, service toggle
│   │           └── SettingsViewModel.kt   — ViewModel for settings
│   └── res/
│       ├── values/strings.xml
│       └── drawable/ic_notification.xml    — Notification icon
├── src/test/java/com/felix021/smsforwarder/
│   ├── engine/RuleEngineTest.kt
│   ├── config/ConfigManagerTest.kt
│   └── push/FeishuPusherTest.kt
build.gradle.kts                            — Project-level
settings.gradle.kts
gradle.properties
```

---

### Task 1: Project Scaffolding

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts` (project-level)
- Create: `gradle.properties`
- Create: `app/build.gradle.kts`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/res/values/strings.xml`
- Create: `app/src/main/res/drawable/ic_notification.xml`

- [ ] **Step 1: Create project-level `settings.gradle.kts`**

```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
}
rootProject.name = "SmsForwarder"
include(":app")
```

Note: If builds are slow due to network, configure a proxy in `gradle.properties`.

- [ ] **Step 2: Create project-level `build.gradle.kts`**

```kotlin
plugins {
    id("com.android.application") version "8.7.0" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    id("com.google.devtools.ksp") version "2.0.21-1.0.27" apply false
}
```

- [ ] **Step 3: Create `gradle.properties`**

```properties
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
android.useAndroidX=true
kotlin.code.style=official
android.nonTransitiveRClass=true
```

- [ ] **Step 4: Create `app/build.gradle.kts`**

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.felix021.smsforwarder"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.felix021.smsforwarder"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    // Compose
    val composeBom = platform("androidx.compose:compose-bom:2024.10.00")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Room
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // WorkManager
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    // OkHttp
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // SnakeYAML
    implementation("org.yaml:snakeyaml:2.2")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
}
```

- [ ] **Step 5: Create `app/src/main/AndroidManifest.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.RECEIVE_SMS" />
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />

    <application
        android:name=".SmsForwarderApp"
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.Material3.DayNight.NoActionBar">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:theme="@style/Theme.Material3.DayNight.NoActionBar">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <service
            android:name=".service.SmsForwarderService"
            android:foregroundServiceType="specialUse"
            android:exported="false" />

        <receiver
            android:name=".receiver.SmsReceiver"
            android:exported="true"
            android:permission="android.permission.BROADCAST_SMS">
            <intent-filter android:priority="999">
                <action android:name="android.provider.Telephony.SMS_RECEIVED" />
            </intent-filter>
        </receiver>

        <receiver
            android:name=".receiver.BootReceiver"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
            </intent-filter>
        </receiver>
    </application>
</manifest>
```

- [ ] **Step 6: Create `app/src/main/res/values/strings.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="app_name">SMS Forwarder</string>
    <string name="notification_channel_name">SMS Forwarder Service</string>
    <string name="notification_channel_description">Keeps SMS forwarding active</string>
    <string name="service_notification_title">SMS Forwarder</string>
    <string name="service_notification_text">Monitoring incoming SMS</string>
</resources>
```

- [ ] **Step 7: Create `app/src/main/res/drawable/ic_notification.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24"
    android:tint="?attr/colorControlNormal">
    <path
        android:fillColor="@android:color/white"
        android:pathData="M20,2H4C2.9,2 2,2.9 2,4v18l4,-4h14c1.1,0 2,-0.9 2,-2V4C22,2.9 21.1,2 20,2zM20,16H5.17L4,17.17V4h16V16z" />
    <path
        android:fillColor="@android:color/white"
        android:pathData="M12,15l1.57,-3.43L17,10l-3.43,-1.57L12,5l-1.57,3.43L7,10l3.43,1.57z" />
</vector>
```

- [ ] **Step 8: Set up Gradle wrapper**

Run:
```bash
cd /home/felix021/code/sms-forwarder
gradle wrapper --gradle-version 8.9
```

If `gradle` is not installed, download the wrapper manually:
```bash
mkdir -p gradle/wrapper
cat > gradle/wrapper/gradle-wrapper.properties << 'EOF'
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.9-bin.zip
networkTimeout=10000
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
EOF
```

- [ ] **Step 9: Create `.gitignore` and initialize git**

```
*.iml
.gradle/
/local.properties
/.idea/
/build/
/app/build/
/captures
.externalNativeBuild/
.cxx/
```

Run:
```bash
cd /home/felix021/code/sms-forwarder
git init
git add .
git commit -m "chore: scaffold Android project with dependencies"
```

---

### Task 2: Data Models

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/model/ForwardRule.kt`
- Create: `app/src/main/java/com/felix021/smsforwarder/model/SmsLogEntry.kt`

- [ ] **Step 1: Create `ForwardRule.kt`**

```kotlin
package com.felix021.smsforwarder.model

data class ForwardRule(
    val name: String = "",
    val patterns: List<String> = emptyList(),
    val webhook: String = "",
    val enabled: Boolean = true
)
```

- [ ] **Step 2: Create `SmsLogEntry.kt`**

```kotlin
package com.felix021.smsforwarder.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PushStatus {
    PENDING, SUCCESS, FAILED
}

@Entity(tableName = "sms_log")
data class SmsLogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val body: String,
    val matchedRule: String,
    val webhookUrl: String,
    val status: PushStatus = PushStatus.PENDING,
    val timestamp: Long = System.currentTimeMillis(),
    val errorMessage: String? = null
)
```

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/model/
git commit -m "feat: add ForwardRule and SmsLogEntry data models"
```

---

### Task 3: Room Database & DAO

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/db/SmsLogDao.kt`
- Create: `app/src/main/java/com/felix021/smsforwarder/db/AppDatabase.kt`

- [ ] **Step 1: Create `SmsLogDao.kt`**

```kotlin
package com.felix021.smsforwarder.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.felix021.smsforwarder.model.PushStatus
import com.felix021.smsforwarder.model.SmsLogEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface SmsLogDao {
    @Insert
    suspend fun insert(entry: SmsLogEntry): Long

    @Update
    suspend fun update(entry: SmsLogEntry)

    @Query("SELECT * FROM sms_log ORDER BY timestamp DESC LIMIT 500")
    fun getRecentLogs(): Flow<List<SmsLogEntry>>

    @Query("UPDATE sms_log SET status = :status, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(id: Long, status: PushStatus, errorMessage: String? = null)

    @Query("DELETE FROM sms_log WHERE id NOT IN (SELECT id FROM sms_log ORDER BY timestamp DESC LIMIT 500)")
    suspend fun pruneOldEntries()

    @Query("SELECT * FROM sms_log WHERE id = :id")
    suspend fun getById(id: Long): SmsLogEntry?
}
```

- [ ] **Step 2: Create `AppDatabase.kt`**

```kotlin
package com.felix021.smsforwarder.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.felix021.smsforwarder.model.SmsLogEntry

@Database(entities = [SmsLogEntry::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun smsLogDao(): SmsLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "sms_forwarder.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
```

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/db/
git commit -m "feat: add Room database and SmsLogDao"
```

---

### Task 4: Config Manager (YAML)

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/config/AppConfig.kt`
- Create: `app/src/main/java/com/felix021/smsforwarder/config/ConfigManager.kt`
- Create: `app/src/test/java/com/felix021/smsforwarder/config/ConfigManagerTest.kt`

- [ ] **Step 1: Write test for ConfigManager**

```kotlin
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
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd /home/felix021/code/sms-forwarder && ./gradlew test`
Expected: compilation errors — `AppConfig`, `ConfigManager` not yet defined.

- [ ] **Step 3: Create `AppConfig.kt`**

```kotlin
package com.felix021.smsforwarder.config

import com.felix021.smsforwarder.model.ForwardRule

data class AppConfig(
    val rules: List<ForwardRule> = emptyList(),
    val remoteConfigUrl: String = ""
)
```

- [ ] **Step 4: Create `ConfigManager.kt`**

```kotlin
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
            "remote_config_url" to config.remoteConfigUrl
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
        return AppConfig(
            rules = rules,
            remoteConfigUrl = data["remote_config_url"] as? String ?: ""
        )
    }
}
```

- [ ] **Step 5: Run tests to verify they pass**

Run: `cd /home/felix021/code/sms-forwarder && ./gradlew test`
Expected: All 3 tests PASS.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/config/ app/src/test/
git commit -m "feat: add YAML config manager with load/save/parse"
```

---

### Task 5: Rule Engine

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/engine/RuleEngine.kt`
- Create: `app/src/test/java/com/felix021/smsforwarder/engine/RuleEngineTest.kt`

- [ ] **Step 1: Write tests for RuleEngine**

```kotlin
package com.felix021.smsforwarder.engine

import com.felix021.smsforwarder.model.ForwardRule
import org.junit.Assert.*
import org.junit.Test

class RuleEngineTest {

    private val engine = RuleEngine()

    @Test
    fun `matches rule when any pattern matches`() {
        val rule = ForwardRule(
            name = "OTP",
            patterns = listOf("\\d{6}", "验证码"),
            webhook = "https://hook.example.com",
            enabled = true
        )
        val results = engine.evaluate(listOf(rule), "Your code is 123456")
        assertEquals(1, results.size)
        assertEquals("OTP", results[0].name)
    }

    @Test
    fun `does not match disabled rule`() {
        val rule = ForwardRule(
            name = "Disabled",
            patterns = listOf(".*"),
            webhook = "https://hook.example.com",
            enabled = false
        )
        val results = engine.evaluate(listOf(rule), "anything")
        assertTrue(results.isEmpty())
    }

    @Test
    fun `returns empty when no patterns match`() {
        val rule = ForwardRule(
            name = "Bank",
            patterns = listOf("余额", "转账"),
            webhook = "https://hook.example.com",
            enabled = true
        )
        val results = engine.evaluate(listOf(rule), "Hello world")
        assertTrue(results.isEmpty())
    }

    @Test
    fun `matches multiple rules independently`() {
        val rules = listOf(
            ForwardRule("A", listOf("hello"), "https://a.com", true),
            ForwardRule("B", listOf("world"), "https://b.com", true),
            ForwardRule("C", listOf("xyz"), "https://c.com", true)
        )
        val results = engine.evaluate(rules, "hello world")
        assertEquals(2, results.size)
        assertEquals(listOf("A", "B"), results.map { it.name })
    }

    @Test
    fun `handles invalid regex gracefully`() {
        val rule = ForwardRule(
            name = "BadRegex",
            patterns = listOf("[invalid"),
            webhook = "https://hook.example.com",
            enabled = true
        )
        val results = engine.evaluate(listOf(rule), "test")
        assertTrue(results.isEmpty())
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `cd /home/felix021/code/sms-forwarder && ./gradlew test`
Expected: FAIL — `RuleEngine` not defined.

- [ ] **Step 3: Implement `RuleEngine.kt`**

```kotlin
package com.felix021.smsforwarder.engine

import com.felix021.smsforwarder.model.ForwardRule

class RuleEngine {

    fun evaluate(rules: List<ForwardRule>, messageBody: String): List<ForwardRule> {
        return rules.filter { rule ->
            rule.enabled && rule.patterns.any { pattern ->
                try {
                    Regex(pattern).containsMatchIn(messageBody)
                } catch (e: Exception) {
                    false
                }
            }
        }
    }
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `cd /home/felix021/code/sms-forwarder && ./gradlew test`
Expected: All 5 tests PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/engine/ app/src/test/java/com/felix021/smsforwarder/engine/
git commit -m "feat: add rule engine with regex matching"
```

---

### Task 6: Feishu Pusher

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/push/FeishuPusher.kt`
- Create: `app/src/test/java/com/felix021/smsforwarder/push/FeishuPusherTest.kt`

- [ ] **Step 1: Write test for card JSON building**

```kotlin
package com.felix021.smsforwarder.push

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class FeishuPusherTest {

    @Test
    fun `buildCardJson produces valid feishu card`() {
        val json = FeishuPusher.buildCardJson(
            sender = "10086",
            body = "Your code is 123456",
            ruleName = "OTP",
            timestamp = 1711785600000L // 2024-03-30 12:00:00 UTC+8
        )

        val obj = JSONObject(json)
        assertEquals("interactive", obj.getString("msg_type"))

        val card = obj.getJSONObject("card")
        val header = card.getJSONObject("header")
        assertEquals("SMS Forward Alert", header.getJSONObject("title").getString("content"))

        val fields = card.getJSONArray("elements")
            .getJSONObject(0)
            .getJSONArray("fields")
        assertEquals(4, fields.length())

        // Check sender field
        val senderField = fields.getJSONObject(0).getJSONObject("text").getString("content")
        assertTrue(senderField.contains("10086"))

        // Check rule field
        val ruleField = fields.getJSONObject(1).getJSONObject("text").getString("content")
        assertTrue(ruleField.contains("OTP"))

        // Check content field
        val contentField = fields.getJSONObject(2).getJSONObject("text").getString("content")
        assertTrue(contentField.contains("Your code is 123456"))
    }
}
```

Note: Add `testImplementation("org.json:json:20231013")` to `app/build.gradle.kts` dependencies for the `org.json` package in unit tests (Android provides it at runtime but not in JVM tests).

- [ ] **Step 2: Run test to verify it fails**

Run: `cd /home/felix021/code/sms-forwarder && ./gradlew test`
Expected: FAIL — `FeishuPusher` not defined.

- [ ] **Step 3: Implement `FeishuPusher.kt`**

```kotlin
package com.felix021.smsforwarder.push

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class FeishuPusher {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    fun push(webhookUrl: String, sender: String, body: String, ruleName: String, timestamp: Long): Result<String> {
        val json = buildCardJson(sender, body, ruleName, timestamp)
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val requestBody = json.toRequestBody(mediaType)

        val request = Request.Builder()
            .url(webhookUrl)
            .post(requestBody)
            .build()

        return try {
            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""
            if (response.isSuccessful) {
                Result.success(responseBody)
            } else {
                Result.failure(Exception("HTTP ${response.code}: $responseBody"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        fun buildCardJson(sender: String, body: String, ruleName: String, timestamp: Long): String {
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

            val fields = JSONArray().apply {
                put(JSONObject().apply {
                    put("is_short", true)
                    put("text", JSONObject().apply {
                        put("tag", "lark_md")
                        put("content", "**Sender**\n$sender")
                    })
                })
                put(JSONObject().apply {
                    put("is_short", true)
                    put("text", JSONObject().apply {
                        put("tag", "lark_md")
                        put("content", "**Rule**\n$ruleName")
                    })
                })
                put(JSONObject().apply {
                    put("is_short", false)
                    put("text", JSONObject().apply {
                        put("tag", "lark_md")
                        put("content", "**Content**\n$body")
                    })
                })
                put(JSONObject().apply {
                    put("is_short", true)
                    put("text", JSONObject().apply {
                        put("tag", "lark_md")
                        put("content", "**Time**\n$dateStr")
                    })
                })
            }

            val card = JSONObject().apply {
                put("msg_type", "interactive")
                put("card", JSONObject().apply {
                    put("header", JSONObject().apply {
                        put("title", JSONObject().apply {
                            put("tag", "plain_text")
                            put("content", "SMS Forward Alert")
                        })
                        put("template", "blue")
                    })
                    put("elements", JSONArray().apply {
                        put(JSONObject().apply {
                            put("tag", "div")
                            put("fields", fields)
                        })
                    })
                })
            }

            return card.toString()
        }
    }
}
```

- [ ] **Step 4: Add test dependency for org.json**

In `app/build.gradle.kts`, add to dependencies:
```kotlin
testImplementation("org.json:json:20231013")
```

- [ ] **Step 5: Run tests to verify they pass**

Run: `cd /home/felix021/code/sms-forwarder && ./gradlew test`
Expected: All tests PASS.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/push/FeishuPusher.kt app/src/test/java/com/felix021/smsforwarder/push/ app/build.gradle.kts
git commit -m "feat: add Feishu rich card pusher with OkHttp"
```

---

### Task 7: Push Retry Worker

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/push/PushRetryWorker.kt`

- [ ] **Step 1: Implement `PushRetryWorker.kt`**

```kotlin
package com.felix021.smsforwarder.push

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.felix021.smsforwarder.db.AppDatabase
import com.felix021.smsforwarder.model.PushStatus
import java.util.concurrent.TimeUnit

class PushRetryWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val logId = inputData.getLong(KEY_LOG_ID, -1)
        val webhookUrl = inputData.getString(KEY_WEBHOOK_URL) ?: return Result.failure()
        val sender = inputData.getString(KEY_SENDER) ?: return Result.failure()
        val body = inputData.getString(KEY_BODY) ?: return Result.failure()
        val ruleName = inputData.getString(KEY_RULE_NAME) ?: return Result.failure()
        val timestamp = inputData.getLong(KEY_TIMESTAMP, System.currentTimeMillis())

        val dao = AppDatabase.getInstance(applicationContext).smsLogDao()
        val pusher = FeishuPusher()

        val result = pusher.push(webhookUrl, sender, body, ruleName, timestamp)

        return if (result.isSuccess) {
            if (logId > 0) dao.updateStatus(logId, PushStatus.SUCCESS)
            Result.success()
        } else {
            if (runAttemptCount >= MAX_RETRIES - 1) {
                if (logId > 0) dao.updateStatus(logId, PushStatus.FAILED, result.exceptionOrNull()?.message)
                Result.failure()
            } else {
                Result.retry()
            }
        }
    }

    companion object {
        const val KEY_LOG_ID = "log_id"
        const val KEY_WEBHOOK_URL = "webhook_url"
        const val KEY_SENDER = "sender"
        const val KEY_BODY = "body"
        const val KEY_RULE_NAME = "rule_name"
        const val KEY_TIMESTAMP = "timestamp"
        const val MAX_RETRIES = 3

        fun enqueue(context: Context, logId: Long, webhookUrl: String, sender: String, body: String, ruleName: String, timestamp: Long) {
            val data = Data.Builder()
                .putLong(KEY_LOG_ID, logId)
                .putString(KEY_WEBHOOK_URL, webhookUrl)
                .putString(KEY_SENDER, sender)
                .putString(KEY_BODY, body)
                .putString(KEY_RULE_NAME, ruleName)
                .putLong(KEY_TIMESTAMP, timestamp)
                .build()

            val request = OneTimeWorkRequestBuilder<PushRetryWorker>()
                .setInputData(data)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context).enqueue(request)
        }
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/push/PushRetryWorker.kt
git commit -m "feat: add WorkManager retry worker for failed pushes"
```

---

### Task 8: Application Class

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/SmsForwarderApp.kt`

- [ ] **Step 1: Implement `SmsForwarderApp.kt`**

```kotlin
package com.felix021.smsforwarder

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.felix021.smsforwarder.config.ConfigManager
import com.felix021.smsforwarder.db.AppDatabase
import com.felix021.smsforwarder.engine.RuleEngine
import java.io.File

class SmsForwarderApp : Application() {

    lateinit var configManager: ConfigManager
        private set
    lateinit var database: AppDatabase
        private set
    val ruleEngine = RuleEngine()

    override fun onCreate() {
        super.onCreate()
        instance = this
        configManager = ConfigManager(File(filesDir, "config.yaml"))
        database = AppDatabase.getInstance(this)
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "sms_forwarder_service"
        lateinit var instance: SmsForwarderApp
            private set
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/SmsForwarderApp.kt
git commit -m "feat: add Application class with config, database, and notification channel"
```

---

### Task 9: Foreground Service

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/service/SmsForwarderService.kt`

- [ ] **Step 1: Implement `SmsForwarderService.kt`**

```kotlin
package com.felix021.smsforwarder.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.felix021.smsforwarder.MainActivity
import com.felix021.smsforwarder.R
import com.felix021.smsforwarder.SmsForwarderApp

class SmsForwarderService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = createNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        return START_STICKY
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, SmsForwarderApp.CHANNEL_ID)
            .setContentTitle(getString(R.string.service_notification_title))
            .setContentText(getString(R.string.service_notification_text))
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val NOTIFICATION_ID = 1

        fun start(context: Context) {
            val intent = Intent(context, SmsForwarderService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SmsForwarderService::class.java))
        }
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/service/
git commit -m "feat: add foreground service with persistent notification"
```

---

### Task 10: SMS Receiver

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/receiver/SmsReceiver.kt`

- [ ] **Step 1: Implement `SmsReceiver.kt`**

```kotlin
package com.felix021.smsforwarder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.model.PushStatus
import com.felix021.smsforwarder.model.SmsLogEntry
import com.felix021.smsforwarder.push.FeishuPusher
import com.felix021.smsforwarder.push.PushRetryWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val sender = messages.firstOrNull()?.displayOriginatingAddress ?: return
        val body = messages.joinToString("") { it.displayMessageBody ?: "" }

        if (body.isBlank()) return

        val app = SmsForwarderApp.instance
        val config = app.configManager.load()
        val matchedRules = app.ruleEngine.evaluate(config.rules, body)

        if (matchedRules.isEmpty()) return

        val dao = app.database.smsLogDao()
        val pusher = FeishuPusher()
        val timestamp = System.currentTimeMillis()

        CoroutineScope(Dispatchers.IO).launch {
            for (rule in matchedRules) {
                val logEntry = SmsLogEntry(
                    sender = sender,
                    body = body,
                    matchedRule = rule.name,
                    webhookUrl = rule.webhook,
                    status = PushStatus.PENDING,
                    timestamp = timestamp
                )
                val logId = dao.insert(logEntry)

                val result = pusher.push(rule.webhook, sender, body, rule.name, timestamp)
                if (result.isSuccess) {
                    dao.updateStatus(logId, PushStatus.SUCCESS)
                } else {
                    PushRetryWorker.enqueue(
                        context = context,
                        logId = logId,
                        webhookUrl = rule.webhook,
                        sender = sender,
                        body = body,
                        ruleName = rule.name,
                        timestamp = timestamp
                    )
                }
            }
            dao.pruneOldEntries()
        }
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/receiver/SmsReceiver.kt
git commit -m "feat: add SMS BroadcastReceiver with rule matching and push"
```

---

### Task 11: Boot Receiver

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/receiver/BootReceiver.kt`

- [ ] **Step 1: Implement `BootReceiver.kt`**

```kotlin
package com.felix021.smsforwarder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.felix021.smsforwarder.service.SmsForwarderService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            SmsForwarderService.start(context)
        }
    }
}
```

- [ ] **Step 2: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/receiver/BootReceiver.kt
git commit -m "feat: add boot receiver for auto-start"
```

---

### Task 12: UI — Navigation & Log Screen

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/ui/navigation/AppNavigation.kt`
- Create: `app/src/main/java/com/felix021/smsforwarder/ui/log/LogViewModel.kt`
- Create: `app/src/main/java/com/felix021/smsforwarder/ui/log/LogScreen.kt`
- Create: `app/src/main/java/com/felix021/smsforwarder/MainActivity.kt`

- [ ] **Step 1: Create `AppNavigation.kt`**

```kotlin
package com.felix021.smsforwarder.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.compose.ui.Modifier
import com.felix021.smsforwarder.ui.log.LogScreen
import com.felix021.smsforwarder.ui.rules.RulesScreen
import com.felix021.smsforwarder.ui.settings.SettingsScreen

object Routes {
    const val LOG = "log"
    const val RULES = "rules"
    const val SETTINGS = "settings"
}

@Composable
fun AppNavigation(navController: NavHostController, modifier: Modifier = Modifier) {
    NavHost(navController = navController, startDestination = Routes.LOG, modifier = modifier) {
        composable(Routes.LOG) { LogScreen() }
        composable(Routes.RULES) { RulesScreen() }
        composable(Routes.SETTINGS) { SettingsScreen() }
    }
}
```

- [ ] **Step 2: Create `LogViewModel.kt`**

```kotlin
package com.felix021.smsforwarder.ui.log

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.model.SmsLogEntry
import kotlinx.coroutines.flow.Flow

class LogViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = SmsForwarderApp.instance.database.smsLogDao()
    val logs: Flow<List<SmsLogEntry>> = dao.getRecentLogs()
}
```

- [ ] **Step 3: Create `LogScreen.kt`**

```kotlin
package com.felix021.smsforwarder.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.felix021.smsforwarder.model.PushStatus
import com.felix021.smsforwarder.model.SmsLogEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogScreen(viewModel: LogViewModel = viewModel()) {
    val logs by viewModel.logs.collectAsState(initial = emptyList())

    if (logs.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("No forwarded messages yet", style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(logs, key = { it.id }) { entry ->
                LogItem(entry)
            }
        }
    }
}

@Composable
private fun LogItem(entry: SmsLogEntry) {
    val statusColor = when (entry.status) {
        PushStatus.SUCCESS -> Color(0xFF4CAF50)
        PushStatus.FAILED -> Color(0xFFF44336)
        PushStatus.PENDING -> Color(0xFFFF9800)
    }
    val dateStr = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(entry.timestamp))

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.sender,
                    style = MaterialTheme.typography.titleSmall
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.status.name,
                        color = statusColor,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Text(
                text = entry.body,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Rule: ${entry.matchedRule}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (entry.errorMessage != null) {
                Text(
                    text = entry.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFF44336),
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}
```

- [ ] **Step 4: Create `MainActivity.kt`**

```kotlin
package com.felix021.smsforwarder

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.felix021.smsforwarder.service.SmsForwarderService
import com.felix021.smsforwarder.ui.navigation.AppNavigation
import com.felix021.smsforwarder.ui.navigation.Routes

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.all { it.value }) {
            startForwarderService()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestPermissions()

        setContent {
            MaterialTheme {
                val navController = rememberNavController()
                val currentBackStack by navController.currentBackStackEntryAsState()
                val currentRoute = currentBackStack?.destination?.route ?: Routes.LOG

                Scaffold(
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = currentRoute == Routes.LOG,
                                onClick = {
                                    navController.navigate(Routes.LOG) {
                                        popUpTo(Routes.LOG) { inclusive = true }
                                    }
                                },
                                icon = { Icon(Icons.Default.Email, contentDescription = "Log") },
                                label = { Text("Log") }
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.RULES,
                                onClick = {
                                    navController.navigate(Routes.RULES) {
                                        popUpTo(Routes.LOG)
                                    }
                                },
                                icon = { Icon(Icons.Default.List, contentDescription = "Rules") },
                                label = { Text("Rules") }
                            )
                            NavigationBarItem(
                                selected = currentRoute == Routes.SETTINGS,
                                onClick = {
                                    navController.navigate(Routes.SETTINGS) {
                                        popUpTo(Routes.LOG)
                                    }
                                },
                                icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                                label = { Text("Settings") }
                            )
                        }
                    }
                ) { paddingValues ->
                    AppNavigation(
                        navController = navController,
                        modifier = Modifier.padding(paddingValues)
                    )
                }
            }
        }
    }

    private fun requestPermissions() {
        val permissions = mutableListOf(Manifest.permission.RECEIVE_SMS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val needed = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (needed.isEmpty()) {
            startForwarderService()
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun startForwarderService() {
        SmsForwarderService.start(this)
    }
}
```

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/MainActivity.kt app/src/main/java/com/felix021/smsforwarder/ui/navigation/ app/src/main/java/com/felix021/smsforwarder/ui/log/
git commit -m "feat: add navigation, log screen, and main activity"
```

---

### Task 13: UI — Rules Screen

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/ui/rules/RulesViewModel.kt`
- Create: `app/src/main/java/com/felix021/smsforwarder/ui/rules/RulesScreen.kt`

- [ ] **Step 1: Create `RulesViewModel.kt`**

```kotlin
package com.felix021.smsforwarder.ui.rules

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.felix021.smsforwarder.SmsForwarderApp
import com.felix021.smsforwarder.model.ForwardRule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RulesViewModel(application: Application) : AndroidViewModel(application) {
    private val configManager = SmsForwarderApp.instance.configManager

    private val _rules = MutableStateFlow<List<ForwardRule>>(emptyList())
    val rules: StateFlow<List<ForwardRule>> = _rules.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        _rules.value = configManager.load().rules
    }

    fun saveRule(index: Int?, rule: ForwardRule) {
        val config = configManager.load()
        val updatedRules = config.rules.toMutableList()
        if (index != null && index in updatedRules.indices) {
            updatedRules[index] = rule
        } else {
            updatedRules.add(rule)
        }
        configManager.save(config.copy(rules = updatedRules))
        _rules.value = updatedRules
    }

    fun deleteRule(index: Int) {
        val config = configManager.load()
        val updatedRules = config.rules.toMutableList()
        if (index in updatedRules.indices) {
            updatedRules.removeAt(index)
            configManager.save(config.copy(rules = updatedRules))
            _rules.value = updatedRules
        }
    }

    fun toggleRule(index: Int) {
        val config = configManager.load()
        val updatedRules = config.rules.toMutableList()
        if (index in updatedRules.indices) {
            updatedRules[index] = updatedRules[index].copy(enabled = !updatedRules[index].enabled)
            configManager.save(config.copy(rules = updatedRules))
            _rules.value = updatedRules
        }
    }
}
```

- [ ] **Step 2: Create `RulesScreen.kt`**

```kotlin
package com.felix021.smsforwarder.ui.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.felix021.smsforwarder.model.ForwardRule

@Composable
fun RulesScreen(viewModel: RulesViewModel = viewModel()) {
    val rules by viewModel.rules.collectAsState()
    var showDialog by remember { mutableStateOf(false) }
    var editIndex by remember { mutableStateOf<Int?>(null) }
    var editRule by remember { mutableStateOf(ForwardRule()) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editIndex = null
                editRule = ForwardRule()
                showDialog = true
            }) {
                Icon(Icons.Default.Add, contentDescription = "Add Rule")
            }
        }
    ) { padding ->
        if (rules.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("No rules configured", style = MaterialTheme.typography.bodyLarge)
                Text("Tap + to add a rule", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(rules) { index, rule ->
                    RuleItem(
                        rule = rule,
                        onToggle = { viewModel.toggleRule(index) },
                        onEdit = {
                            editIndex = index
                            editRule = rule
                            showDialog = true
                        },
                        onDelete = { viewModel.deleteRule(index) }
                    )
                }
            }
        }
    }

    if (showDialog) {
        RuleEditDialog(
            rule = editRule,
            onDismiss = { showDialog = false },
            onSave = { rule ->
                viewModel.saveRule(editIndex, rule)
                showDialog = false
            }
        )
    }
}

@Composable
private fun RuleItem(
    rule: ForwardRule,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = rule.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${rule.patterns.size} pattern(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = rule.enabled, onCheckedChange = { onToggle() })
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
            }
        }
    }
}

@Composable
private fun RuleEditDialog(
    rule: ForwardRule,
    onDismiss: () -> Unit,
    onSave: (ForwardRule) -> Unit
) {
    var name by remember { mutableStateOf(rule.name) }
    var patterns by remember { mutableStateOf(rule.patterns.joinToString("\n")) }
    var webhook by remember { mutableStateOf(rule.webhook) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (rule.name.isEmpty()) "Add Rule" else "Edit Rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Rule Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = patterns,
                    onValueChange = { patterns = it },
                    label = { Text("Patterns (one per line)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = webhook,
                    onValueChange = { webhook = it },
                    label = { Text("Webhook URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        ForwardRule(
                            name = name.trim(),
                            patterns = patterns.lines().map { it.trim() }.filter { it.isNotEmpty() },
                            webhook = webhook.trim(),
                            enabled = rule.enabled
                        )
                    )
                },
                enabled = name.isNotBlank() && patterns.isNotBlank() && webhook.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
```

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/ui/rules/
git commit -m "feat: add rules screen with add/edit/delete UI"
```

---

### Task 14: UI — Settings Screen

**Files:**
- Create: `app/src/main/java/com/felix021/smsforwarder/ui/settings/SettingsViewModel.kt`
- Create: `app/src/main/java/com/felix021/smsforwarder/ui/settings/SettingsScreen.kt`

- [ ] **Step 1: Create `SettingsViewModel.kt`**

```kotlin
package com.felix021.smsforwarder.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.felix021.smsforwarder.SmsForwarderApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val configManager = SmsForwarderApp.instance.configManager

    private val _remoteUrl = MutableStateFlow("")
    val remoteUrl: StateFlow<String> = _remoteUrl.asStateFlow()

    private val _syncStatus = MutableStateFlow("")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    init {
        val config = configManager.load()
        _remoteUrl.value = config.remoteConfigUrl
    }

    fun updateRemoteUrl(url: String) {
        _remoteUrl.value = url
        val config = configManager.load()
        configManager.save(config.copy(remoteConfigUrl = url))
    }

    fun syncRemoteConfig() {
        val url = _remoteUrl.value
        if (url.isBlank()) {
            _syncStatus.value = "No remote URL configured"
            return
        }

        _syncStatus.value = "Syncing..."
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(url).build()
                val response = client.newCall(request).execute()
                val body = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    val remoteConfig = configManager.parseYaml(body)
                    configManager.save(remoteConfig)
                    _syncStatus.value = "Synced: ${remoteConfig.rules.size} rule(s) loaded"
                } else {
                    _syncStatus.value = "Failed: HTTP ${response.code}"
                }
            } catch (e: Exception) {
                _syncStatus.value = "Failed: ${e.message}"
            }
        }
    }
}
```

- [ ] **Step 2: Create `SettingsScreen.kt`**

```kotlin
package com.felix021.smsforwarder.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel()) {
    val remoteUrl by viewModel.remoteUrl.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        // Remote Config
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Remote Config", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = remoteUrl,
                    onValueChange = { viewModel.updateRemoteUrl(it) },
                    label = { Text("Remote Config URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.syncRemoteConfig() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sync Now")
                }
                if (syncStatus.isNotEmpty()) {
                    Text(
                        text = syncStatus,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        // Battery Optimization
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Battery Optimization", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Disable battery optimization to keep the service running reliably.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { openBatteryOptimizationSettings(context) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open Battery Settings")
                }
            }
        }
    }
}

private fun openBatteryOptimizationSettings(context: Context) {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    if (!pm.isIgnoringBatteryOptimizations(context.packageName)) {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        context.startActivity(intent)
    } else {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        context.startActivity(intent)
    }
}
```

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/felix021/smsforwarder/ui/settings/
git commit -m "feat: add settings screen with remote config sync and battery settings"
```

---

### Task 15: Final Integration & Build Verification

- [ ] **Step 1: Run unit tests**

Run: `cd /home/felix021/code/sms-forwarder && ./gradlew test`
Expected: All tests pass.

- [ ] **Step 3: Build debug APK**

Run: `cd /home/felix021/code/sms-forwarder && ./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL. APK at `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 4: Commit**

```bash
git add -A
git commit -m "feat: final integration and build verification"
```
