# Clash Vergepocket for Android v0.8.0

对话配置增强：非英语输入先由模型做提示词增强并转为英文，结果只填入输入框，用户确认/编辑后再次点发送才真正进入对话；另加固模型返回普通文本时的回复解析。附带版本发布后的 DNS / WebRTC / IPv6 泄露审计结论（修复列入 v0.9.0 路线图）。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增

### 对话配置：非英语输入两步发送（先增强/英译，再手动发送）

- 新增 `core/ChatPromptEnhancer`：检测含非 ASCII 字母的输入（中文、日文、韩文、俄文、带音标的拉丁语等）；构造固定英文系统提示词，要求模型保留所有要求/数量/名称/域名/策略组/节点/顺序、保留专有名词、避免臆造、优先使用 ASCII 标点且不要代码围栏/前言，只输出改写后的英文提示词。
- 输入区有非英语草稿时，**第一次点击发送**只调用 `OpenAiClient.completeText()`（不带 `response_format`，无 JSON 模式）做提示词增强 + 英译；结果显示在输入框，不新增对话气泡。用户确认或编辑后**第二次点击发送**才调用原有 `sendChat()` 真正进入对话。增强请求只发送用户当前输入与固定英文改写指令，不包含当前 YAML 或历史对话。
- 增强中显示“正在增强并翻译为英文…”并禁用输入/发送；失败保留原文并提示，输入区提供 **“直接发送原文”** 按钮作为兜底；纯英文输入仍直接发送，不增加模型调用。提示文字说明会调用“设置”中的模型服务。
- 新增 `OpenedProfile.chatEnhancing` / `enhancedPrompt`；`MainViewModel.enhanceChatPrompt()`、`consumeEnhancedPrompt()` 与 `ChatScreen` 的草稿消费逻辑配合；清空对话/发送在增强期间禁用；切换配置后增强结果不串 profile。
- 修复用户反馈的“中文输入报错”中的协议层脆弱点：`AiProtocol.parseReply()` 在模型返回**普通文本或代码围栏文本而非 JSON** 时，将其保留为助手回复（`yaml`/`patch` 为 null），不再抛出“模型响应不是约定的 JSON 对象”错误；真正的空回复、非法字段类型等仍报错。增强后的英文输入仍主要按原 JSON 协议生成配置草稿。

### 网络隐私审计（不改 VPN/DNS 行为，修复列入 v0.9.0）

- 新增 [docs/NETWORK_LEAK_AUDIT.md](../docs/NETWORK_LEAK_AUDIT.md)，基于源码、依赖清单与 Android 16 测试机接口观察：
  - **DNS 泄露：存在默认路径**——TUN 只把 Android 的 1.1.1.1/1.0.0.1 DNS 查询劫持给 Mihomo；Mihomo 上游默认 `nameserver` 为明文 `223.5.5.5`/`119.29.29.29`，且未设置 `respect-rules`（默认 false）或代理/DoH，上游查询直连底层网络。用户 YAML 自带的 DNS 可能避免，但应用不保证。
  - **WebRTC：本应用自身无 WebView/WebRTC/STUN 依赖或代码**，因此无自带 WebRTC 泄露路径；第三方应用（TikTok/浏览器）的 IPv4 UDP 会进 TUN，但 IPv6 存在旁路风险。应用自身 OkHttp 流量被 `addDisallowedApplication(packageName)` 排除在 VPN 外，属设计选择。
  - **IPv6 旁路：存在设计缺口**——`VpnService.Builder` 只有 IPv4 地址/默认路由与 IPv4 DNS；`ipv6:false` 只在 Mihomo 运行时生效，不接管 Android IPv6 路由。测试机底层 `rmnet_data1` 存在全局 IPv6 地址，具备现实触发条件；本轮未抓包/未取得 VPN 运行时 `ip -6 route`（服务未导出，shell 启动被权限拒绝）。
  - 后续路线图见 `docs/ROADMAP.md` 与审计文档：v0.9.0 优先 IPv6 全捕获/封堵、DNS 走代理/防泄露选项、泄露自检与双栈真机抓包。

## 质量与验证

- 单测 **15 个套件 / 97 项，0 失败 / 0 错误 / 0 跳过**；新增 `ChatPromptEnhancerTest` 3 项（非 ASCII 检测、系统提示词/原文、规范化）与 `OpenAiClientTest.completeTextOmitsJsonModeAndReturnsPlainContent` 1 项（本地 Mock HTTP 断言无 `response_format` 且返回纯文本）；更新 `AiProtocolTest` 覆盖普通文本/代码围栏文本兜底。
- `:app:testDebugUnitTest :app:assembleRelease` 成功（3 分 7 秒）；versionCode **11** / versionName **0.8.0**；无新增权限/依赖；APK 76,732,611 字节，签名证书不变。
- 真机（Xiaomi 13 Ultra / Android 16 / HyperOS 3.0）：用临时 ADBKeyboard 向对话输入框注入中文 `给当前配置新增一个名为Tokyo的select策略组`（`adb shell input text` 对中文会 NPE，所以用 ADBKeyboard 广播）；第一次点发送后输入框变成 `Add a new select policy group named Tokyo to the current configuration.`，消息列表未新增；第二次点发送后英文提示作为用户气泡进入对话，并收到成功回复：已新增名为 Tokyo 的 select 策略组（6 个日本节点及 Proxy 兜底）的草稿说明，未自动应用配置。旧对话中此前的“模型返回了空内容”错误消息仍在，但不是本轮新增；本轮英文两步发送链路无新错误。
- 测试后已恢复 Sogou 输入法、卸载 ADBKeyboard、`locksettings set-disabled false`、强停应用；系统语言/时区/TikTok locale/mock GPS 状态与进入前一致，无 VPN/7890 残留。

## 未验证 / 边界

- 真机只测了成功路径（中文 → 英文 → 手动发送 → 模型成功回复）；增强失败、网络超时、空增强结果、直接发送原文按钮、切换 profile 期间的增强结果隔离由代码路径与单测覆盖，未逐项真机注入故障。
- 增强效果取决于所用模型对系统提示词的遵守程度；模型输出仍可能保留原始中文专有名词（例如用户指定的节点名），这是有意保留；`lastEnhanced` 保证相同结果不会再次触发增强。非 ASCII 只含标点/emoji 的输入不会触发增强。
- DNS/WebRTC 审计为静态结论；IPv6 旁路、真实 DNS 查询目的地址、TikTok/浏览器 WebRTC 行为需在启用 VPN 的双栈网络下抓包或查看 `ip -6 route` 后才能升级为“已实测”。
- 原有未验证项（TikTok “附近”推荐、实体相机二维码解码、自定义非内置值逐项系统同步、Android 13 以下系统语言切换等）不变。

## 校验值

| 项目 | 值 |
| --- | --- |
| APK 文件 | `clash-vergepocket-for-android-0.8.0-release.apk` |
| 大小 | **76,732,611 字节**（约 73.2 MiB） |
| SHA-256 | `402668a957661e1b69022490c8d58314309576e8dde3740632f6bb67298256b6` |
| 签名证书 SHA-256 | `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634` |
| versionCode / versionName | 11 / 0.8.0 |

同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 19 节、`docs/NETWORK_LEAK_AUDIT.md` 与 `docs/ROADMAP.md`。
