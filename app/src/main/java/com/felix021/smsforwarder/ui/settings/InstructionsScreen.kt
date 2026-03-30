package com.felix021.smsforwarder.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstructionsScreen(onBack: () -> Unit = {}) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("使用说明") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Feishu bot setup
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("一、创建飞书自定义机器人", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "1. 打开飞书，进入需要接收通知的群聊\n" +
                            "2. 点击右上角「...」→「设置」→「群机器人」\n" +
                            "3. 点击「添加机器人」→ 选择「自定义机器人」\n" +
                            "4. 设置机器人名称（如：短信转发）\n" +
                            "5. 复制 Webhook 地址（格式如：https://open.feishu.cn/open-apis/bot/v2/hook/xxx）\n" +
                            "6. 点击「完成」",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // App setup
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("二、配置转发规则", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "1. 在「Rules」页面点击右下角「+」添加规则\n" +
                            "2. 填写规则名称（如：验证码）\n" +
                            "3. 填写匹配模式（正则表达式，每行一个）：\n" +
                            "   • 匹配验证码：验证码|校验码|verification\n" +
                            "   • 匹配特定发送者的内容：税务局.*验证码\n" +
                            "   • 匹配所有短信：.*\n" +
                            "4. 粘贴飞书机器人的 Webhook 地址\n" +
                            "5. 点击「Save」保存",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Test rules
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("三、测试规则", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "1. 在「Rules」页面点击左下角「▶」进入测试\n" +
                            "2. 手动输入发送者和短信内容，或点击「Pick from Inbox」从收件箱选择\n" +
                            "3. 点击「Test」查看哪些规则匹配\n" +
                            "4. 匹配的规则会显示「Push」按钮，点击可实际推送到飞书验证",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Remote config
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("四、远程配置（可选）", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "支持从远程 URL 同步规则配置：\n\n" +
                            "1. 在「Settings」页面填写远程配置 URL\n" +
                            "2. 点击「Sync Now」获取配置\n" +
                            "3. 确认规则内容后点击「Apply」应用\n\n" +
                            "远程配置格式（YAML）：\n" +
                            "rules:\n" +
                            "  - name: \"验证码\"\n" +
                            "    patterns:\n" +
                            "      - \"验证码|校验码\"\n" +
                            "    webhook: \"https://open.feishu.cn/...\"\n" +
                            "    enabled: true",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Troubleshooting
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("五、常见问题", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "收不到验证码短信？\n" +
                            "→ 打开「短信」App → 设置 → 智能信息服务 → 关闭「验证码安全保护」\n\n" +
                            "App 被系统杀死？\n" +
                            "→ 在「Settings」中点击「Open Battery Settings」关闭电池优化\n\n" +
                            "推送失败？\n" +
                            "→ 检查 Webhook 地址是否正确\n" +
                            "→ 检查网络连接\n" +
                            "→ 在「Log」页面查看错误信息",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}
