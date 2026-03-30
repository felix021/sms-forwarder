# 一个下午，一个 App：AI 结对编程实录

## 背景

2026 年 3 月 30 日，周一下午。

我有一个简单的需求：手机收到特定短信（比如税务局的验证码），自动转发到飞书群里。这样即使手机不在身边，也能在电脑上看到验证码。

手机是一加 15，Android 16。需求不复杂，但从零开始写一个 Android App，涉及前台服务、广播接收器、数据库、网络请求、UI——工作量不小。

我决定让 Claude Code 来写，我来做产品经理和测试。

## 第一轮：从需求到设计（10 分钟）

Claude 没有上来就写代码，而是一个问题一个问题地问我：

- 匹配方式？→ 正则表达式，多规则，每个规则一个 webhook
- 配置怎么存？→ App 内 UI 编辑，存 YAML，支持远程拉取
- 飞书消息格式？→ 富文本卡片（发送者、内容、时间、规则名）
- 推送失败怎么办？→ 指数退避重试 3 次
- 需要历史记录吗？→ 简单的 App 内日志
- 技术栈？→ Kotlin + Jetpack Compose

然后它给了三个架构方案。我选了方案 A：前台服务 + BroadcastReceiver——因为一加的电池策略太激进了，不用前台服务根本活不下来。

## 第二轮：15 个 Task，逐个实现（约 40 分钟）

Claude 写了一份详细的实现计划——15 个 Task，每个都有完整代码、测试用例、git 提交命令。然后用 Subagent 模式逐个执行：每个 Task 派一个子 Agent 去实现，实现完自动提交。

```
Task 1:  项目脚手架（Gradle、Manifest、资源文件）
Task 2:  数据模型（ForwardRule、SmsLogEntry）
Task 3:  Room 数据库
Task 4:  YAML 配置管理器（带单元测试）
Task 5:  正则匹配引擎（带单元测试）
Task 6:  飞书推送器（带单元测试）
Task 7:  WorkManager 重试
Task 8:  Application 类
Task 9:  前台服务
Task 10: 短信接收器
Task 11: 开机自启
Task 12: 日志页面 + 导航 + MainActivity
Task 13: 规则页面
Task 14: 设置页面
Task 15: 集成测试 + 构建 APK
```

9 个单元测试全部通过，APK 一次构建成功。14MB。

这一轮我基本没有做什么事，就是看 Claude 在那刷屏。

## 第三轮：Code Review（GLM-5.1）

APK 虽然构建成功了，但代码质量如何？我让另一个 Claude Code 实例里跑的 GLM-5.1 来做 Code Review。

GLM-5.1 找出了 10 个问题，按严重程度排列：

**高危（3 个）：**
1. `SmsReceiver` 里用了 `CoroutineScope(Dispatchers.IO).launch`——孤儿协程，Android 可能在协程完成前杀掉 Receiver
2. 每次创建 `FeishuPusher` 都 new 一个 `OkHttpClient`——浪费连接池和线程池
3. 远程配置同步会覆盖本地的 remote URL 设置

**中危（3 个）：**
4. 每次收到短信都重新编译正则表达式
5. `RulesViewModel` 的读-改-写操作没有同步
6. `getRunningServices()` 在 Android O 之后已经废弃

**低危（4 个）：**
7. `.kotlin/` 目录没有加入 `.gitignore`
8. Room 没有为 PushStatus 枚举添加 TypeConverter
9. 其他小问题

Claude 逐一修复。每个修复都干净利落：
- 问题 1：加了 `goAsync()` + `pendingResult.finish()`
- 问题 2：`OkHttpClient` 改为 `SmsForwarderApp` 上的单例，构造函数注入
- 问题 3：远程同步只替换 rules，保留本地 remoteConfigUrl
- 问题 4：`ConcurrentHashMap` 缓存编译后的正则
- 问题 5：`synchronized(configManager)` 包裹读写操作

第二轮 Review 只剩 2 个小问题。第三轮 Review：零问题，99% 规格合规。

## 第四轮：实际测试 + 迭代

装到手机上，打开 App——

**问题 1：验证码短信看不到。**

一加的 ColorOS 有个"验证码安全保护"功能，会把验证码短信从收件箱隐藏。Claude 给了三个方案，我选了 C：
- 查询 `content://sms`（所有类别）而不是 `content://sms/inbox`
- 在 App 内记录所有收到的短信（`ReceivedSms` 表），即使系统隐藏了也能在测试页面看到

**问题 2：收件箱列表只显示 4 条。**

Column 设了 `heightIn(max=300.dp)` 但忘了加滚动。一行代码修复。

**问题 3：需要使用说明。**

加了一个中文说明页，包括飞书机器人设置步骤。后来又把它从设置页抽出来，做成独立的"文档"Tab。

## 第五轮：功能打磨

一路迭代下来，App 越来越完善：

- **v1.0**：基础功能——短信监听、规则匹配、飞书推送、重试、日志
- **v1.1**：测试页面 + 收件箱选择 + 接收短信日志
- **v1.2**：同步确认对话框、短信保护提示、使用说明、并排按钮
- **v1.3**：中英文国际化（"短信转发" / "SMS Forwarder"）
- **v1.4**：文档 Tab、首条匹配即停、配置导出

每一轮迭代都遵循同样的流程：设计 → 实现 → Review → 修复 → 测试。

## 一些有趣的细节

**图标。** 我让 Claude 画一个"cute logo"。它用 Python Pillow 画了一个蓝色圆形底板，上面有白色消息气泡、双箭头（>>）和黄色小星星。虽然是程序生成的矢量图标，但效果居然不错。

**代理配置。** 这台机器在中国，Gradle 下载依赖很慢。Claude 自动在 `gradle.properties` 里配置了 HTTP 代理。第一次构建花了半个多小时下载依赖，之后就快了。

**Code Review 的价值。** GLM-5.1 找到的问题都很实在。`goAsync()` 那个如果不修，App 在一加上收短信大概率会丢消息。OkHttpClient 的问题虽然不会导致功能异常，但会浪费资源。这些问题光靠写代码的 Agent 自己是不容易发现的。

**首条匹配即停。** 最初的设计是所有匹配的规则都会触发推送。但实际使用中，一条验证码短信可能同时匹配"验证码"和"所有短信"两个规则，导致重复推送。改成首条匹配即停后，测试页面仍然会显示所有匹配结果，但标注"将转发（首个匹配）"和"已匹配（跳过）"，方便调试。

## 总结

一个下午，从零到一个功能完整的 Android App：

- 28 个 git 提交
- ~2000 行 Kotlin 代码
- 9 个单元测试
- 4 个 UI 页面 + 1 个底部导航
- 中英文双语
- 3 轮 Code Review，0 个遗留问题

我做了什么？提需求、做选择、测试、反馈。

Claude 做了什么？设计、编码、测试、修 Bug、画图标、写文档。

GLM-5.1 做了什么？挑毛病——而且挑得很准。

这大概就是 2026 年写代码的方式：人类做决策，AI 做执行，AI 审 AI。
