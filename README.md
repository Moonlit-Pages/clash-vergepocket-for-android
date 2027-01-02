# Clash Vergepocket for Android

独立实现的 Android 代理配置客户端，参考 [clash-verge-rev](https://github.com/clash-verge-rev/clash-verge-rev) 的能力模型，使用 **Jetpack Compose** 编写界面、以 [libmihomo-android](https://github.com/oviron/libmihomo-android) 内嵌 **Mihomo（Clash.Meta）** 内核，并通过 Android `VpnService` 接管设备流量。0.2 起还内嵌了 Shizuku 风格的无线调试配对/特权后端与 Nrfr 风格的 SIM 运营商覆盖，用于 TikTok 区域解锁场景，无需再安装 Shizuku 或 Nrfr 独立应用。

> 非官方项目：与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 均没有隶属、赞助或背书关系。请仅将本软件用于合法合规的用途，并遵守你所在地区的法律、网络服务商及平台条款；本项目不提供任何节点、订阅、代理服务或 TikTok 内容。

[![License: GPL-3.0-only](https://img.shields.io/badge/License-GPL--3.0--only-0E7C66.svg)](LICENSE)
![minSdk 26](https://img.shields.io/badge/minSdk-26-0E7C66)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF)

**发布物：** [GitHub Release v0.17.0](https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.17.0) · [源码仓库](https://github.com/Moonlit-Pages/clash-vergepocket-for-android)

> **更名说明**：项目原名 VergePocket，现已更名为 **Clash Vergepocket for Android**，GitHub 仓库同步更名为 [clash-vergepocket-for-android](https://github.com/Moonlit-Pages/clash-vergepocket-for-android)（旧链接由 GitHub 自动重定向）。应用显示名已更新；`applicationId` 与 Kotlin 包名仍保留 `io.github.moonlitpages.vergepocket`（部分内部标识如类名、TUN 设备名也保持不变），因此既有安装可直接覆盖升级。

## 快速上手（v0.17.0）

1. 下载并安装 [v0.17.0 Release](https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.17.0) 中的 APK。首次启动会生成一个只有 `DIRECT` 兜底的默认配置；首页“首次设置向导”可按 4 步完成最小配置（可点“不再显示”关闭）。
2. 准备自己的代理订阅（本项目不提供节点、订阅或任何代理服务）。在“配置”页点 **“扫码导入订阅（二维码）”** 扫描订阅链接二维码（首次需允许相机权限），或点“订阅 URL 导入”粘贴地址；`http(s)` 与 `clash://install-config?url=…` 均可。导入/“更新订阅内容”时会先校验，通过后才保存。
3. 若订阅里没有任何 TikTok 域名规则，应用会自动向 `PROXY`（没有则首个 `select`）策略组补齐 20 条 TikTok/ByteDance 代理规则，并在消息里提示；已有 TikTok 规则或没有可选策略组时不会改动。把导入的配置设为“当前”。
4. 回首页点“启动代理”，在系统弹窗中允许 VPN。内置的 `country.mmdb`、`geoip.dat`、`geosite.dat` 会在首次启动/重载时自动复制到内核私有目录，无需手工准备 GeoIP/GeoSite 文件。
5. 需要 TikTok 区域一致性时，打开“解锁”页：先在步骤 1 完成通知配对并“启动特权服务”，再在顶部 **“目标国家”** 卡片选择目标国家并点 **“应用目标国家（同步设备与 VPN 出口）”**。应用会尽量对齐 SIM 覆盖、系统时区、TikTok 应用语言、定位权限、模拟 GPS 与 VPN 出口节点；打开“同时切换系统语言/地区”后还会切换整机语言（默认关闭，可一键恢复）。卡片逐项显示当前值/目标值；硬件设备指纹保持真机，详见 [docs/TARGET_COUNTRY.md](docs/TARGET_COUNTRY.md)。
6. 手机上需自行安装正版 TikTok，并用可用账号登录。TikTok 还会检查 IP、账号、语言/时区、定位与风控，因此不保证任何账号/地区都能直接浏览；本应用不内置、不分发 TikTok。

> 说明：v0.4.0 在“GeoIP/GeoSite 自动准备 + 自动补 TikTok 规则”之上，把定位一致性所需的系统侧设置做成了一次点击；但仍需你拥有可用的海外订阅、完成系统授权（无线调试配对/特权服务）、自行安装并登录 TikTok。应用无法替用户获得代理服务、系统权限或账号，也不能保证 TikTok 服务端放行或一定出现目标地区的“附近”视频。

## 这个项目是什么

Clash Verge Rev 是面向桌面系统的 Tauri/React + Rust 客户端，能力包括配置订阅与增强链、节点/策略组管理、规则、代理模式、系统代理/TUN、托盘与热键等。Android 上无法直接设置“系统 HTTP 代理”，也不能照搬桌面服务和托盘模型。Clash Vergepocket for Android 采用以下对应关系：

| 桌面端能力 | Clash Vergepocket for Android 的实现 |
| --- | --- |
| Mihomo 内核 + 配置模型 | 内嵌 `libmihomo-android v0.3.23`（mihomo v1.19.36）AAR，进程内调用 |
| 系统代理 / TUN 接管 | `VpnService` + 内核 TUN；不修改 Android 系统代理设置 |
| Profiles / 订阅 / YAML | 本地 YAML 配置仓库；支持新建、文件导入、订阅 URL 与刷新 |
| 规则与策略组 | 结构化手动编辑（节点/策略组/规则）、YAML 源码编辑、运行时切换 select 策略组 |
| 代理模式 | 首页切换 rule / global / direct，运行时调用内核 `updateConfig` |
| 托盘、热键、开机自启 | 前台通知（含“停止”按钮）+ 可选开机广播；不含托盘和热键 |
| Merge / Script 增强链 | 由“对话草稿 + 合并/整份替换”替代；不执行 JavaScript |
| WebDAV 备份、内核自动更新、UWP/Tailscale、QR 等 | 未实现，见[已知限制](#已知限制与未验证项) |
| TikTok 区域限制（SIM 运营商识别） | 内嵌 `shizuku-embed`（基于 Shizuku）的配对/后端与 Nrfr 的 CarrierConfig 覆盖逻辑，入口在“解锁”页 |

详细的 PC 能力拆解、Android 替代方案的代价、技术选型与模块里程碑见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)。Shizuku/Nrfr 的能力边界、权限模型、失败边界与验收条件见 [docs/SHIZUKU_NRFR_INTEGRATION.md](docs/SHIZUKU_NRFR_INTEGRATION.md)。

## 功能

### 1. 手动配置 Clash

- **基础设置**：`mixed-port`、`allow-lan`、`ipv6`、`log-level`。
- **代理节点**：增、删、改。类型支持 `ss`、`ssr`、`vmess`、`vless`、`trojan`、`hysteria`、`hysteria2`、`tuic`、`wireguard`、`http`、`socks5`、`snell`、`ssh`、`anytls`、`mieru`。除名称/类型/服务器/端口外，节点专有字段通过 YAML 映射编辑，未知字段在保存与往返中保留。
- **策略组**：增、删、改，类型 `select`、`url-test`、`fallback`、`load-balance`，多选成员；`url-test`/`fallback`/`load-balance` 可配置健康检查 URL 与间隔。
- **规则**：增、删、改、上移、下移；支持任意 Mihomo 规则文本，校验目标引用与常见格式错误。
- **YAML 源码**：完整 YAML 编辑，输入时异步校验语法和字段，只有无错误时才能保存；无法覆盖正在运行的有效配置。
- 每次保存前校验；删除仍被策略组或规则引用的节点/策略组会被阻止。保存后自动生成最近 10 份历史备份。

### 2. 对话式配置（OpenAI 兼容）

- 在“设置”中填写 Base URL、模型名与 API Key，调用 `{Base URL}/chat/completions`。
- 小配置（YAML ≤ 80,000 字符）用完整 YAML 协议：模型必须返回严格 JSON `{"reply":"...","yaml":"完整配置或 null"}`；大配置不再拒绝发送，只发送精简摘要并要求返回严格 JSON 局部补丁 `{"reply":"...","patch":{"ops":[...]}}`（不返回完整 YAML）。摘要包含顶层字段、节点名称/类型、策略组概览及首尾与 TikTok/解锁相关规则索引，不包含节点地址与凭据。
- 大配置补丁支持 `set`（顶层字段）、`upsertGroup`、`setGroupMembers`、`deleteGroup`、`upsertProxy`、`deleteProxy`、`addRule`、`updateRule`、`removeRule`。补丁应用在本机完整 YAML 上，随后统一做语法、字段、引用校验；补丁操作非法或结果无效时显示错误且不能应用。
- 收到草稿后先做校验；不通过时显示错误，草稿不可应用，可一键“让模型修复”。
- 校验通过后显示草稿统计与差异：
  - **小配置：合并**：以当前配置为底；按名称更新/新增节点和策略组，未提到的现有项保留；新规则插入到第一条 `MATCH` 之前；顶层字段采用草稿值；适合“添加/修改”类请求。
  - **小配置：整份替换**：用草稿完整替换，草稿中缺少的节点/策略组/规则会被删除；需要二次确认；适合删除或重排类请求。
  - **大配置：应用修改**：局部补丁已在本地应用到完整配置并生成精确结果，确认后直接按该结果保存（保留补丁中的更新/删除），不显示合并/替换选择。
- 草稿记录生成时的配置 SHA-256；如果期间手动修改过配置，应用会被阻止，需要重新生成。最终结果会再次校验。
- 只有点击“应用”才写入文件；应用成功后若 VPN 正在运行，会请求内核热重载配置。对话修改顶层 `mode` 且当前配置处于激活状态时，会同步运行模式并按新值热重载。
- 对话只能修改 YAML 配置本身（包括 VPN 策略组、规则，以及 TikTok 解锁的配置层：域名规则与策略组映射）；不能直接执行 SIM 运营商覆盖、无线调试配对、内嵌特权服务启停或 TikTok 登录操作，这些仍需在“解锁”页或 TikTok 中手动完成。

#### Base URL 与模型名怎么填

**Base URL** 填到服务的 API 前缀，通常以 `/v1` 结尾，也可以直接粘贴完整的 `/chat/completions` 地址。应用会自动补全，不会重复追加：

| 服务 | Base URL 示例 | 模型名示例（以服务商当前列表为准） |
| --- | --- | --- |
| OpenAI | `https://api.openai.com/v1` | `gpt-4o-mini` |
| DeepSeek | `https://api.deepseek.com/v1` | `deepseek-chat` |
| 阿里云百炼兼容模式 | `https://dashscope.aliyuncs.com/compatible-mode/v1` | `qwen-plus` |
| 本地 Ollama（Android 模拟器访问宿主机） | `http://10.0.2.2:11434/v1` | `qwen2.5:7b` |
| 局域网 LM Studio / vLLM 等 | `http://192.168.1.10:1234/v1` | 以服务加载的模型名为准 |

规则与边界：

- 只支持 **OpenAI Chat Completions 兼容**接口；模型需要能按指令输出 JSON。部分“仅支持 Responses API”的模型或端点不适用。
- 请求体发送 `model`、`messages`、`stream:false`，并默认附加 `response_format: {"type":"json_object"}` 以启用服务端 JSON 输出约束（DeepSeek 等兼容服务支持；系统提示已包含 `json` 字样与 JSON 格式样例）。若服务以 HTTP 400/422 拒绝该可选字段，客户端自动回退一次为仅 `model`/`messages`/`stream:false` 的最小请求体；其他错误不重试。不发送 `temperature` 等字段；因此不能强制服务端校验 JSON Schema。
- **非英语输入两步发送（v0.8.0）**：输入中文/日文/韩文/俄文/带音标拉丁等非 ASCII 字母内容后，第一次点发送只调用设置中的模型服务做“英文提示词增强 + 翻译”，结果填入输入框且不新增对话气泡；确认或编辑后第二次点发送才真正进入对话。增强请求只发送当前输入与固定英文改写指令（不含当前 YAML/历史），提示模型保留全部要求、名称、域名/策略组/节点/顺序，优先 ASCII 标点便于复制/ADB 输入。失败保留原文并提示，输入区可点“直接发送原文”。纯英文输入不触发增强。
- **网络隐私加固（0.9.0）**：VPN Builder 与 Mihomo TUN 增加 IPv6 ULA 地址 `fd00:1:2:3::1/64` 与 `::/0` 路由；运行时规则 `IP-CIDR6,::/0,REJECT,no-resolve` 拒绝全部 IPv6，封堵 IPv6 旁路（默认生效）。设置页新增“网络隐私”卡片、默认关闭的 **DNS 防泄露（实验：DoH 经目标策略组）** 开关；开启后诊断卡显示“DNS 防泄露：已开启（DoH 经目标策略组）”，VPN 热重载但不改保存的 YAML。诊断卡新增 DNS 防泄露状态与“VPN 路由：IPv4 + IPv6 接管（IPv6 流量 REJECT）”。真机验证 `tun0` 同时有 IPv4/IPv6 默认路由、`ip -6 route get` 走 tun0、IPv4 HTTPS 成功而 IPv6 HTTPS 无响应；开启 DNS 防泄露后域名解析与 IPv4 访问正常。
- **P2 诊断（0.10.0）**：设置页新增 **TikTok 连接诊断（只读）** 卡片：目标策略组、当前节点、当前节点延迟（刷新时经核心 `testDelay` 对当前节点测 `https://www.gstatic.com/generate_204`，失败回退核心历史记录）、当前连接数与最多 8 条 TikTok 当前连接（进程/域名、tcp/udp、命中规则与链路）。TUN 回调实现 `resolveProcess`：Android 10+ 用 `ConnectivityManager.getConnectionOwnerUid` + 包名解析，经 `uid\n包名` 交给 libmihomo，解决 TUN 连接 host 为空时无法归属 TikTok 的问题。进入设置页且 VPN 运行时自动刷新，可手动“刷新”；仅内存快照、不保存历史、不显示订阅 URL/API Key/其他应用连接详情。策略页在已选出口下显示内核 `history` 的最近延迟。真机验证当前配置 TikTok 连接命中 `Match`、链路 `美国节点 / Proxy / Others`，当前节点延迟约 1 秒级。
- **P1 Provider 与出口组（0.11.0）**：设置页新增 **“远程 Provider（规则 / 代理）”** 卡片（核心 `queryExternalProviders` 读取各 rule/proxy provider 的名称/type/vehicle-type/条目数/更新时间；`count<=0` 标“空/可能不可达”；“刷新远程”逐个调用 `updateExternalProvider` 后重读，失败只显示 provider 名称+“刷新失败”，不显示 URL/token）。新增 **“TikTok 出口策略组”** 下拉：只列当前配置的 select 组，可覆盖默认 PROXY/首个 select；选择后作用于自动补 TikTok 规则、目标国家出口切换、诊断目标组、区域解锁页节点显示，保存的 YAML 不改。策略页给嵌套组成员加“（组）”标记并说明先选父子组/自动组由内核处理，提示在设置中选择 select 组以手动固定 TikTok 出口。
- **P2 设备指纹（0.12.0）**：设置页新增 **“设备指纹（默认不伪造）”** 只读卡片：真机型号/设备代号、Android 版本、`Build.FINGERPRINT`、系统语言/地区、时区/自动时区、TikTok 应用语言读取结果，以及可选“整机系统语言/地区”实验（默认关闭，可在解锁页一键恢复）的当前状态。默认不改写 Build 指纹/型号/设备代号，Android ID/广告 ID 也不动；本版实验范围为语言/地区/时区对齐，不是硬件指纹伪造。修复：主 ViewModel 持续订阅 DataStore 设置流，解锁页修改语言实验后返回设置/首页会即时刷新；Android 13+ 查询其他应用应用语言需要签名权限 `READ_APP_SPECIFIC_LOCALES`，普通应用读不到时卡片显示“未读取（受系统权限/版本限制）”，解锁页语言一致性显示“无法读取（系统限制）”，不再误报“跟随系统/已对齐”。未新增权限/依赖。
- **P1 中英日多语言（0.13.0）**：设置页顶部新增 **“界面语言”** 下拉（跟随系统 / 简体中文 / English / 日本語；DataStore `ui_language`，默认跟随系统），选择立即生效、重启保持，只改本应用显示文字，不改系统语言、TikTok 应用语言、配置或 AI 请求。新增 `ui/LocalizedText.kt` 兼容 Material3 `Text` 的显示层包装、`ui/i18n/UiTranslator.kt`（静态整句 O(1) 查找、`<0>` 模板整串匹配与嵌套值翻译、冒号标签前缀、多行回退）和 1112 条/语言的 `UiTranslations.kt` 词典（机器翻译初稿 + 关键术语人工校正）。所有界面 `Text` 改为本地化组件；底部导航、Snackbar、Toast、图标/按钮 `contentDescription`、复制诊断信息与 VPN 前台通知均接入；`SectionLabel` 先翻译再应用原有大写样式。聊天/模型消息、配置名、代理/策略组名、规则等用户内容传 `localize=false` 保持原文。无新增权限/依赖；系统授权弹窗、系统通知栏 UI 仍随系统语言。翻译为机器初稿，未做完整母语审校。
- **P2 OEM 兼容与架构抽取（0.14.0）**：新增 [docs/OEM_COMPATIBILITY.md](docs/OEM_COMPATIBILITY.md) 兼容矩阵/回归清单（Xiaomi 真机已验；OPPO/OnePlus、三星、Pixel、华为/荣耀、vivo/iQOO 等明确标“未实测”）。设置页新增 **“OEM 兼容性提示（只读）”**：按 `Build.MANUFACTURER/BRAND` + SDK 识别厂商族，给实测范围、无线调试配对（Android 11 以下提示电脑 ADB）、CarrierConfig/运营商覆盖、后台/通知四条提示，无网络/无权限/不上传。新增纯 `OemCompatibility`、`RegionConsistencyEvaluator`：把解锁页 9 项一致性判定/汇总从 `RegionScreen` 抽成可 JVM 单测的纯逻辑（修复汇总颜色硬编码 7），新增 `OemCompatibilityTest` 3 项、`RegionConsistencyTest` 3 项。`RegionViewModel` 完整依赖注入/拆分与 Compose/Robolectric UI 测试仍是后续项；无新增权限/依赖；词典扩展到 1143 条/语言。
- **城市、出口守护与体验补强（0.15.0）**：解锁页“参考城市（定位 / 时区）”下拉：美国 10 个、日本 5 个、英国/加拿大/澳大利亚/德国/法国/意大利/西班牙/韩国/中国台湾/中国大陆主要城市；其他国家和自定义档案保留自身/默认城市。切城市只改参考坐标与时区，不改国家码、TikTok 语言、SIM 运营商和 VPN 出口。设置页新增 **“目标出口健康守护（日本 / 美国）”**（默认开启）：JP/US（含自定义档案按国家码）规则模式约每 30 秒测 TikTok 目标组，当前同国节点 ≤1500 ms 保持，否则切换延迟最低健康同国节点；无健康同国节点时只在运行时规则 REJECT TikTok 域名、其他流量继续 VPN，恢复后自动解除；单次 3 秒、最多 5 候选，不改 YAML。设置页 API 卡新增 **“非英语输入先增强为英文”** 开关（默认开启）；聊天增强中可取消，失败内联显示并可重试/直接发送原文（liveRegion）；解锁页新增 **“TikTok 缓存清理引导”** 三步弹窗（只清缓存，不清数据；可打开应用详情）。网络隐私决策：`dnsLeakGuard` 默认仍关闭（见 [NETWORK_LEAK_AUDIT.md](docs/NETWORK_LEAK_AUDIT.md) 第 7 节）；本轮真机验证 IPv6 路由走 tun0、IPv4 204、域名 200、IPv6 连接失败；无 root/tcpdump、纯 IPv6/其他 OEM 待后续。详见 [EXIT_HEALTH_GUARD.md](docs/EXIT_HEALTH_GUARD.md)。
- **v0.16.0 验证与测试增强**：无运行时功能变更。真机端到端验证（Xiaomi 13 Ultra / Android 17，内嵌特权服务 UID 2000）目标 US 档案：Los Angeles 状态下点“应用目标国家”后 `persist.sys.timezone=America/Los_Angeles`、自动时区关，`dumpsys location` 的 gps/network mock 提供者 last location 均为 `34.052200,-118.243700`；切回 New York 并再次应用后时区恢复 `America/New_York`、两 mock 提供者坐标均为 `40.712800,-74.006000`。新增 `OpenAiClientTest.completeTextTimeoutMapsToReadableFailure`：测试服务器延迟 1200ms，客户端 readTimeout 200ms/callTimeout 3s，验证增强超时失败可读、API Key 被隐藏且在 1s 内触发。
- **v0.17.0 架构与测试升级**：`RegionViewModel` 改为 `ViewModel` 构造注入 `VergePocketApp`/`SettingsStore`，`RegionScreen` 用新 `RegionViewModelFactory` 创建；新增纯对象 `RegionTargetResolver`（内置/自定义国家档案+主要城市解析、出口守护国家码，`VergeVpnService` 复用）与 `RegionSyncMessages`（14 类同步/恢复文案）；抽出 `RegionCityPicker`/`ExitGuardCard` 两个 Compose 组件供解锁页与设置页复用。新增 12 项测试（`RegionTargetResolverTest` 5、`RegionSyncMessagesTest` 4、Robolectric 4.16.1 + Compose `ui-test-junit4` 的 `RegionControlsUiTest` 3），共 26 套件 141 项；Release 构建与 Xiaomi 13 Ultra 真机回归通过。**边界**：特权同步流程仍由 RegionViewModel 协调（未拆成多个服务类）；Compose 测试为组件级，不代表完整屏幕/真实后端集成。
- 公网地址必须 HTTPS。只有 `localhost`、回环/私网 IPv4、`.local`、单段内网主机名或 `10.0.2.2` 允许 HTTP。URL 不能带用户名密码、查询参数或片段；因此需要 `?api-version=` 的 Azure OpenAI 风格端点不兼容。
- “测试连接”请求 `{Base URL}/models`，不消耗对话 token，但有些兼容服务未实现 `/models`，测试失败不代表 `/chat/completions` 一定不可用。
- 小配置对话请求会包含当前完整 YAML；大配置对话只发送精简摘要（不发送代理服务器地址与节点凭据，但节点名、策略组、规则与对话仍会发送给模型服务商）。请只在你信任的模型服务商处使用；不发送消息时不会调用模型服务。非英语输入的增强/英译是另一次模型调用，只发送当前输入与固定英文改写指令，不包含当前 YAML 与历史对话；结果填入输入框后仍需手动再次发送。
- 最近 8 条消息按字符预算进入上下文：小配置完整 YAML 请求上限 120,000 字符，大配置摘要请求上限 48,000 字符（摘要本身上限 28,000 字符），超出预算的旧消息会被丢弃；最新用户消息始终保留。单条用户消息或模型服务商自身更小的上下文仍可能导致请求被服务端拒绝。

### 3. 导入 YAML 与订阅

- 通过系统文件选择器导入 `.yaml`/`.yml` 或任意文本文件；也支持从 `http(s)` 订阅 URL 导入并后续刷新。
- **扫码导入订阅（0.4.0，0.4.1 增强）**：“配置 → 添加配置 → 扫码导入订阅（二维码）”调用相机扫码，**“从相册选择二维码图片”**可读取相册二维码；支持 `http(s)` 订阅 URL 或 `clash://install-config?url=…`（也支持 `clashmeta://`、`mihomo://`，可带 `name`）。识别后先弹确认框（仅显示来源主机），点“下载并导入”后自动下载、校验、自动补 TikTok 规则、保存并打开配置；相机权限按需申请（`CAMERA`，`android.hardware.camera` 非必需）。相册二维码已在真机用合成订阅验证；实体二维码相机解码仍待验证。扫描/相册解析器与像素解码有 6+3 项单测。
- 导入前先校验 YAML 语法与字段：
  - 语法错误（含行/列）或字段错误：显示“导入未完成”对话框，**不创建配置，也不覆盖现有配置**。
  - 只有警告（如缺少策略组、没有代理节点）：允许导入，并提示警告数量。
- 订阅读取上限约 1 MB；公网订阅必须 HTTPS（本机/私网允许 HTTP），错误提示不回显带令牌的订阅 URL。
- 订阅 URL 仅保存在应用私有元数据中用于“更新订阅内容”；界面只显示主机名。
- 订阅导入/更新通过校验后，若配置没有 TikTok 域名规则且存在 `PROXY`/`select` 组，会自动补齐 TikTok 代理规则（见下文“自动补齐”）；补充后的 YAML 会再次校验，失败则保留原配置不覆盖。

### 4. 代理、策略组与后台

- 启动 VPN 前需要系统 VPN 授权；前台服务通知显示连接状态和“停止”按钮。
- 首页可切换 `rule` / `global` / `direct`；运行中即时调用内核，失败则回退并提示。
- “策略”页展示当前配置的策略组；`select` 组可点击成员切换实际出口，其他类型展示内核自动选择结果。
- 支持“开机后自动启动 VPN”开关（需已授权 VPN；受各厂商后台策略影响，可能不生效）。
- 支持配置热重载：编辑当前配置或更新 AI 草稿后，VPN 不需要重新授权即可应用新配置。

### 5. 区域解锁（内嵌 Shizuku + Nrfr 能力，TikTok）

- **不安装 Shizuku/Nrfr 应用**：Clash Vergepocket for Android 内嵌社区分支 `shizuku-embed` 的无线调试配对、ADB 客户端、原生 starter、特权后端和宿主 Binder 桥；端口/配对码与后端控制都在应用内完成。
- **仍需系统授权**：用户必须在 Android“开发者选项 → 无线调试”中手动完成配对（Android 11+ 可在本机完成；低版本非 root 需电脑 ADB，已 root 设备可选“Root 启动”）。应用无法自动获得或绕过 ADB shell/root 权限。
- **SIM 运营商覆盖**：移植 Nrfr 的 CarrierConfig 覆盖/还原逻辑（SIM1/SIM2 独立、国家码与运营商显示名、覆盖后回读、回退到 shell 身份代理和自指向 instrumentation、兼容 OEM 状态栏同步）。不修改实体 SIM 卡。
- **TikTok 走 VPN**：“解锁”页可一键向当前配置补充 20 个 TikTok/ByteDance 域名的代理规则（目标优先 `PROXY`，否则首个 `select` 策略组；插入到第一条 `MATCH` 前且不重复），沿用现有 Mihomo/VPN 出口。
- **自动补齐**（0.3.0 起）：从“订阅 URL 导入”或“更新订阅内容”得到的配置若完全没有 TikTok 域名规则，且存在 `PROXY` 或任一 `select` 策略组，应用会在保存前自动补齐同样的 20 条规则并在消息中提示；订阅本身已有 TikTok 规则，或没有可选策略组时不改写。手动按钮仍保留。
- **真实边界**：TikTok 还看 IP、账号、语言/时区、定位与风控；CarrierConfig 覆盖不一定被所有 ROM/版本接受，也不保证浏览成功。设备上仍需已安装 TikTok；本应用不包含它。若没有活动 SIM、没有海外出口或 TikTok 未安装，都不能完成“浏览 TikTok”。
- **目标国家定位一致性（0.4.0，0.4.1 增强）**：“解锁”页顶部“目标国家”卡片内置 28 国档案（时区、TikTok 应用语言、代表城市坐标、默认运营商、节点别名）。点“应用目标国家（同步设备与 VPN 出口）”后，经内嵌特权服务（Shizuku shell）对齐：所有活动 SIM 的 CarrierConfig 覆盖；系统时区（并关闭自动时区）；Android 13+ 的 TikTok 应用语言；已安装 TikTok 的精确+大致定位权限与已授予状态；`gps` + `network` 测试提供者的模拟 GPS（目标城市坐标）；VPN 已连接时在 TikTok 使用的策略组中按国旗/名称匹配并切换节点（支持一层嵌套 select）。卡片显示逐项当前值→目标值与同步结果，可“移除模拟 GPS”。实现、逐维度“当前值→目标值”、手动项与切换说明见 [docs/TARGET_COUNTRY.md](docs/TARGET_COUNTRY.md)。
- **P0 增强（0.4.1）**：① “验证出口国家（经当前 VPN 出口）”经本机 mixed-port 请求 Cloudflare trace / ipinfo JSON，显示真实出口 IP 国家与来源（仅点击触发，不写日志，不上传订阅信息）；② 模拟 GPS 重启丢失后，在特权服务可用时打开解锁页可自动恢复上次应用的模拟 GPS（只恢复 GPS，不改时区/SIM/语言）；③ 修复“停止代理”后 127.0.0.1:7890 残留：停止时通过内核 `startListener` → `updateConfig {"mixed-port":0}` → `stopListener` → `stopTun` 真正关闭混合端口（真机 10 次启停 10/10 通过）；④ GitHub Actions：`android.yml` 单测/Debug 构建 + `release.yml` 发布签名上传（需在仓库配置 `KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_PASSWORD`、`KEY_ALIAS` secrets；本轮未在本机运行 Actions）。
- **P1 首批（0.5.0）**：① 目标国家卡片新增“自检：X / 7 项已对齐”（时区/TikTok 语言/定位权限/GPS/SIM/VPN 节点名匹配/真实出口 IP）与“重新检查”按钮；② 首页“首次设置向导”卡片（4 步、导入订阅/打开解锁快捷按钮、“不再显示”持久化）；③ 目标国家卡片底部“系统语言设置”与“TikTok 应用信息”手动入口（系统语言/权限/缓存清理提示）。自定义目标档案、系统语言自动化、订阅/provider 健壮性、中英日多语言与 P2 仍在路线图。
- **P1 自定义档案（0.5.1）**：解锁页“目标国家”下拉新增 `CUSTOM · 自定义目标国家`；可填写国家码、显示名、IANA 时区、TikTok 应用语言、参考城市、经纬度、默认运营商、节点别名（逗号分隔）；校验后保存为本机 DataStore JSON（无订阅信息）。自定义档案参与 SIM/时区/语言/GPS/节点别名匹配与出口规划；仍需点“应用目标国家”才修改系统。对话框缩短为 230dp 可滚动区，键盘弹出时保存/取消仍可点。
- **P1/P2 增量（0.6.0）**：① 重启后检测到模拟 GPS 测试提供者丢失、且特权服务可用时，打开解锁页会重新应用完整目标国家系统同步（SIM/时区/TikTok 应用语言/定位权限/模拟 GPS）；桥接未就绪时在后续轮询重试，同步结果给出逐项报告；② 订阅下载对 HTTP 429/5xx 与网络异常重试一次，错误不泄露 URL/token；③ 订阅响应头 `subscription-userinfo` 解析为流量/到期数字存入本地元数据，并在订阅卡片显示摘要；④ 设置页“诊断信息（只读）”可查看/复制版本、内核、Android/Build、目标国家、模拟 GPS 期望、向导状态、当前配置与订阅流量/到期（不含订阅 URL、API Key、节点地址）。系统语言自动化、中英日多语言、可选指纹实验与多 OEM 矩阵仍待做。
- **P1 系统语言/地区自动化（0.7.0）**：解锁页目标卡片新增默认关闭的 **“同时切换系统语言/地区”** 开关。开启后点“应用目标国家”或重启自动恢复时，应用通过特权 shell 调用 `ActivityManager.updatePersistentConfiguration`（APK 内置 2,704 字节 `assets/system-locale.dex` 辅助；源码在 `tools/system-locale/`）把整机语言/地区切到目标档案的 `locale`，无需 root/重启；保存首次修改前的完整系统语言列表，卡片出现 **“恢复原系统语言/地区（…）”** 按钮可一键还原。开启时自检计入“系统语言/地区”（X / 8），关闭时维持 X / 7；未开启时仍不静默修改系统语言。真机已验证切换、恢复与重启自动恢复（含系统语言）。
- **目标国家边界**：时区/权限/模拟 GPS/应用语言依赖特权服务；VPN 必须先连接；节点名/旗帜匹配不证明真实出口 IP，需点“验证出口国家”自查（经 Cloudflare/ipinfo 公共 IP 查询，查询时会把出口 IP 发给该服务）；系统语言/地区默认不自动修改，0.7.0 起可在目标卡片开启“同时切换系统语言/地区”（会改变整机语言并支持恢复）；硬件 Build 指纹不自动修改（手动项见文档）；多时区国家仅一个默认时区/城市；模拟 GPS 重启后需特权服务可用并在解锁页自动恢复（0.6.0 起为完整目标国家系统同步，需先启动服务；失败可手动重新应用/去开发者选项改模拟位置）；TikTok 账号/风控与“附近”推荐仍无法保证。
- **高风险功能**：内嵌后端具备 ADB shell 级权限。默认不启用 TCP、Watchdog、离线启动或 Root；备用内嵌管理页只作为高级入口。请只在自己的设备上使用并阅读安全说明。

## 构建

### 环境要求

- **JDK 21**（已验证 Eclipse Temurin 21.0.13.1）。0.1.x 的 JDK 17 环境不再足够：内嵌 Shizuku 库与宿主 Kotlin/Java 目标为 21。
- **Android SDK Platform 36**、**Build-Tools 36.0.0**、**NDK 29.0.13113456**、**CMake 3.31.6**（`compileSdk = 36`、`targetSdk = 35`、`minSdk = 26`）。
- **Gradle 8.14.3**（Wrapper 固定）与 **AGP 8.11.1**；首次构建需要访问 Google Maven / Maven Central / JitPack（仅 `com.github.topjohnwu.libsu`）下载依赖。
- **ANDROID_HOME** 环境变量必须设置：`includeBuild("third_party/shizuku-embed")` 不会读取根项目的 `local.properties`。`ANDROID_SDK_ROOT` 也会被部分组件读取。
- 需要网络和约数 GB 可用磁盘（NDK、CMake、依赖与 Native 编译）；不再需要 Go。APK 内含预编译的 `libmihomo-android` AAR 与从 vendored 源码构建的 Shizuku 原生 starter。

安装 SDK 组件示例（任选你惯用的方式）：

```bash
sdkmanager "platforms;android-36" "build-tools;36.0.0" \
  "ndk;29.0.13113456" "cmake;3.31.6"
export ANDROID_HOME=/path/to/Android/Sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"
```

### Debug 构建

```bash
git clone https://github.com/Moonlit-Pages/clash-vergepocket-for-android.git
cd clash-vergepocket-for-android

# 根项目可用 local.properties；但 composite build 需要环境变量
printf 'sdk.dir=/path/to/Android/Sdk\n' > local.properties
export ANDROID_HOME=/path/to/Android/Sdk

# Linux / macOS
./gradlew :app:testDebugUnitTest :app:assembleDebug
# Windows PowerShell / CMD
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。0.2 起 debug 与 release 使用**相同 applicationId**（内嵌 Shizuku 的原生 starter 和清单必须在编译期绑定同一个宿主 ID），debug 只是版本名带 `-debug` 并用调试证书签名；因此 debug/release 不能互相覆盖安装，切换签名需先卸载。

### Release 构建（使用你自己的签名密钥）

仓库**不包含**发布签名密钥。`app/build.gradle.kts` 在项目根目录检测到 `keystore.properties` 时才启用 release 签名；该文件与 `*.jks` 均已加入 `.gitignore`。

```bash
keytool -genkeypair -keystore release.jks -alias clashvergepocket \
  -keyalg RSA -keysize 4096 -validity 10000

cat > keystore.properties <<'EOF'
storeFile=release.jks
storePassword=你的密钥库密码
keyAlias=clashvergepocket
keyPassword=你的密钥密码
EOF

./gradlew :app:assembleRelease
```

Windows 下 `storeFile`、`keyAlias` 等同样写入项目根目录 `keystore.properties`，命令用 `.\gradlew.bat :app:assembleRelease`。产物：`app/build/outputs/apk/release/app-release.apk`。

本仓库的 GitHub Release 附件由项目作者用本地生成的 RSA-4096 密钥签名，**该密钥不在仓库中，也不应被复用**。如果要发布自己的版本，请生成新密钥并自行分发。

### 构建说明与可复现性

- 版本锁定见 [gradle/libs.versions.toml](gradle/libs.versions.toml)；Gradle Wrapper 固定为 8.14.3，host AGP 固定为 8.11.1，以与 vendored `shizuku-embed` 对齐。
- `gradle.properties` 设置了 `org.gradle.native=false` 与 `kotlin.compiler.execution.strategy=in-process`，避免受限环境下的 native 集成问题；如本地需要文件监听等 native 能力，可在自己的用户级 Gradle 配置中覆盖。
- 预编译内核：`app/libs/libmihomo-android-v0.3.23.aar`（官方 release 资产），SHA-256 `a143c177c5199f601b59a8c5e2dc11072d2d1d53ec1b625f1c43522865ff6294`，与上游发布页一致。来源与许可证见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
- 内嵌特权组件：`third_party/shizuku-embed/` 为固定提交 `8f96f3fca576d60e12cdbe63fb65b0da873dd45b` 的 vendored 源码（含嵌套的 Shizuku-API 源码），不联网自动更新；本项目的修改、许可与来源见该目录的 `MODIFICATIONS.md` 与 `LICENSE`。Nrfr 移植代码与归属见 `third_party/nrfr/`。
- 内嵌库要求 host `jniLibs.useLegacyPackaging = true`（原生 starter 需从 APK 提取后执行）；`libclash.so` 的 AAR 二进制本身未改动。
- 同时构建 Debug 与 Release 时，vendored `shell` 模块会向同一个 `manager/src/main/assets/rish_shizuku.dex` 写入各自产物；`shell/build.gradle` 已固定 `assembleRelease` 在 `assembleDebug` 之后运行，使 Release APK 使用压缩后的 release dex（见 `third_party/shizuku-embed/MODIFICATIONS.md` 第 5 项）。
- Release APK v0.3.0 约 72.8 MiB（76,380,377 字节），Debug（0.2.1 旧构建）约 77.6 MiB（81,325,199 字节）。体积主要来自 `arm64-v8a`、`armeabi-v7a`、`x86_64` 三种 ABI 的 Mihomo 原生库与内置 geodata；内嵌 Shizuku 额外打包了 `x86` 的 `libshizuku.so`/`libadb.so`/`librish.so`，但**仍无 32 位 x86 的 `libclash.so`**，因此 `x86` 设备不能运行内核。

## 运行与配置

1. 安装 APK；首次启动会生成一个只有 `DIRECT` 兜底策略的“默认配置”。
2. 点击首页“启动代理”，在系统弹窗中允许 VPN。成功后通知栏显示状态；再次点击“停止代理”或通知中的“停止”可断开。
3. 在“配置”中新建/编辑/导入配置；只有“当前”配置会交给内核。启动 VPN 前若配置有错误会拒绝启动。
4. 想要手动示例：新建配置，进入“代理节点”→“添加”，例如类型 `ss`，服务器 `203.0.113.10`（文档保留地址，仅作格式示例），端口 `443`，附加字段：

   ```yaml
   cipher: aes-256-gcm
   password: "change-me"
   ```

   然后在“策略组”把该节点加入 `PROXY`，在“规则”里添加 `DOMAIN-SUFFIX,example.com,PROXY` 和 `MATCH,PROXY`，保存基础设置，最后设为当前配置。不要把示例密码当作真实凭据。

5. 导入的 YAML 至少应有一个可用的 `proxies`（或 `proxy-providers`）以及正确的 `proxy-groups`/`rules`。常见订阅可能包含 `proxy-providers`、`rule-providers`、`GEOIP`/`GEOSITE` 等；内核会按配置处理。0.3.0 起 APK 已内置 `country.mmdb`、`geoip.dat`、`geosite.dat`，并在首次启动/重载时自动复制到应用私有内核目录，默认路径下 `GEOIP`/`GEOSITE` 不再需要联网下载；但 `rule-providers` 或配置顶层 `geox-url` 指定的远程文件仍由内核按配置联网获取，网络不可达时仍可能影响启动或规则生效。历史问题与真机记录见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 9 节。

6. **TikTok 区域解锁**（可选）：确保已安装 TikTok、设备有活动 SIM 且已连接 Wi-Fi；准备一个具备海外出口的可用节点/订阅，并让当前配置包含 `select` 策略组（默认 `PROXY` 即可）。若订阅没有任何 TikTok 规则，导入/更新时已自动补齐；也可在步骤 3 手动补。
   1. 打开“解锁”页，按“步骤 1”完成通知配对（或手动端口/配对码），然后点“启动特权服务”，等待状态为“运行中”、UID 为 2000（Root 启动则为 0）。
   2. 在“步骤 2”读取 SIM 卡，对每张卡选择目标国家码（例如 `US`）和匹配的运营商名（例如 `T-Mobile USA`），点“保存生效”。双卡通常需要分别覆盖；用“还原”撤销。
   3. 在“步骤 3”点“为当前配置添加 TikTok 代理规则”，确认 `VPN 已连接` 且所选策略组的出口在海外。若尚未启动 VPN，回首页授权并启动。
   4. 彻底结束并重新打开 TikTok 验证。完成配对/启动后无需安装 Shizuku 或 Nrfr。完整步骤、无法避免的系统授权与失败边界见 [docs/SHIZUKU_NRFR_INTEGRATION.md](docs/SHIZUKU_NRFR_INTEGRATION.md)。

### 交给内核的运行时变换

原始保存的 YAML **不会被这些变换修改**；启动/热重载时只对运行时副本生效：

- 删除 `tun`、`external-controller*`、`secret`：TUN 文件描述符与控制器由本应用管理，避免出现两个 TUN 或暴露本地控制端口。
- 运行模式采用“设置 → 首页”的模式值；`mode` 字段在把配置设为当前时作为初始值读取一次。
- 运行时强制 `ipv6: false`、`dns.enable: true`、`dns.ipv6: false`，缺失时补 `fake-ip`/`fake-ip-range` 与公共 DNS 列表；并在规则最前插入 `IP-CIDR6,::/0,REJECT,no-resolve`（配合 Android TUN 的 IPv6 地址/默认路由，接管后拒绝 IPv6，避免双栈旁路）。
- 可选 **DNS 防泄露**（设置 → 网络隐私，默认关闭）：开启后运行时以 Cloudflare DoH（1.1.1.1/1.0.0.1）替换 nameserver，设 `respect-rules: true`、`proxy-server-nameserver`（default-nameserver 作为 proxy 域名引导）并移除 fallback/nameserver-policy/direct-nameserver；规则最前插入两条 `IP-CIDR,1.1.1.1/32|1.0.0.1/32,<目标策略组>,no-resolve` 让 DoH 经目标策略组。只改运行时副本，保存的 YAML 不变。
- `allow-lan` 按保存值保留；开启会让局域网设备访问本机混合端口，请自行评估暴露面。

## 密钥与隐私

- **API Key 存储**：Android Keystore 生成不可导出的 AES-256 密钥；使用 AES/GCM/NoPadding 加密，`SharedPreferences` 中只保存随机 IV + 密文。没有明文回退；Keystore 不可用时保存会失败并提示。
- **界面与备份**：API Key 输入使用密码遮罩且从不回显；窗口设置 `FLAG_SECURE`；`allowBackup=false`、`dataExtractionRules` 排除全部数据；不集成任何分析、广告、崩溃上报 SDK。
- **日志**：生产代码不写请求头、请求体、API Key 或订阅 URL。网络错误信息会去掉 API Key、限制长度；订阅错误不回显 URL。
- **扫码与相机**：`CAMERA` 权限仅用于扫码导入订阅（`zxing-android-embedded`，Apache-2.0）；二维码内容在内存中解析后交给现有下载流程，不写入日志或发布物；应用不保存/上传相机画面。失败提示不回显含令牌的订阅 URL。
- **仓库**：`.gitignore` 忽略 `local.properties`、`keystore.properties`、`*.jks`、`*.keystore`、`.env*`、`dist/` 与构建缓存；提交前会执行密钥与订阅链接模式的扫描。测试只使用合成字符串（如 `unit-test-key-123456`），不含真实密钥。
- **对话服务的数据边界**：当前 YAML 和最近对话仅在用户发送消息或点击“测试连接”时发送到用户配置的 Base URL。模型服务商如何处理数据由其政策决定。配置中可能含有节点地址与凭据，发送前请确认你信任该服务商。
- **订阅和节点**：订阅 URL 可能包含令牌；仅保存在本机私有目录。任何拿到已 root 设备、解锁屏幕或应用私有目录备份的人仍可能读取配置或订阅；Keystore 只能降低离线提取明文密钥的风险，不能抵御已控制设备的攻击者。
- **导入配置的可信性**：YAML 可声明外部 `proxy-providers`/`rule-providers` 等，内核会按其指示联网。请只导入你信任的配置；运行时剥离 `external-controller*` 并不阻止其他 provider 网络请求。
- **内嵌特权后端**：0.2 起 APK 内含一个可按 ADB shell（或 root）身份执行有限系统调用的后端、无线调试配对组件和备用管理页。它只允许宿主 UID 访问，但一旦应用进程被攻破或被篡改，危害显著高于普通代理客户端。配对码/ADB 密钥不写入日志；默认不启用 TCP、Watchdog、离线启动或 Root。新增权限（合并自内嵌库）包括 `WRITE_SECURE_SETTINGS`、`CHANGE_WIFI_STATE`、`NEARBY_WIFI_DEVICES` 与 Android 12 及以下的 `ACCESS_FINE_LOCATION`；仅在 Android 11+ 通知配对/离线恢复或备用管理页的高级功能中可能用到。详见 [SECURITY.md](SECURITY.md)。
- **未安装 Shizuku/Nrfr 的边界**：无线调试配对与后端启动仍必须由用户在系统设置/通知中授权；Clash Vergepocket for Android 不能静默获取 ADB 或 root。Android 11 以下非 root 仍需电脑 ADB，或使用已 root 设备的 Root 启动。内嵌管理器来自社区 fork `shizuku-embed`，本环境未进行真机配对、后端启动、CarrierConfig 覆盖或 TikTok 实测。

更完整的威胁模型与漏洞报告方式见 [SECURITY.md](SECURITY.md)。

## 验证与验收

自动化验证在本环境（Windows 11、JDK 21.0.13.1、Android SDK 36、Build-Tools 36.0.0、NDK 29.0.13113456、CMake 3.31.6、Gradle 8.14.3、AGP 8.11.1、无连接真机）完成：

| 命令 | 结果 |
| --- | --- |
| `:app:testDebugUnitTest` | **141 项测试全部通过**（26 个套件；v0.17.0 新增 12 项：`RegionTargetResolverTest` 5、`RegionSyncMessagesTest` 4、Robolectric/Compose `RegionControlsUiTest` 3；v0.16.0 的 129 项含 `OpenAiClientTest` 超时故障注入 1 项） |
| `:app:assembleDebug` | 本机本轮未重新打包 Debug；CI（`.github/workflows/android.yml`）已配置运行 `:app:assembleDebug`（需推送后在 GitHub Actions 查看） |
| `:app:assembleRelease` | 与单测同次构建成功（v0.17.0：5 分 8 秒），产出 `app-release.apk`（versionCode 20 / versionName 0.17.0，76,912,971 字节，SHA-256 `d13ee19b27361389efbfa02d548605c68b489d114ee3abf616c6903c093a64e5`，同一本地 RSA-4096 发布证书签名） |
| `apksigner verify` / `aapt2 dump badging` | 签名有效（v2），证书 SHA-256 仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；versionCode 20、versionName 0.17.0、application label `Clash Vergepocket for Android`、minSdk 26 / targetSdk 35 / compileSdk 36；无新增运行时权限，仅测试/debug 配置新增 Robolectric 4.16.1 与 Compose ui-test 依赖 |
| 内置 geodata 打包校验 | 用 Python `zipfile` 读取 APK：`assets/geodata/country.mmdb` 7,671,268 字节、`geoip.dat` 16,876,236 字节、`geosite.dat` 4,410,457 字节，三者 SHA-256 均与 MetaCubeX 上游一致；`LICENSE.txt`、`NOTICE.txt` 同在包内 |
| 内嵌库 composite build | `third_party/shizuku-embed` 的原生 starter/ADB/rish 在四种 ABI 上随宿主构建成功；`<instrumentation>` 位置与 `META-INF/versions/9/OSGI-INF/MANIFEST.MF` 冲突已修复 |
| 内嵌 rish 资源 | Release APK 的 `assets/rish_shizuku.dex` 为 59,720 字节的压缩 release dex；即使 Debug/Release 在同一次 Gradle 调用中构建，顺序也被固定为 Debug → Release |

可复现的验收步骤、测试到功能的映射，以及**尚未在真机/模拟器上验证**的项目，见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md)。自动化环境此前没有连接真机；2027-01-01 的 Xiaomi 13 Ultra（Android 16 / HyperOS）真机实测见该文档第 9 节，包含已通过项、TikTok 播放阻塞点和未修复问题。

2027-01-01 真机验证（v0.3.0）：在 Xiaomi 13 Ultra（Android 16 / HyperOS）上覆盖安装 v0.3.0（versionCode 4）并启动 VPN；日志出现 `[TCP] … match GeoIP(cn) using DIRECT`（内置 GeoIP 已生效，无需联网下载 MMDB）以及 `[TCP] … match Match using Others[🇭🇰香港01 …]`（gvisor TUN 的 TCP 经代理转发正常）。随后在真实订阅（大配置）的“对话配置”页发送只读提示，真实 DeepSeek 返回并被应用解析为「mode = rule；策略组数量 = 15 个；规则数量 = 1559 条。未做任何修改。」，确认 `response_format: {"type":"json_object"}` 被实际服务接受且 JSON 正常解析。TikTok 端到端视频播放仍未验证；详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 12 节。

2027-01-01 真机验证（v0.4.0）：同一台 Xiaomi 13 Ultra（Android 16 / HyperOS 3.0）`adb install -r` 覆盖安装 versionCode 5 成功。目标国家一键同步复测：**HK** → SIM1 HK · CMHK、时区 Asia/Hong_Kong、TikTok 应用语言 zh-HK、定位权限已授予、系统定位开、gps+network 模拟坐标 22.3193,114.1694、VPN 出口节点名匹配并切换；切换到 **MO** → 时区 Asia/Macau、应用语言 zh-MO、SIM1 MO · CTM、模拟坐标 22.1987,113.5439，无澳门节点时提示“名称不匹配”；**JP** 一致性测试 → 时区 Asia/Tokyo、TikTok 语言 ja-JP、SIM1 JP · NTT docomo、模拟 GPS 35.6762,139.6503（gps+network 均 mock）、定位权限已授予、系统定位开、VPN 出口切换为「🇯🇵日本01-Netflix丨OpenAI」（节点名匹配，实际出口 IP 仍需确认）。同步报告逐项成功。配置页“扫码导入订阅（二维码）”按钮可打开 `CaptureActivity`，CAMERA 权限已授予、扫码提示与相机预览正常；真实二维码解码与相册导入未在本轮真机完成。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 13 节；逐维度改动与切换说明见 [docs/TARGET_COUNTRY.md](docs/TARGET_COUNTRY.md)，后续计划见 [docs/ROADMAP.md](docs/ROADMAP.md)。

2027-01-01 真机验证（v0.4.1）：Xiaomi 13 Ultra 覆盖安装 versionCode 6。**7890 修复**：连续 10 次“停止→启动”，10/10 次停止后 `ss -ltn` 无 7890，10/10 次启动后 VPN 重连且端口恢复；**出口校验**：目标 US、出口节点「🇺🇸美国01- Netflix丨OpenAI」，点击“验证出口国家”后显示 `23.247.137.197 · US · 来源 cloudflare`、状态“与目标一致”；**模拟 GPS 自动恢复**：应用 US（模拟 40.7128,-74.006）→ adb 移除两个测试提供者（计数 0）→ 首页再回解锁页 → 自动恢复 2 个提供者（gps 40.712800,-74.006000 mock），结果出现“已自动恢复模拟 GPS（目标 US · 纽约）”；**相册二维码**：合成订阅二维码 `http://127.0.0.1:18080/sub` → 相册选择 → 确认框（来源主机 127.0.0.1）→ 下载并导入 → `GET /sub 200` → 新订阅详情“校验：通过，0 条提示”；**TikTok**：`com.ss.android.ugc.trill` 打开进入 For You 视频流（画面含 Los Angeles 文字、3 秒两截图内容不同），但该版本无 Nearby 标签，目标国家“附近”推荐仍未验证。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 14 节。

2027-01-01 真机验证（v0.5.0）：Xiaomi 13 Ultra 覆盖安装 versionCode 7 成功。**首次设置向导**：首页可见 4 步卡片与“导入订阅/打开解锁”；点“导入订阅”进入配置页；“不再显示”后卡片消失，`am force-stop` 重启应用后仍隐藏（DataStore 持久化）；**自检汇总**：解锁页目标卡片显示 `自检：2 / 7 项已对齐` 与“重新检查”（当时外部自动化未授予 TikTok trill 位置权限、服务未启动，计数与逐项状态一致）；**手动入口**：“系统语言设置”打开 `com.android.settings/.Settings$LocalePickerActivity`，“TikTok 应用信息”打开 `com.android.settings/.SubSettings`。其余 P1 项与 P2 待后续版本。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 15 节。

2027-01-01 真机验证（v0.5.1）：Xiaomi 13 Ultra 覆盖安装 versionCode 8 成功。解锁页目标下拉键盘导航选择 `CUSTOM · 自定义目标国家` → 打开“自定义目标国家档案”对话框（预填当前 US 档案）→ 点“保存并设为目标” → 目标显示 `自定义 · 美国（US）`；`am force-stop` 重启应用后仍显示自定义目标（DataStore JSON 持久化）。真机中发现并修复对话框自动聚焦弹出键盘遮挡按钮：滚动区高度 430dp→230dp，使保存/取消在键盘上方可点（最终包验证对话框按钮 y≈1164–1217、键盘 mInputShown=true 时点击保存成功关闭并保留自定义目标）。自定义值修改系统同步需下一步“应用目标国家”，本轮未逐项实测。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 16 节。
2027-01-01 真机验证（v0.6.0）：Xiaomi 13 Ultra 覆盖安装 versionCode 9 成功。**诊断信息卡**：设置页显示 `Clash Vergepocket for Android 0.6.0`、内核 `mihomo v1.19.36 · libmihomo-android v0.3.23`、Android 16（SDK 36）· Xiaomi 2304FPN6DC、Build 指纹、目标国家 `自定义`、模拟 GPS 期望 `US`、向导已关闭、当前配置（导入的配置（对话））、订阅流量/到期 `未提供或未更新`，不含 URL/API Key/节点地址，并有“复制诊断信息”。**重启后完整恢复**：移除 `gps`/`network` 测试提供者（计数 0），设时区 `Asia/Shanghai`（自动时区开）、清空 `com.ss.android.ugc.trill` 应用 locale；重新安装启动并进入解锁页，在启动内嵌特权服务（UID 2000 · adb）后，同步结果出现 **“已自动恢复目标国家系统同步（目标 US · 美国）”**，逐项为 `SIM SIM1 → US · AT&T`、`时区 → America/New_York（已关闭自动时区）`、`com.ss.android.ugc.trill 应用语言 → en-US`、`定位权限 → 已授予（精确 + 大致位置）`、`系统定位总开关 → 开`、`模拟 GPS → 40.7128, -74.006（纽约；gps + network 测试提供者）`。ADB 复核：`persist.sys.timezone=America/New_York`、`auto_time_zone=0`、`cmd locale get-app-locales … = [en-US]`、`dumpsys location` 中 `gps provider [mock]` 与 `network provider [mock]` 均在。测试中发现并修复两处恢复逻辑缺陷：`ensureBridge()` 失败后不再重试，以及自动恢复调用 `runTargetSync()` 时重复占用 `OperationState` 报“另一个区域配置操作正在进行”。**未在真机复测**：带 `subscription-userinfo` 的在线订阅流量/到期显示与下载重试（由单测/代码路径覆盖）。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 17 节。
2027-01-02 真机验证（v0.7.0）：Xiaomi 13 Ultra 覆盖安装 versionCode 10 成功。**系统语言开关**：默认关闭；打开后立即显示为已勾选并持久化（关闭时恢复未勾选）。**应用目标国家（US）**：系统实际配置 `zh-rCN → en-rUS`、`settings get system system_locales=en-US`；时区 `America/New_York`、自动时区 `0`、TikTok 应用语言 `[en-US]`；同步报告含 `系统语言/地区 → en-US（原值 zh-CN；可用“恢复原系统语言”还原）`；自检 `6 / 8`；出现“恢复原系统语言/地区（zh-CN）”按钮。**一键恢复**：点按钮后系统立即回到 `zh-CN`（配置 `zh-rCN`），TikTok 应用语言仍为 `[en-US]`，报告为 `已恢复原系统语言/地区 → zh-CN（自动切换开关保持不变）`。**重启自动恢复**：移除 `gps`/`network` 测试提供者、时区重置 `Asia/Shanghai`+自动时区开、清空 TikTok locale、重开应用并启动特权服务后，报告为 `已自动恢复目标国家系统同步（目标 US · 美国）`，逐项含 `系统语言/地区 → en-US（原值 zh-CN…）`；ADB 复核 `system_locales=en-US`、配置 `en-rUS`、时区 `America/New_York`、`auto_time_zone=0`、TikTok locale `[en-US]`，`dumpsys location` 有 `gps provider [mock]` 与 `network provider [mock]`，自检 `7 / 8`。期间设备重启后出现图案锁屏，用户解锁后为完成自动化 UI 操作临时 `locksettings set-disabled true`，收尾恢复 `false`（图案未清除）。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 18 节。
2027-01-02 真机验证（v0.8.0）：Xiaomi 13 Ultra 覆盖安装 versionCode 11 成功。**非英语输入两步发送**：因 `adb shell input text` 注入中文会 NPE，临时安装 ADBKeyboard 并向对话输入框注入 `给当前配置新增一个名为Tokyo的select策略组`；输入区显示“发送前会先增强并转为英文…”与“直接发送原文”。第一次点发送（图标 content-desc 为“增强并翻译为英文”）后，输入框变为 `Add a new select policy group named Tokyo to the current configuration.`，消息列表没有新增该文本（确认只是增强/填入，未发送）；第二次点发送（content-desc 变“发送”）后，该英文提示作为用户气泡进入对话，并收到成功回复：“已新增名为 Tokyo 的 select 策略组，成员包含 6 个日本节点及 Proxy（可用作兜底）。…”（未自动应用配置）。测试后恢复 Sogou 输入法、卸载 ADBKeyboard；`locksettings set-disabled false`；强停应用，系统语言/时区/TikTok locale/mock GPS 状态恢复原状，无 VPN/7890 残留。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 19 节。
2027-01-02 真机验证（v0.9.0）：测试机在测试期间由 Android 16 / HyperOS 3.0 OTA 升级到 **Android 17 / SDK 37 / HyperOS 4.0.2.0**（诊断卡与 Build 指纹可见），覆盖安装 versionCode 12 成功（最终包也再次 `adb install -r` 成功）。**IPv6 防旁路**：启动 VPN 后 `ip -o addr show` 显示 `tun0` 有 `172.19.0.1/30` 与 `fd00:1:2:3::1/64`；`ip -4 route` 与 `ip -6 route` 均有 `default dev tun0 table 1057`；`ip -6 route get 2001:4860:4860::8888` 输出 `dev tun0 ... src fd00:1:2:3::1`；`curl -4 https://1.1.1.1/` 返回 301，`curl -6 https://[2606:4700:4700::1111]/` 返回 http=000（5 秒超时），与 IPv6 REJECT 一致。**DNS 防泄露**：设置页“网络隐私”开关初始未选中；开启后即时选中、诊断卡显示 `DNS 防泄露：已开启（DoH 经目标策略组）`，VPN 热重载后 `ping example.com` 成功解析 IPv4 并连通、IPv4 HTTPS 仍 301；关闭后恢复“DNS 防泄露：关闭”，VPN 继续运行。测试后停止代理/强停应用：`tun0`/v6 默认路由/7890 监听/app pid 均消失；恢复 `locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai+自动时区、TikTok locale []、mock GPS 0。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 20 节。
2027-01-02 真机验证（v0.10.0）：Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0 覆盖安装 versionCode 13 成功（调试包与最终包均安装）。启动 VPN 后设置页 `TikTok 连接诊断（只读）` 显示：目标策略组 `Proxy`、当前节点 `🇺🇸美国01- Netflix丨OpenAI`、最终包 `当前节点延迟：1062 ms（刚刚探测）`（调试包另见 652 ms）、`显示前 8 条（当前共 25 条连接）`；TikTok 连接行显示 `com.ss.android.ugc.trill · udp/tcp · Match · 🇺🇸美国01- Netflix丨OpenAI / Proxy / Others`。调试构建抓取原始连接证实 `metadata.uid=10281, process=com.ss.android.ugc.trill, host="", destinationIP=142.251.150.120`，说明 `resolveProcess` 的 UID/包名解析已生效；最终包不再打印调试日志。测试后停止代理、强停应用，`tun0`/7890/app pid/mock GPS 清零；恢复 `locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai+自动时区、TikTok locale []。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 21 节。
2027-01-02 真机验证（v0.11.0）：Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0 覆盖安装 versionCode 14 成功。启动 VPN 后设置页 **“远程 PROVIDER（规则 / 代理）”** 显示空状态 `当前配置没有外部 rule/proxy provider，或内核未报告。`（当前配置确实没有外部 provider）；**“TikTok 出口策略组”** 下拉列出 `自动（PROXY / 首个 select）`、`Proxy`、`OpenAI`、`Netflix`、`DisneyPlus`、`TWMedia`、`Bilibili` 等 select 组。选择 `OpenAI` 后提示已设为 OpenAI，诊断卡显示 `目标策略组：OpenAI`、`当前节点：🇯🇵日本03-Netflix丨OpenAI`、`当前节点延迟：495 ms（刚刚探测）`；恢复“自动”后下拉值恢复。策略页显示 `Proxy` 当前节点与 `最近延迟：708 ms（内核记录）`；当前配置这一屏的可见成员都是叶子节点，未出现嵌套组“（组）”标签（代码路径已实现，未在该配置观察到）。测试后已停止 VPN/强停应用，`tun0`/7890/app pid 归零；恢复 `locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai+自动时区、TikTok locale []、mock GPS 0、TikTok 出口组自动。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 22 节。
2027-01-02 真机验证（v0.12.0）：Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0 覆盖安装 versionCode 15 成功（最终 APK）。设置页 **“设备指纹（默认不伪造）”** 卡片显示真实设备 `Xiaomi 2304FPN6DC`、`Android 17（SDK 37）`、真机 Build 指纹 `Xiaomi/ishtar/ishtar:17/CP2A.260605.016/OS4.0.2.0.XMACNXM:user/release-keys`，以及当前系统语言/时区/自动时区。TikTok 行显示 `com.ss.android.ugc.trill：未读取（受系统权限/版本限制）`；adb 特权 shell `cmd locale get-app-locales` 当时为 `[en-US]`，证明普通应用 `LocaleManager` 读取受限而非“未单独设置”。在解锁页打开“同时切换系统语言/地区”后，卡片显示 `整机系统语言/地区实验：已开启`；关闭后返回卡片显示 `未开启（默认）`。测试中解锁页目标国家自动恢复使时区为 America/New_York、自动时区关；收尾已恢复 Asia/Shanghai + 自动时区、zh-CN、TikTok locale []、mock GPS 0、锁屏、Sogou 输入法，强停应用且无 VPN/7890/app pid。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 23 节。
2027-01-02 真机验证（v0.13.0）：Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0 覆盖安装 versionCode 16 成功。升级前保存的日本語在覆盖安装后保持：设置页/首页/底部导航显示日文（设置页标题 `設定`、`表示言語`，`OPENAI 互換の会話インターフェース`）；切换 English 后设置页 `Settings`、`Interface language`、`OPENAI COMPATIBLE CONVERSATIONAL INTERFACE`，首页 `Proxy connected` / `Stop proxy`，底部导航 `Home / Profiles / Strategy / Unlock / Settings`；强停重启应用后 English 仍保持；切回 `Follow system`（系统 zh-CN）后恢复中文。英文界面下重启 VPN 后，`dumpsys notification --noredact` 显示通知文本 `Connected · Imported configuration`、渠道 `VPN status`、动作 `Stop`。测试后停止代理并强停应用，`tun0`/7890/app pid 清零；恢复 `locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai、自动时区开、TikTok 应用语言清空、mock GPS 0；应用界面语言恢复“跟随系统”。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 24 节。
2027-01-02 真机验证（v0.14.0）：Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0 覆盖安装 versionCode 17 成功。设置页 **“OEM 兼容性提示（只读）”** 卡片显示 `厂商：Xiaomi Xiaomi · 归属：小米 / Redmi / POCO（MIUI / HyperOS）`，并显示 `实测范围`、`无线调试配对`、`CarrierConfig 与运营商覆盖`、`后台与通知` 四条提示；小米提示引用本机已验证的 SIM1 US/AT&T 写入，底部注明只读本机厂商信息不上传。**“解锁”页**重构后正常显示 9 项判定与 `自检：6 / 7 项已对齐`（`syncSystemLocale=false`，系统语言不计入；出口 IP 未检测），无崩溃。测试后停止 VPN/强停应用，无 `tun0`/7890/app pid；恢复锁屏、Sogou 输入法、zh-CN、Asia/Shanghai+自动时区、TikTok locale []、mock GPS 0，应用界面语言保持“跟随系统”。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 25 节与 [docs/OEM_COMPATIBILITY.md](docs/OEM_COMPATIBILITY.md)。
2027-01-02 真机验证（v0.15.0）：Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0 覆盖安装 versionCode 18 成功。解锁页（自定义 US 档案）从 New York 切到 Los Angeles 后显示 `America/Los_Angeles` 与 `34.0522, -118.2437`；设置页“非英语输入先增强为英文”“目标出口健康守护（日本 / 美国）”“DNS 防泄露（实验）”卡片可见。VPN 运行时出口守护（自定义 US、规则模式）状态为 `守护中 · 当前出口 🇺🇸美国01- Netflix丨OpenAI · 772 ms`；IPv6 默认路由走 `tun0`，IPv4 gstatic 204、example.com 解析并 200、IPv6 连接失败。最终包缓存清理引导弹窗完整显示 3 步、包名与“关闭/打开应用信息”。测试后停止 VPN、强停应用，tun0/7890/app pid 清零；恢复锁屏、Sogou、系统语言中文（`zh-Hans-CN`）、Asia/Shanghai + 自动时区、TikTok 语言清空、mock GPS 0、应用语言跟随系统；仓库 clean。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 26 节。
2027-01-02 真机验证（v0.16.0）：Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0 安装 versionCode 19 成功（无运行时变更）。城市端到端：特权服务 UID 2000 运行，US 目标 Los Angeles 状态下点“应用目标国家”→ `tz=America/Los_Angeles`、`auto_time_zone=0`、gps/network mock last location `34.052200,-118.243700`；切到 New York 再应用 → `tz=America/New_York`、gps/network mock last location `40.712800,-74.006000`。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 27 节。
2027-01-02 真机验证（v0.17.0）：Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0 覆盖安装 versionCode 20 成功。解锁页由新 ViewModel 工厂正常创建；`RegionCityPicker` 下拉从 New York 切到 Los Angeles，卡片显示 `America/Los_Angeles`、`34.0522, -118.2437`；点“应用目标国家”后 `persist.sys.timezone=America/Los_Angeles`、`auto_time_zone=0`，gps/network mock 的 last location 均为 `34.052200,-118.243700`（系统/TikTok locale 仍 `en-US`）；切回 New York 再应用后时区 `America/New_York`、gps/network mock 均为 `40.712800,-74.006000`。设置页拆分后的出口守护卡正常渲染（英文 UI 显示 `TARGET EXIT HEALTH GUARD (JAPAN / US)` 与运行状态）。测后恢复 zh-Hans-CN、Asia/Shanghai+自动时区、TikTok locale []、移除 mock GPS、强停应用且无 tun0/7890、锁屏恢复、Sogou 输入法。详见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 28 节。

历史阶段（v0.2.1 及其测试构建，改动均已并入 v0.3.0）：v0.2.1 真机完成安装、无线调试通知配对、内嵌特权服务 UID 2000、SIM1 覆盖及还原、订阅 URL 导入（57 个节点 / 15 个策略组 / 1559 条规则）和 VPN 海外出口；发现 `system` TUN 栈 TCP 超时后改为 `gvisor` 并在测试构建中验证 TUN IPv4 出口恢复 HK；随后完成大配置摘要 + 局部补丁对话、规则插入 MATCH 前、模式同步（56 项单测）以及 JSON 输出加固（57 项单测）。其中第 11 节那轮真实设备验证因锁屏未完成，已在 v0.3.0 轮次补做。详见第 9–11 节。

本环境也尝试过 Android Emulator：WHPX 可用，但 QEMU 启动后停滞、ADB 一直 offline，重启后直接退出，因此未获得任何模拟器运行结果；验收文档记录了失败细节。

## 已知限制与未验证项

- **不是 Clash Verge Rev 的完整移植**：没有 WebDAV/云备份、订阅增强脚本（JavaScript）、Merge 链、内核自动更新、托盘、全局热键、连接/日志页面、DNS 可视化编辑器、规则集/代理提供商的专门界面、UWP/Tailscale、按应用分流、TUN 栈切换、远程控制面板、多用户/服务模式、PC 端的自动更新和系统代理设置。0.4.0 仅支持**订阅二维码**导入，不支持相册选图或通用配置二维码。
- **Android 无法设置全局 HTTP 代理**：不修改系统设置里的代理；使用 VPN 或手动使用本机 `mixed-port`。用户不授权 VPN 时，其他应用不会被代理。
- **VPN 出口以 IPv4 为主，TUN 同时接管 IPv6**：内核 `ipv6:false`、`dns.ipv6:false`，运行时 DNS/fake-ip 为 IPv4；Android TUN 另加 IPv6 ULA `fd00:1:2:3::1/64` 与 `::/0` 路由并 REJECT 全部 IPv6（避免双栈旁路），IPv6-only 网络/依赖 IPv6 严格回退的应用可能受影响。MTU 固定 1500、栈固定 `gvisor`（真机上 `system` 栈只有 DNS/UDP 生效、TCP 会超时；见验收文档第 9 节）。
- **策略组选择的生命周期**：每次重新启动 VPN 使用内核默认选择；切换配置或重启后不会恢复上次手动选择。修改配置触发的热重载会尝试带上当前 `now` 选择，但无法保证全部策略组都保留。
- **Geodata**：0.3.0 起 APK 内置由 MetaCubeX `meta-rules-dat`（GPL-3.0）提供的 `country.mmdb`、`geoip.dat`、`geosite.dat`，并在首次启动/重载时自动复制到应用私有内核目录，无需用户手工准备；来源、版本与 SHA-256 见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。`rule-providers` 与顶层 `geox-url` 指向的远程文件仍按配置联网下载，网络不可达时仍可能影响启动或规则生效；应用不提供自定义 geodata 导入界面。
- **校验器不是完整的 Mihomo Schema**：覆盖常见字段、引用、循环与规则格式，但未知类型/新字段会给出警告并交给内核作最终校验；极少数合法的 provider/规则变体可能被提示或保守拒绝（可用 YAML 源码或反馈修正）。
- **对话兼容性**：需要服务支持 OpenAI Chat Completions；客户端默认请求 `response_format: {"type":"json_object"}`，服务返回 400/422 时自动回退一次为最小请求体；回退时仍需模型自行遵守提示，若输出非 JSON、被截断或被内容策略拒绝，应用会拦截并提示重试。DeepSeek 官方文档支持 JSON Output（响应格式设为 `json_object` 且提示中包含 `json` 字样与示例），本客户端已按此构造请求；本轮真实设备验证因测试机锁屏未完成，需解锁后补做。大配置摘要只列出首尾及 TikTok/解锁相关规则，未列出的规则不能按索引修改；补丁仍需本地校验和用户确认。对话不能直接操作 SIM 覆盖、无线调试配对、内嵌特权服务或 TikTok 登录。
- **APK 体积与 ABI**：Release v0.17.0 约 73.3 MiB（76,912,971 字节；比 v0.16.0 增加 3,100 字节，来自 ViewModel 注入/工厂、解析器/文案与 UI 组件拆分；含内置 geodata、zxing 扫码库与 2,704 字节系统语言辅助 dex）；原生内核只支持 `arm64-v8a`、`armeabi-v7a`、`x86_64`，不支持 32 位 x86（内嵌 Shizuku 的 `x86` 原生库不能弥补内核缺失）；minSdk 26。
- **网络隐私（v0.8.0 审计 / v0.9.0 加固）**：v0.9.0 起 Android TUN 同时接管 IPv6 并在运行时 `IP-CIDR6,::/0,REJECT`，避免 IPv6 旁路（默认生效）；DNS 防泄露为可选开关（默认关闭），开启后 DoH 经目标策略组、`respect-rules: true`、移除 fallback/policy/direct 运行时字段——未开启时默认/多数订阅仍存在 DNS 上游直连，且 proxy-server-nameserver 引导解析仍直连 default-nameserver；未做抓包证明 DoH 实际出口。本应用自身无 WebView/WebRTC/STUN 栈；第三方 WebRTC/QUIC 在 IPv6 下的行为未真机抓包。详见 [docs/NETWORK_LEAK_AUDIT.md](docs/NETWORK_LEAK_AUDIT.md)。
- **诊断边界（0.10.0）**：TikTok 连接诊断只显示当前连接快照、最多 8 条、不保存历史；`host` 为空时以进程包名显示，无法给出具体域名；进程解析依赖 Android 10+ `getConnectionOwnerUid` 与包可见性。刷新会经当前节点访问一次 gstatic generate_204 测延迟；延迟不是 TikTok 实际连接延迟/丢包。策略页延迟仅显示核心已有 `history`，本轮未单独真机复测。
- **Provider / 出口组边界（0.11.0）**：Provider 卡片依赖核心报告，`count=0` 只是“空/可能不可达”，无法区分网络错误、URL 无效或尚未加载；“刷新远程”会逐个请求远程 provider URL，失败只显示名称+“刷新失败”以保护 URL/token 隐私。当前测试机活跃配置无外部 provider，真实远程 provider 刷新路径未真机复测。TikTok 出口组偏好只接受 select 组；url-test/fallback 等自动组仍由内核自动选、不能手动固定。偏好组需重新应用目标国家/在策略页选择后生效；若配置切换后偏好组不存在则回退自动。当前配置可见部分没有嵌套组，`（组）`标签/说明未在该配置真机观察到；仅在代码/编译层验证。
- **设备指纹边界（0.12.0）**：默认不伪造 `Build.MODEL/FINGERPRINT`、Android ID、广告 ID；本版“实验”仍指语言/地区/时区对齐（整机系统语言默认关闭、可在解锁页一键恢复；TikTok 应用语言/时区由目标国家流程管理）。Android 13+ 查询其他应用的应用级语言需签名/安装器权限 `READ_APP_SPECIFIC_LOCALES`，本应用未申请，卡片与解锁页会如实显示“未读取/无法读取”，不保证展示 TikTok 的实际应用语言。普通用户若要通过特权 shell 核对：`cmd locale get-app-locales com.ss.android.ugc.trill`。
- **多语言边界（0.13.0）**：语言是显示层翻译（`LocalizedText` + `UiTranslator` + 词典），不改 `system_locales`、Android 应用级 locale、配置 YAML、VPN 参数或模型请求；支持跟随系统与显式 zh/en/ja，系统为其他语言时回退中文。机器翻译初稿可能有生硬或术语不一致，关键导航/术语已校正，未做完整母语审校。用户内容（聊天/模型输出、配置名、代理/策略组名、规则、草稿摘要）保持原文。英文/日文真机查看了设置、首页、底部导航和 VPN 通知；解锁/策略/配置详情/对话等主要靠统一 Text 包装层与 `UiTranslatorTest` 覆盖，未逐页复核。前台通知在语言切换后需等下一次通知构建才更新；复制诊断信息、无障碍描述未逐项真机验证。系统 VPN 授权弹窗与系统 UI 仍随系统语言。
- **OEM 兼容性边界（0.14.0）**：真实设备回归仍只有 Xiaomi 13 Ultra / Android 17；OPPO/OnePlus/realme、三星、Pixel/AOSP、华为/荣耀、vivo/iQOO 等条目明确为“未实测”，仅是公开行为/通用步骤提示，不等于“支持”保证。`OemCompatibility` 只读 `Build.MANUFACTURER/BRAND` 与 SDK，不探测 ROM 隐藏 API；CarrierConfig 是否成功以“同步结果”为准。`RegionConsistencyEvaluator` 已抽出并单测；v0.17.0 已将 `RegionViewModel` 改为构造函数注入/工厂，并抽出目标解析、同步文案与城市/守护 UI。OEM 卡片的英文/日文文案未在真机逐条查看（词典/语言切换单测覆盖）。
- **城市与出口守护边界（0.15.0）**：城市只改参考坐标/时区，不改国家码、TikTok 应用语言、SIM 运营商或 VPN 出口；内置主要城市仅覆盖 12 个国家/地区，其余国家仅有默认城市；自定义档案保留自身城市并可叠加同国家主要城市。真机验证了城市档案 UI（New York→Los Angeles）并恢复 New York；v0.16.0 已用最终包补测“应用目标国家”对整机时区与双 mock 坐标的写入，v0.17.0 再次回归。出口守护仅 JP/US（含自定义档案两位国家码）、规则模式、默认开启；约每 30 秒、延迟 ≤1500 ms、最多 5 候选、单次 3 秒；无健康同国节点时只 REJECT TikTok 域名（纯 IP 可能不命中）；守护循环依赖 App 进程；本轮真机强制 REJECT 分支未触发，仅单测覆盖。DNS 防泄露仍默认关闭，未有 root/tcpdump、纯 IPv6、其他 OEM 抓包证据。
- **P0 验证边界（0.4.1）**：出口 IP 校验只在用户点击按钮时访问 Cloudflare/ipinfo 公共 IP 查询（经当前 VPN 出口），失败会回退/报错；模拟 GPS 重启后仅在特权服务运行且打开解锁页时自动恢复，只恢复 GPS；直接相机扫描实体二维码解码仍未验证（相册二维码已真机验证）；GitHub Actions release workflow 需配置签名 secrets；未配置时给出 warning 并跳过签名构建/上传，本轮未在本机运行 Actions；“附近”推荐因测试 TikTok 客户端无 Nearby 标签且账号/地区不可控，仍未验证。
- **签名与分发**：release 由本地自签名密钥签名，未上架应用商店；`specialUse` 前台服务类型可能不符合某些应用商店政策。安装时系统可能提示“未知来源”。
- **后台与开机自启**：前台服务受系统省电策略、厂商后台限制影响；开机广播启动 VPN 是 best-effort，可能被 Android 15+ 或 OEM 策略阻止；本环境未在真机上验证这些场景。
- **不包含应用内更新**：内核版本、应用版本都需要重新构建/安装；订阅手动刷新，没有定时同步。
- **界面语言**：界面文案以简体中文为源，v0.13.0 起提供 English / 日本語 显示层词典与跟随系统；系统语言不在支持范围时回退中文。翻译为机器初稿加关键术语校正，未做完整母语审校。
- **TikTok 不保证可用**：CarrierConfig 覆盖只改变 SIM 国家码/运营商显示，不修改实体 SIM，也不改变 IP、账号、语言/时区、定位、设备指纹或服务端风控；双卡、部分 ROM（尤其 OPPO/OnePlus 与部分 Android 16/17）可能拒绝覆盖；TikTok 可能仍显示网络错误/区域限制。设备上必须已安装 TikTok；本应用不内置、不分发 TikTok，也不提供节点/账号。
- **内嵌后端与工具链复杂度**：内嵌 `shizuku-embed` 是较新的社区 fork（单维护者、星标很少），本次 vendored 固定源码并做了小幅授权修改；未独立安全审计。构建需要 JDK 21、SDK 36、NDK 29 与 CMake 3.31.6，APK 体积更大。TCP/Watchdog/开机离线恢复等高级能力保留在内嵌备用管理页，界面上没有默认开启，也未在真机验证。
- **重启与配对恢复**：重启后无线调试/后端不保证仍可用；即使内嵌库提供恢复能力，也需要设备首次解锁、Wi-Fi/ADB 端点或特定权限，且会被 OEM 后台策略影响。每次重启后可能需要重新打开“解锁”页并启动服务，再重新应用/回写 SIM 覆盖。

## 项目结构

```text
app/src/main/java/io/github/moonlitpages/vergepocket/
├─ core/        纯 Kotlin：YAML 编解码、配置模型、校验、合并、仓库、OpenAI 客户端与对话协议
├─ data/        DataStore 设置、Android Keystore 密钥存储
├─ engine/      MihomoEngine：加载 AAR、配置会话、动作调用、TUN 与流量
├─ vpn/         VpnService、前台通知、开机接收器、运行时状态
├─ region/      内嵌后端控制、TikTok 规则、SIM/运营商数据模型、主要城市、出口健康守护、OEM 兼容提示与一致性纯逻辑，以及移植自 Nrfr 的 carrier/ 兼容层
├─ ui/          Compose 主题、组件、MainViewModel、LocalizedText；i18n/ 翻译器与中英日词典
│  └─ screens/  首页、配置列表、配置详情、YAML 编辑器、对话、策略、区域解锁、设置
├─ MainActivity.kt
└─ VergePocketApp.kt
app/src/test/    JVM 单元测试（141 项；v0.17.0 起含 Robolectric/Compose 组件级 UI 测试）
third_party/     vendored shizuku-embed（含 Shizuku-API）与 Nrfr 归属/许可证
docs/            架构、验收、目标国家改动清单与迭代路线图文档
```

模块边界、关键取舍与实现里程碑见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)；后续计划见 [docs/ROADMAP.md](docs/ROADMAP.md)。

## 许可证

本项目以 **GPL-3.0-only** 发布，见 [LICENSE](LICENSE)。内嵌的 `libmihomo-android` 与 Mihomo 内核同为 GPL-3.0；`shizuku-embed`（Apache-2.0，基于 RikkaApps/Shizuku）与移植的 Nrfr 代码（Apache-2.0）也保留归属；AndroidX、Compose、OkHttp、SnakeYAML、Kotlin 等第三方组件来源与许可证汇总见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 发布物校验

- Release APK：`clash-vergepocket-for-android-0.17.0-release.apk`，76,912,971 字节；versionCode 20 / versionName 0.17.0。v0.16.0 的 76,909,871 字节、v0.15.0 的 76,909,871 字节、v0.14.0 的 76,881,455 字节、v0.13.0 的 76,864,715 字节、v0.12.0 的 76,759,667 字节、v0.11.0 的 76,758,151 字节、v0.10.0 的 76,747,763 字节、v0.9.0 的 76,735,239 字节、v0.8.0 的 76,732,611 字节、v0.7.0 的 76,726,055 字节、v0.6.0 的 76,713,561 字节、v0.5.1 的 76,708,277 字节、v0.5.0 的 76,691,753 字节、v0.4.1 的 76,685,265 字节、v0.4.0 的 76,669,777 字节、v0.3.0 的 76,380,377 字节、v0.2.1 的 67,444,147 字节以及更早版本仍保留在旧 Release。
- SHA-256：`d13ee19b27361389efbfa02d548605c68b489d114ee3abf616c6903c093a64e5`（也见 [release/SHA256SUMS](release/SHA256SUMS)）。
- 签名证书 SHA-256：`1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`（自签名 RSA-4096，非应用商店签名；证书 DN 仍为 `CN=VergePocket`，未重新签发）。
- APK 使用 APK Signature Scheme v2；`apksigner verify` 通过。minSdk 26 不要求 v1 签名。
- 0.2.1 的 Debug APK（非发布附件，历史）：81,325,199 字节，SHA-256 `03805a40c34600eaabc57fa82637c611db8687f780a47b2d63be18d071cad644`。它与 Release 使用相同 applicationId，不能相互覆盖安装。
- v0.16.0 在 v0.15.0 基础上新增：无运行时功能变更；真机端到端验证 Los Angeles/New York 切换后“应用目标国家”对整机时区与 gps/network mock 坐标生效；`OpenAiClientTest` 新增超时故障注入单测（延迟服务器 + 短 readTimeout，1 秒内失败并隐藏 API Key）；129 项单测。v0.15.0 的旧 APK 保留在其 Release。
- v0.17.0 在 v0.16.0 基础上新增：RegionViewModel 构造注入与手动 ViewModel 工厂；RegionTargetResolver/RegionSyncMessages 纯对象抽取；RegionCityPicker/ExitGuardCard Compose 组件抽取；Robolectric 4.16.1 + Compose UI 测试 3 项与纯单测 9 项（合计新增 12 项、26 套件 141 项）；Xiaomi 13 Ultra 真机回归城市应用与设置卡渲染。边界：特权同步流程仍由 RegionViewModel 协调，Compose 测试为组件级；v0.16.0 的旧 APK 保留在其 Release。
- v0.15.0 在 v0.14.0 基础上新增：目标国家主要城市选择（12 个国家/地区，含自定义档案）；日本/美国 TikTok 出口健康守护（同国健康优先→无健康只 REJECT TikTok）；对话增强可选关闭/取消/重试/故障内联提示；TikTok 缓存清理引导弹窗；网络隐私实测与 DNS 默认关闭决策；128 项单测。出口守护/城市/隐私边界见 README 与 [EXIT_HEALTH_GUARD.md](docs/EXIT_HEALTH_GUARD.md)、[NETWORK_LEAK_AUDIT.md](docs/NETWORK_LEAK_AUDIT.md) 第 7 节。v0.14.0 的旧 APK 保留在其 Release。
- v0.14.0 在 v0.13.0 基础上新增：OEM 兼容性矩阵/回归清单（[docs/OEM_COMPATIBILITY.md](docs/OEM_COMPATIBILITY.md)）与设置页“OEM 兼容性提示（只读）”（厂商族识别 + 实测范围/无线调试/CarrierConfig/后台提示；无网络/权限/上传）；纯 `OemCompatibility` 与 `RegionConsistencyEvaluator`（解锁页 9 项一致性判定移出 UI，修复汇总颜色硬编码），新增 6 项 JVM 单测；词典扩展至 1143 条/语言。其他 OEM 真机、RegionViewModel 完整 DI 与 Compose/Robolectric UI 测试仍待后续。v0.13.0 的旧 APK 保留在其 Release。
- v0.13.0 在 v0.12.0 基础上新增：设置页“界面语言”（跟随系统 / 简体中文 / English / 日本語，立即生效并持久化）；显示层 `LocalizedText` + `UiTranslator` + 1112 条/语言的 `UiTranslations` 词典（静态、含插值模板、冒号前缀、多行诊断）；底部导航、Snackbar、Toast、无障碍描述、复制诊断与 VPN 前台通知接入；`SectionLabel` 先翻译再大写；用户聊天/配置名/规则等保持原文。未新增权限或依赖；翻译为机器初稿加关键术语人工校正。v0.12.0 的旧 APK 保留在其 Release。
- v0.12.0 在 v0.11.0 基础上新增：设置页“设备指纹（默认不伪造）”只读卡片（真机 Build 指纹/型号、系统语言/时区、TikTok 应用语言读取结果、整机语言实验开关与恢复方式）；主 ViewModel 持续订阅 DataStore 设置流修复返回设置/首页的旧值；区分“TikTok 应用语言读不到”与“未单独设置”（系统签名权限限制），并修正解锁页语言一致性误报。未新增权限或依赖，Build 指纹仍保持真机原值。v0.11.0 的旧 APK 保留在其 Release。
- v0.11.0 在 v0.10.0 基础上新增：远程 Provider（rule/proxy）状态与“刷新远程”；可自定义 TikTok 出口 select 组（自动补规则/目标出口/诊断/区域页全部使用）；策略页嵌套组“（组）”标记与说明。v0.10.0 的旧 APK 保留在其 Release。
- v0.10.0 在 v0.9.0 基础上新增：设置页 TikTok 连接诊断（目标策略组/当前节点/当前节点延迟、当前 TikTok 连接的命中规则/链路/进程）与策略页最近延迟；VergeVpnService 接入 Android UID/包名解析（getConnectionOwnerUid）以识别 host 为空的 TUN 连接；核心 testDelay action 与解析单测。v0.9.0 的旧 APK 保留在其 Release。
- v0.9.0 在 v0.8.0 基础上新增：Android TUN 上的 IPv6 全接管 + 运行时 IP-CIDR6 REJECT（默认）、可选 DNS 防泄露（DoH 经目标策略组/respect-rules，默认关闭）、设置页网络隐私开关与诊断状态、首页 IPv6 文案；真机验证 IPv6 路由接管与 DNS 开关热重载。v0.8.0 的旧 APK 保留在其 Release。
- v0.8.0 在 v0.7.0 基础上新增：对话配置非英语输入先做英文提示词增强+翻译、结果留在输入框由用户再次点发送；增强失败可“直接发送原文”；模型返回普通文本/代码围栏文本时作为助手回复兜底（不再报 JSON 协议错误）；新增 DNS/WebRTC/IPv6 审计文档与 v0.9.0 网络隐私加固路线图。v0.7.0 的旧 APK 保留在其 Release。
- v0.7.0 在 v0.6.0 基础上新增：可选的整机系统语言/地区自动切换与一键恢复（内置 `system-locale.dex` 经特权 shell 的 `ActivityManager.updatePersistentConfiguration`，无需 root/重启）；重启完整恢复包含系统语言；修复开关/恢复按钮界面不即时刷新；新增 3 项系统语言结果解析测试。v0.6.0 的旧 APK 保留在其 Release。
- v0.6.0 在 v0.5.1 基础上新增：订阅下载对 429/5xx/网络异常重试一次；重启后自动恢复完整目标国家系统同步（SIM/时区/TikTok 应用语言/定位权限/GPS）并修复恢复重试与操作锁冲突；订阅 `subscription-userinfo` 流量/到期保存与显示；设置页只读诊断信息卡/复制诊断信息。v0.5.1 的旧 APK 保留在其 Release。
- v0.5.1 在 v0.5.0 基础上新增：自定义目标国家档案（校验、DataStore JSON、匹配/出口规划、JSON 往返单测；对话框键盘遮挡修复）。v0.5.0 的旧 APK 保留在其 Release。
- v0.5.0 在 v0.4.1 基础上新增：一致性自检汇总与重新检查、首页首次设置向导卡、系统语言设置/TikTok 应用信息手动入口。v0.4.1 的旧 APK 保留在其 Release。
- v0.4.1 在 v0.4.0 基础上新增：修复停止后 7890 监听残留；模拟 GPS 重启自动恢复；经当前 VPN 出口验证真实出口 IP 国家（Cloudflare/ipinfo，用户点击）；相册二维码导入与确认对话框；GitHub Actions CI/发布工作流。v0.4.0 的旧 APK 保留在其 Release。
- v0.4.0 在 v0.3.0 基础上新增：解锁页“目标国家”一键定位一致性（28 国档案、时区、TikTok 应用语言、定位权限、gps+network 模拟 GPS、SIM 覆盖、VPN 出口名称匹配、逐项当前/目标值与结果、移除模拟 GPS）；配置页“扫码导入订阅（二维码）”；TikTok 包可见性 `<queries>`；Shizuku shell 退出码标记修复。
- 0.3.0 的 Debug/Release 旧哈希与更早版本历史见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md) 第 7 节与第 12 节。
