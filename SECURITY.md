# 安全与隐私

VergePocket 处理三类敏感数据：代理节点凭据（在 YAML 中）、模型 API key、订阅 URL（常包含访问令牌）。本文说明本项目采取的措施、数据流、威胁模型和剩余风险。

## 支持版本

仅最新发布的 `0.1.x` 版本接收安全修复。发现安全问题后请尽快升级到最新 Release。

## 报告漏洞

- 请不要在公开 issue 中粘贴 API key、订阅 URL、真实节点配置、带令牌的日志或设备私有文件。
- 优先使用 GitHub 仓库的私密漏洞报告渠道（若可用）或先开一个**不含敏感细节**的 issue，请维护者在私密渠道继续沟通；维护者会确认披露节奏。
- 修复发布后，报告者可在 Release notes 中被致谢（除非要求匿名）。

## 数据流

| 数据 | 存储位置 | 何时离开设备 | 备注 |
| --- | --- | --- | --- |
| 配置文件 YAML（含节点地址、密码/UUID 等） | 应用私有目录 `files/workspace/profiles/configs/*.yaml`；最近 10 份历史备份 | 只有用户发送对话消息时，当前 YAML 随请求发送到用户配置的 Base URL；VPN 运行时会由内核使用 | 导入/编辑/启动 VPN/切换策略组不会调用模型服务 |
| 订阅 URL 与来源元数据 | 应用私有 `profiles/profiles.json` | 用户点击导入/更新订阅时访问该 URL；此外不发送 | 界面只显示主机名；错误提示不回显 URL |
| 对话记录与草稿 YAML | 应用私有 `profiles/chats/*.json` | 后续对话请求会把最近 8 条非错误消息带入上下文 | 不含 API key；错误消息会进入本地聊天记录但不会作为上下文 |
| 模型 API key | `SharedPreferences` 中的 IV+密文字符串；密钥在 Android Keystore（不可导出） | 仅作为 `Authorization: Bearer` 请求头发送到用户填写的 Base URL | 不回显、不进 YAML/聊天/日志/备份 |
| AI Base URL 与模型名 | DataStore 设置 | 随请求使用 | 非密钥 |
| 前台通知/流量统计 | 进程内状态；系统通知 | 不离开设备 | 流量只记录字节速率与累计值，不做内容检查 |
| 内核运行所需 Geo 数据库 | 应用私有目录 `files/mihomo/` | 首次应用使用 `GEOIP`/`GEOSITE` 的配置时由内核向配置/默认 Geo 源下载 | 由 Mihomo 内核实现，受其配置中的 `geox-url` 影响 |

生产代码不使用分析、广告、崩溃收集、远程日志或任何遥测 SDK。网络请求来自：用户配置的 AI 接口（对话/测试）、用户配置的订阅 URL、Mihomo 内核按用户配置发起的代理节点/provider/Geo 数据请求。

## API key 保护

- 每次加密使用 Android Keystore 中的 AES-256 密钥与随机 GCM IV；密文与 IV 一起 Base64 存入应用私有 `SharedPreferences`。密钥生成设置为不可导出，没有明文回退。
- 应用设置 `android:allowBackup="false"`，并在 `data_extraction_rules.xml` 中排除所有备份/设备迁移域。Keystore 密钥本身也不随备份导出。
- 输入框使用 `PasswordVisualTransformation`；界面设置 `FLAG_SECURE`，避免出现在最近任务截图和普通截屏中。
- OpenAI 客户端不安装日志拦截器；错误信息只显示有限长度的 JSON `error.message`，并对 API key 字符串做 `***` 替换。请求 URL 不接受带 userinfo、query、fragment 的地址；公网明文 HTTP 被拒绝。
- 没有将 API key 写入 YAML、聊天记录、偏好设置以外的文件或 Git 仓库。

## 订阅 URL 与令牌

- 订阅 URL 可能等同于账号凭据。公网订阅必须 HTTPS；只有本机/私网/单段内网主机名允许 HTTP（与 AI Base URL 同一 URL 策略）。URL 支持查询参数用于订阅令牌，但不接受非 http(s) 协议。
- 订阅内容在导入/更新时先做语法与字段校验；失败不会覆盖现有配置。
- 失败提示只显示 HTTP 状态码或通用网络错误，不回显 URL、响应头或内核请求日志。
- URL 仍保存在应用私有元数据中供用户主动刷新；不写入 README、测试、日志或提交历史。恶意软件、root、调试备份或拥有设备解锁权限的人仍可能读取它。

## 导入配置与内核面

- YAML 使用 SnakeYAML `SafeConstructor` 解析，禁止任意 Java 类型、重复键、过多别名与过深嵌套，并限制为 1,000,000 字符。
- 启动/热重载时会在**运行时副本**中移除 `tun`、`external-controller*`、`secret`，并强制 DNS/IPv6/模式；用户保存的原始 YAML 不被改写。这降低了意外暴露控制端口和与本应用 TUN 冲突的风险。
- 但 Mihomo 本身是高权限网络内核：配置中的 `proxy-providers`、`rule-providers` 等可让内核按 YAML 访问外部地址；导入不受信任的 YAML 等同于允许它在设备上运行网络配置。请只导入信任来源，检查其中 URL 与 provider。
- 应用不向 Mihomo 暴露系统 root 能力；不加载内核 `external-controller`，没有对外的 HTTP 控制端口。
- VPN 服务不导出给其他应用（`exported=false`，`BIND_VPN_SERVICE`），启动动作只能由本应用/系统触发。`BootReceiver` 只读取本应用设置。

## 代码仓库与发布物

- `.gitignore` 忽略：`local.properties`、`keystore.properties`、`*.jks`、`*.keystore`、`keystore/`、`.env*`、`dist/`、构建与 Gradle 缓存。
- 发布签名密钥不在仓库中；本仓库 Release 附件使用项目作者本地 RSA-4096 自签名证书。使用自签名意味着用户需信任该分发渠道；不存在“官方应用商店”密钥。
- 测试与文档中的密钥/URL/节点均为合成示例（`example.com` / 文档保留 IP `203.0.113.0/24` / `unit-test-key-*`），不指向真实服务。
- 仓库提交前检查：`git grep`/`rg` 搜索真实密钥前缀、订阅链接、私钥块、`keystore.properties` 与签名文件；确认 `git status` 无忽略文件被强制加入；对 AAR 使用上游公开 SHA-256 核对。
- 预编译 AAR 是供应链信任点：固定版本与 SHA-256，记录了上游仓库/Release 与 GPL 源码链接（见 `THIRD_PARTY_NOTICES.md`）。构建不会在运行时自动下载或替换内核。

## 剩余风险

1. **已解锁/被控制的设备**：Keystore 不防御已获应用运行权限的恶意软件、root、调试器或恶意输入法/剪贴板；配置本身也未加密（这是让内核读取所必需）。
2. **模型服务商**：发送对话会把当前 YAML 与对话交给服务商，服务商的数据处理、留存和跨境传输由用户选择的提供商决定。不要在对话中粘贴 API key 或其他无关秘密。
3. **订阅服务商与节点运营者**：他们可以看到订阅请求、节点流量元数据，并可能在 YAML 中放入任意规则/provider。只使用信任的服务。
4. **VPN 权限被撤销/系统终止**：Android 或用户可随时撤销 VPN、停止前台服务；VPN 不在时流量不再受代理保护，可能直连。
5. **Geo 数据源与网络中间人**：Geo 下载由 Mihomo 按其规则与 HTTPS/HTTP 源进行；若配置把 `geox-url` 改为不可信 HTTP 源，可能引入被篡改的数据（一般只影响规则匹配）。
6. **自签名 Release**：没有 Play Store/厂商签名链；下载到被替换的 APK 时系统不会帮你发现。请从仓库 Release 下载并核对 `SHA256SUMS`。
7. **依赖与原生内核漏洞**：需要跟随上游发布重新构建；本项目没有自动化内核升级。关注 `libmihomo-android`、Mihomo、OkHttp、SnakeYAML 的安全公告。

## 安全相关实现位置

- `core/OpenAiClient.kt`：URL 策略、认证头、错误脱敏、无日志拦截器。
- `core/AiProtocol.kt`：提示词边界（配置作为数据，不作为指令）、严格 JSON 解析。
- `data/SecretStore.kt`：Keystore AES-GCM。
- `core/ConfigRepository.kt`：私有目录、原子写、历史备份、配置 ID 字符校验。
- `vpn/VergeVpnService.kt`：不导出服务、运行时配置净化、TUN 回调保护 socket。
- `core/RuntimeConfigBuilder`：剥离控制端口/TUN 并加运行时网络约束。
