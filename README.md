# Clash Vergepocket for Android

独立实现的 Android 代理配置客户端，参考 [clash-verge-rev](https://github.com/clash-verge-rev/clash-verge-rev) 的能力模型，使用 **Jetpack Compose** 编写界面、以 [libmihomo-android](https://github.com/oviron/libmihomo-android) 内嵌 **Mihomo（Clash.Meta）** 内核，并通过 Android `VpnService` 接管设备流量。0.2 起还内嵌了 Shizuku 风格的无线调试配对/特权后端与 Nrfr 风格的 SIM 运营商覆盖，用于 TikTok 区域解锁场景，无需再安装 Shizuku 或 Nrfr 独立应用。

> 非官方项目：与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 均没有隶属、赞助或背书关系。请仅将本软件用于合法合规的用途，并遵守你所在地区的法律、网络服务商及平台条款；本项目不提供任何节点、订阅、代理服务或 TikTok 内容。

[![License: GPL-3.0-only](https://img.shields.io/badge/License-GPL--3.0--only-0E7C66.svg)](LICENSE)
![minSdk 26](https://img.shields.io/badge/minSdk-26-0E7C66)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF)

**发布物：** [GitHub Release v0.2.1](https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.2.1) · [源码仓库](https://github.com/Moonlit-Pages/clash-vergepocket-for-android)

> **更名说明**：项目原名 VergePocket，现已更名为 **Clash Vergepocket for Android**，GitHub 仓库同步更名为 [clash-vergepocket-for-android](https://github.com/Moonlit-Pages/clash-vergepocket-for-android)（旧链接由 GitHub 自动重定向）。应用显示名已更新；`applicationId` 与 Kotlin 包名仍保留 `io.github.moonlitpages.vergepocket`（部分内部标识如类名、TUN 设备名也保持不变），因此既有安装可直接覆盖升级。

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
- 自然语言让模型生成或修改完整 Mihomo YAML；模型必须返回严格 JSON：`{"reply":"...","yaml":"..."}`。
- 收到草稿后先做 YAML 语法与字段校验；不通过时显示错误，草稿不可应用，可一键“让模型修复”。
- 校验通过后显示草稿统计与差异，由用户选择：
  - **合并**：以当前配置为底；按名称更新/新增节点和策略组，未提到的现有项保留；规则只追加新条目；顶层字段采用草稿值；适合“添加/修改”类请求。
  - **整份替换**：用草稿完整替换，草稿中缺少的节点/策略组/规则会被删除；需要二次确认；适合删除或重排类请求。
- 草稿记录生成时的配置 SHA-256；如果期间手动修改过配置，应用会被阻止，需要重新生成。合并/替换结果会再次校验。
- 只有点击“应用”才写入文件；应用成功后若 VPN 正在运行，会请求内核热重载配置。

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
- 请求体只发送 `model`、`messages` 与 `stream:false`，不发送 `temperature`、`response_format` 等可选字段，以扩大兼容性；因此不能强制服务端校验 JSON Schema。
- 公网地址必须 HTTPS。只有 `localhost`、回环/私网 IPv4、`.local`、单段内网主机名或 `10.0.2.2` 允许 HTTP。URL 不能带用户名密码、查询参数或片段；因此需要 `?api-version=` 的 Azure OpenAI 风格端点不兼容。
- “测试连接”请求 `{Base URL}/models`，不消耗对话 token，但有些兼容服务未实现 `/models`，测试失败不代表 `/chat/completions` 一定不可用。
- 对话请求包含**当前完整配置 YAML** 和最近对话，所以节点地址、节点凭据、规则也会发送给你配置的模型服务商。不要在配置中放入你不愿交给该服务商的内容；不发送消息时不会调用模型服务。
- 当前配置超过 80,000 字符时会拒绝发送（避免上下文超限和生成被截断）；最近 8 条消息进入上下文。

### 3. 导入 YAML 与订阅

- 通过系统文件选择器导入 `.yaml`/`.yml` 或任意文本文件；也支持从 `http(s)` 订阅 URL 导入并后续刷新。
- 导入前先校验 YAML 语法与字段：
  - 语法错误（含行/列）或字段错误：显示“导入未完成”对话框，**不创建配置，也不覆盖现有配置**。
  - 只有警告（如缺少策略组、没有代理节点）：允许导入，并提示警告数量。
- 订阅读取上限约 1 MB；公网订阅必须 HTTPS（本机/私网允许 HTTP），错误提示不回显带令牌的订阅 URL。
- 订阅 URL 仅保存在应用私有元数据中用于“更新订阅内容”；界面只显示主机名。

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
- **真实边界**：TikTok 还看 IP、账号、语言/时区、定位与风控；CarrierConfig 覆盖不一定被所有 ROM/版本接受，也不保证浏览成功。设备上仍需已安装 TikTok；本应用不包含它。若没有活动 SIM、没有海外出口或 TikTok 未安装，都不能完成“浏览 TikTok”。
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
- Release APK 约 64.3 MiB（67,444,147 字节），Debug 约 77.6 MiB（81,325,199 字节）。体积主要来自 `arm64-v8a`、`armeabi-v7a`、`x86_64` 三种 ABI 的 Mihomo 原生库；内嵌 Shizuku 额外打包了 `x86` 的 `libshizuku.so`/`libadb.so`/`librish.so`，但**仍无 32 位 x86 的 `libclash.so`**，因此 `x86` 设备不能运行内核。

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

5. 导入的 YAML 至少应有一个可用的 `proxies`（或 `proxy-providers`）以及正确的 `proxy-groups`/`rules`。常见订阅可能包含 `proxy-providers`、`rule-providers`、`GEOIP`/`GEOSITE` 等；内核会按配置处理。使用 `GEOIP`/`GEOSITE` 时首次应用可能需要联网下载 Geo 数据库，启动会比平时慢。

6. **TikTok 区域解锁**（可选）：确保已安装 TikTok、设备有活动 SIM 且已连接 Wi-Fi；准备一个具备海外出口的可用节点/订阅，并让当前配置包含 `select` 策略组（默认 `PROXY` 即可）。
   1. 打开“解锁”页，按“步骤 1”完成通知配对（或手动端口/配对码），然后点“启动特权服务”，等待状态为“运行中”、UID 为 2000（Root 启动则为 0）。
   2. 在“步骤 2”读取 SIM 卡，对每张卡选择目标国家码（例如 `US`）和匹配的运营商名（例如 `T-Mobile USA`），点“保存生效”。双卡通常需要分别覆盖；用“还原”撤销。
   3. 在“步骤 3”点“为当前配置添加 TikTok 代理规则”，确认 `VPN 已连接` 且所选策略组的出口在海外。若尚未启动 VPN，回首页授权并启动。
   4. 彻底结束并重新打开 TikTok 验证。完成配对/启动后无需安装 Shizuku 或 Nrfr。完整步骤、无法避免的系统授权与失败边界见 [docs/SHIZUKU_NRFR_INTEGRATION.md](docs/SHIZUKU_NRFR_INTEGRATION.md)。

### 交给内核的运行时变换

原始保存的 YAML **不会被这些变换修改**；启动/热重载时只对运行时副本生效：

- 删除 `tun`、`external-controller*`、`secret`：TUN 文件描述符与控制器由本应用管理，避免出现两个 TUN 或暴露本地控制端口。
- 运行模式采用“设置 → 首页”的模式值；`mode` 字段在把配置设为当前时作为初始值读取一次。
- 运行时强制 `ipv6: false`、`dns.enable: true`、`dns.ipv6: false`，缺失时补 `fake-ip`/`fake-ip-range` 与公共 DNS 列表。
- `allow-lan` 按保存值保留；开启会让局域网设备访问本机混合端口，请自行评估暴露面。

## 密钥与隐私

- **API Key 存储**：Android Keystore 生成不可导出的 AES-256 密钥；使用 AES/GCM/NoPadding 加密，`SharedPreferences` 中只保存随机 IV + 密文。没有明文回退；Keystore 不可用时保存会失败并提示。
- **界面与备份**：API Key 输入使用密码遮罩且从不回显；窗口设置 `FLAG_SECURE`；`allowBackup=false`、`dataExtractionRules` 排除全部数据；不集成任何分析、广告、崩溃上报 SDK。
- **日志**：生产代码不写请求头、请求体、API Key 或订阅 URL。网络错误信息会去掉 API Key、限制长度；订阅错误不回显 URL。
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
| `:app:testDebugUnitTest` | 48 项测试全部通过（校验、编辑、合并、仓库、AI 协议、OpenAI 客户端、URL 策略、错误脱敏，以及 0.2 新增的 6 项 TikTok 规则/标签测试） |
| `:app:assembleDebug` | 成功，产出 `app-debug.apk`（0.2.1-debug，81,325,199 字节，调试证书签名） |
| `:app:assembleRelease` | 成功，产出 `app-release.apk`（0.2.1，67,444,147 字节，本地 RSA-4096 密钥签名，密钥不入库） |
| `apksigner verify` / `aapt2 dump badging` | 签名有效（v2）；versionCode 3、versionName 0.2.1、application label `Clash Vergepocket for Android`；新权限、原生库与清单已检查；Release 中无 debug 的 `PreviewActivity` |
| 内嵌库 composite build | `third_party/shizuku-embed` 的原生 starter/ADB/rish 在四种 ABI 上随宿主构建成功；`<instrumentation>` 位置与 `META-INF/versions/9/OSGI-INF/MANIFEST.MF` 冲突已修复 |
| 内嵌 rish 资源 | Release APK 的 `assets/rish_shizuku.dex` 为 59,720 字节的压缩 release dex；即使 Debug/Release 在同一次 Gradle 调用中构建，顺序也被固定为 Debug → Release |

可复现的验收步骤、测试到功能的映射，以及**尚未在真机/模拟器上验证**的项目，见 [docs/ACCEPTANCE.md](docs/ACCEPTANCE.md)。在真机上首次使用前，请重点确认：VPN 授权与 TUN 建立、内核 AAR 加载、AI 服务商实际响应、订阅下载、系统对特殊用途前台服务的限制，以及 0.2 新增的无线调试配对、特权后端启动、SIM 覆盖与 TikTok 实际加载（这些均未在本环境设备验证）。

本环境也尝试过 Android Emulator：WHPX 可用，但 QEMU 启动后停滞、ADB 一直 offline，重启后直接退出，因此未获得任何模拟器运行结果；验收文档记录了失败细节。

## 已知限制与未验证项

- **不是 Clash Verge Rev 的完整移植**：没有 WebDAV/云备份、订阅增强脚本（JavaScript）、Merge 链、内核自动更新、托盘、全局热键、连接/日志页面、DNS 可视化编辑器、规则集/代理提供商的专门界面、QR 扫描导入、UWP/Tailscale、按应用分流、TUN 栈切换、远程控制面板、多用户/服务模式、PC 端的自动更新和系统代理设置。
- **Android 无法设置全局 HTTP 代理**：不修改系统设置里的代理；使用 VPN 或手动使用本机 `mixed-port`。用户不授权 VPN 时，其他应用不会被代理。
- **VPN 为 IPv4 固定实现**：仅添加 IPv4 地址/路由；运行时会关闭 IPv6 并强制启用 DNS；MTU 固定 1500、栈固定 `system`。这与 Clash Vergepocket for Android 保存的 YAML 无关，但会改变实际运行行为。
- **策略组选择的生命周期**：每次重新启动 VPN 使用内核默认选择；切换配置或重启后不会恢复上次手动选择。修改配置触发的热重载会尝试带上当前 `now` 选择，但无法保证全部策略组都保留。
- **Geodata**：AAR 不内置 GeoIP/GeoSite 文件；首次使用 `GEOIP`/`GEOSITE` 规则需要联网下载并由内核验证。下载源或网络不可用时相关规则可能失败。
- **校验器不是完整的 Mihomo Schema**：覆盖常见字段、引用、循环与规则格式，但未知类型/新字段会给出警告并交给内核作最终校验；极少数合法的 provider/规则变体可能被提示或保守拒绝（可用 YAML 源码或反馈修正）。
- **对话兼容性**：需要服务支持 OpenAI Chat Completions；模型不遵守 JSON 协议、输出被截断或内容策略拒绝时只能提示重试。未对任何真实模型服务发起付费调用，因此真实服务商响应格式的差异未在本环境实测。上下文上限为 80,000 字符，过大配置（如数千节点订阅）不适合直接对话。
- **APK 体积与 ABI**：Release 约 64.3 MiB / Debug 约 77.6 MiB；原生内核只支持 `arm64-v8a`、`armeabi-v7a`、`x86_64`，不支持 32 位 x86（内嵌 Shizuku 的 `x86` 原生库不能弥补内核缺失）；minSdk 26。
- **签名与分发**：release 由本地自签名密钥签名，未上架应用商店；`specialUse` 前台服务类型可能不符合某些应用商店政策。安装时系统可能提示“未知来源”。
- **后台与开机自启**：前台服务受系统省电策略、厂商后台限制影响；开机广播启动 VPN 是 best-effort，可能被 Android 15+ 或 OEM 策略阻止；本环境未在真机上验证这些场景。
- **不包含应用内更新**：内核版本、应用版本都需要重新构建/安装；订阅手动刷新，没有定时同步。
- **界面语言**：目前 UI 文案为简体中文，没有完整英文/多语言资源。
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
├─ region/      内嵌后端控制、TikTok 规则、SIM/运营商数据模型，以及移植自 Nrfr 的 carrier/ 兼容层
├─ ui/          Compose 主题、组件、MainViewModel
│  └─ screens/  首页、配置列表、配置详情、YAML 编辑器、对话、策略、区域解锁、设置
├─ MainActivity.kt
└─ VergePocketApp.kt
app/src/test/    JVM 单元测试（48 项）
third_party/     vendored shizuku-embed（含 Shizuku-API）与 Nrfr 归属/许可证
docs/            架构与验收文档
```

模块边界、关键取舍与实现里程碑见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)。

## 许可证

本项目以 **GPL-3.0-only** 发布，见 [LICENSE](LICENSE)。内嵌的 `libmihomo-android` 与 Mihomo 内核同为 GPL-3.0；`shizuku-embed`（Apache-2.0，基于 RikkaApps/Shizuku）与移植的 Nrfr 代码（Apache-2.0）也保留归属；AndroidX、Compose、OkHttp、SnakeYAML、Kotlin 等第三方组件来源与许可证汇总见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 发布物校验

- Release APK：`clash-vergepocket-for-android-0.2.1-release.apk`，67,444,147 字节（0.2.0 的 67,443,619 字节与 0.1.0 的 155,926,871 字节版本仍保留在旧 Release）。
- SHA-256：`096b9a2e2514cafc50022d1b0b38b6edc8b0600a61312ceac86fad2c5a4f29d3`（也见 [release/SHA256SUMS](release/SHA256SUMS)）。
- 签名证书 SHA-256：`1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`（自签名 RSA-4096，非应用商店签名；证书 DN 仍为 `CN=VergePocket`，未重新签发）。
- APK 使用 APK Signature Scheme v2；`apksigner verify` 通过。minSdk 26 不要求 v1 签名。
- 0.2.1 的 Debug APK（非发布附件）：81,325,199 字节，SHA-256 `03805a40c34600eaabc57fa82637c611db8687f780a47b2d63be18d071cad644`。它与 Release 使用相同 applicationId，不能相互覆盖安装。
- 0.2.1 是更名与构建修正版本：应用显示名、关于页、VPN 通知/会话名、区域解锁文案与 AI 系统提示更新为新名称；无功能性变更。同时修复了同一 Gradle 调用构建 Debug/Release 时 Release 误含 debug `rish_shizuku.dex` 的构建顺序问题。
