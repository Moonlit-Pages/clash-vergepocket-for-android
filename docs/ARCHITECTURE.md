# 架构与取舍

本文先对齐参考项目 `clash-verge-rev`，再说明 Android 端实现范围、替代方案与代价，最后记录技术选型、模块边界和里程碑。参考项目分析基于其 `2.6.1` 源码（`src-tauri/src`、`src`、`package.json`），只借鉴能力模型，没有复制其代码或素材。

## 1. 参考项目的能力模型

Clash Verge Rev 是 Tauri（Rust 后端 + React/TypeScript 界面）的桌面代理客户端。从其源码结构可归纳出以下核心能力：

| 能力 | 参考项目中的位置（源码目录） | 说明 |
| --- | --- | --- |
| Mihomo 内核与运行时管理 | `src-tauri/src/core/manager`、`src-tauri/src/core/service.rs`、`src-tauri/src/feat/clash.rs` | 启动/停止 Mihomo 进程；部分平台通过系统服务以更高权限运行；内核升级、健康检查、运行状态与日志 |
| 配置模型与 Profiles | `src-tauri/src/config/profiles.rs`、`config/prfitem.rs`、`feat/profile.rs`、`feat/config.rs` | 本地/远程 profile；YAML 原件、Merge 合并脚本、JavaScript 增强脚本、覆盖项；导入、更新、切换、备份 |
| 订阅与远程配置 | `src-tauri/src/feat/subscription.rs`、`cmd/profile.rs`、`cmd/save_profile.rs` | 订阅 URL 拉取、用户信息解析、自动更新、导入（文件、URL、二维码等） |
| 规则、策略组与内核 API | `src-tauri/src/cmd/clash.rs`、`cmd/proxy.rs`、`feat/proxy.rs`、`feat/proxy_view.rs` | 通过外部控制接口或 IPC 查询代理/策略组、测延迟、切换节点、切换模式 |
| 代理模式 | `cmd/clash.rs` / 运行管理代码 | `rule`、`global`、`direct` 模式切换 |
| 系统代理与 TUN | `src-tauri/src/core/sysopt.rs`、`feat/tun.rs`、`cmd/system.rs` | 设置桌面系统代理、PAC 等；通过服务/高权限创建 TUN |
| 后台与桌面集成 | `core/autostart.rs`、`core/hotkey.rs`、`core/tray`、`core/notify`、`core/lightweight.rs` | 开机自启、全局热键、托盘、通知、轻量模式 |
| 其他长期能力 | `core/updater.rs`、`feat/core_upgrade.rs`、`feat/backup.rs`、`cmd/webdav.rs`、`core/win_uwp.rs`、`enhance/proxy_chain.rs`、`enhance/tailscale.rs` | 应用/内核自动更新、WebDAV 备份、Windows UWP 回环、代理链、Tailscale 等 |
| 界面层 | `src/pages`、`src/components`、`src/services`、`src/store` | 配置/订阅/代理/规则/日志/设置等页面；Monaco 编辑器、虚拟列表、拖拽等 |

Android 上需要实现的“功能类似”子集（也是本次实际交付范围）：

1. 内嵌代理内核，能够加载并运行 Clash/Mihomo 配置。
2. 配置的创建、查看、重命名、删除、设置为当前、订阅刷新与本地历史备份。
3. 三种配置入口：结构化手动编辑、YAML 文件（及 URL 订阅）导入、OpenAI 兼容的对话式生成/修改。
4. 策略组、规则与节点的完整基本编辑能力；YAML 源码编辑作为兜底。
5. `rule/global/direct` 运行时切换；`select` 策略组运行时切换。
6. 在 Android 权限模型下接管流量（`VpnService`）、前台常驻通知、启停、热重载与可选开机自启。
7. 密钥安全存储、隐私边界、公开仓库无敏感信息。

## 2. PC 能力无法直接照搬之处、替代方案与代价

| PC 能力 | 为什么不能直接照搬 | Android 替代方案 | 代价 / 边界 |
| --- | --- | --- | --- |
| 系统 HTTP/HTTPS 代理设置 | Android 没有面向普通第三方应用的全局系统代理 API；`Settings.Global.HTTP_PROXY` 需特权/系统应用，且只覆盖部分 HTTP 客户端 | `VpnService` + Mihomo TUN 接管 IP 流量；同时内核仍提供本机 `mixed-port` 供手工设置（需用户自行在支持的 WiFi 设置里填写） | 必须获得用户 VPN 授权；占用系统 VPN 槽；仅 IPv4；不能按桌面方式设置 PAC；部分 App 可绕过 VPN（如自行使用网络代理） |
| 通过高权限系统服务运行内核 | Android 没有 Windows 服务 / macOS launchd 的等价模型；特权进程需要 root，不适合普通 APK | 应用进程内的 Go 共享库（JNI）；前台 `specialUse` 服务提供生命周期与通知 | 内核与应用同进程，核心崩溃会影响应用；杀进程后由系统/用户重启；不能提权创建非 VPN TUN；`specialUse` 需在清单与政策中说明，部分商店可能限制 |
| TUN 栈与路由细粒度配置 | `VpnService.Builder` 只允许应用添加地址、路由、DNS、允许/禁止应用；不是完整桌面的 TUN 驱动 | 固定 IPv4 地址 `172.19.0.1/30`、默认路由、MTU 1500、Mihomo `system` 栈；排除本应用避免回环 | 不暴露栈/MTU/IPv6 选项；无按应用分流 UI；IPv6 被关闭；全局路由可能影响所有应用 |
| Mihomo Merge / Script 增强链 | 重实现 JS 运行时、脚本沙箱和链式合并成本高；脚本可执行任意逻辑，增加攻击面 | 每份配置直接保存最终 YAML；导入原始 YAML；对话草稿支持“按名称合并 / 整份替换”，替代最常见的附加/修改需求；应用内前缀不执行脚本 | 不执行 JavaScript；没有多级 merge/script 组合；无法自动跟随上游订阅的增强模板；对话合并是确定性按名称 upsert，不表达任意脚本变换 |
| 完整的内核外部升级 | AAR 把 Go 内核和 JNI 一起编译、签名；运行时换库需要额外的下载、校验与加载机制，且 ABI 版本必须严格匹配 | 固定 `libmihomo-android v0.3.23`（mihomo v1.19.36）；升级通过重新构建 APK，并用官方 SHA-256 校验新 AAR | 不能热更新内核；安全修复需发新版本；APK 较大 |
| Monaco 级别的 YAML 编辑器与拖拽仪表盘 | Compose 没有内嵌桌面级 Monaco；移动端屏幕与交互模型不同 | 等宽字体源码编辑 + 实时校验面板；节点/规则移动按钮；表单化编辑主要字段 | 无语法高亮、补全、折叠与多光标；长规则链只能源码修改与上下移动，无拖拽 |
| 系统托盘、全局热键、窗口管理 | Android 没有桌面托盘和系统级全局热键 | 前台服务通知与“停止”动作；首页作为主入口；策略切换在应用内完成 | 不能从任意界面一键呼出；通知权限/状态栏可见性受系统控制 |
| 自动启动与后台保活（PC 服务） | Android 8+ 限制后台启动；Android 12+ 限制从后台启动前台服务；厂商还有额外的省电/自启策略 | 可选 `BOOT_COMPLETED` 接收器，仅当已授予 VPN 且开关开启时尝试启动前台服务 | “best effort”，在 Android 15+/OEM 上可能被拒绝；用户需要在系统设置中允许后台/通知；连接可能被系统断开 |
| Windows UWP 回环、Tailscale、服务模式、轻量模式、系统 PAC | 平台特有或依赖桌面网络栈 | 未实现；将流量统一交给 VPN；`allow-lan` 保留用于局域网共享本机混合端口 | 功能缺口明确列出；无法访问本机回环 UWP；无 Tailscale 集成与系统代理旁路策略 |
| WebDAV/云备份、订阅增强、内核管理页面、连接/日志页面 | 需要额外账户、同步冲突处理与更大 UI 范围 | 本地历史备份（每份配置最近 10 份）；订阅 URL 手动刷新；不提供 WebDAV 与连接日志页面 | 换机不同步；无定时订阅更新；排障依赖系统日志/外部工具；对话和配置不会自动上云 |
| 二维码导入、分享导入、外部控制 | 桌面端导入源更丰富 | 交付版本只做系统文件选择器与 URL 订阅；未做 QR/外部分享入口 | 需手动保存文件或复制 URL；不支持 `clash://` scheme |

一句话总结：**Android 端保留“配置模型 + Mihomo 内核 + 策略/规则 + 模式切换”的核心，系统代理与桌面服务分别被 VPN 与前台服务替代，桌面增强生态不做假实现，而是在文档和 UI 中明确边界。**

## 3. 技术选型

### 3.1 代理内核

**选择：`libmihomo-android v0.3.23`（mihomo v1.19.36）的签名 AAR，通过 Kotlin 门面 `io.github.oviron.libmihomo.Clash` 调用。**

- 官方 release 资产 `libmihomo-android-v0.3.23.aar`，SHA-256 `a143c177c5199f601b59a8c5e2dc11072d2d1d53ec1b625f1c43522865ff6294`。该 AAR 说明要求宿主使用 AGP 8.5.1+ 且原生库按 16 KB page alignment 构建；0.2 起宿主 AGP 为 8.11.1，以与内嵌 Shizuku 库的 composite build 对齐。
- AAR 提供 `Clash.load`、`quickSetup`、`startTUN`、`stopTun`、`invokeAction`、`getTraffic` 等接口，覆盖配置装载、TUN、策略切换、模式更新、流量统计；本应用的 `MihomoEngine` 负责串行化调用和错误转换。
- **为什么不 fork ClashMetaForAndroid**：它的 core/service 模块与 AAR 依赖较重，自带 R8/多进程/KAIDL/Room 结构与完整 UI。直接以它为壳无法满足“自行定义配置能力 + 对话式配置”的产品目标，且会继承大量不必要模块。我们只复用其上游验证过的原生内核路径。
- **为什么不从零用 Kotlin 实现代理协议**：Shadowsocks/VMess/VLESS/Reality/Hysteria/TUIC/WireGuard、嗅探、规则集、TUN 协议栈等规模远超一次应用开发；重造会带来巨大安全与兼容性风险。
- **为什么不使用 Go 源码在仓库内重编译**：会增加 NDK/CMake/Go/gomobile 的构建链路和更大的可复现性成本；预编译 AAR 的来源、版本、校验和与 GPL 义务已固定并公开。后续如需安全更新，应重新验证上游 release 并更新 AAR 与记录。
- **代价**：没有内核热更新；APK 包含 3 ABI 的原生库与 Shizuku starter，体积显著增加；不支持 32 位 x86 内核；依赖上游 AAR 的 API 稳定性（当前 bridge ABI 4，`MihomoEngine` 启动时检查）。

### 3.2 UI 与状态管理

**选择：Kotlin 2.2.10 + Jetpack Compose（BOM 2025.06.01）+ Material 3，单 Activity + Navigation Compose，`AndroidViewModel` + `StateFlow`。**

- 声明式 UI 适合快速构建表单、列表、弹窗和动态状态；Material 3 让手机端的触控、字体、深色模式开箱可用。
- 全部界面状态集中在 `MainViewModel`/`UiState`，仓库负责持久化；需要等待的网络/文件操作都在 `Dispatchers.IO`，UI 通过 Busy/回调更新。
- 不引入 Hilt/Koin：依赖图很小（一个 `AppContainer` + 一个 ViewModel），减少构建复杂度与反射/注解处理。
- **取舍**：单 ViewModel 在功能继续膨胀后会变大；如果扩展到连接表、日志、规则集 provider 等，应拆分为 feature ViewModel。Compose 在复杂 YAML 编辑器的光标/大文本性能上不及 Monaco，因此 UI 用表单编辑 + 源码编辑兜底，并限制 YAML 1 MB。

### 3.3 配置与存储

**选择：SnakeYAML 2.4（`SafeConstructor`）解析为有序 `LinkedHashMap`，以“每配置一个 YAML 文件 + profiles.json 索引”存于应用私有目录；`DataStore Preferences` 存非敏感设置；Keystore AES-GCM 存 API key；对话记录每配置一个 JSON 文件。**

- **为什么用通用 Map 而不是固定数据类**：Clash/Mihomo 字段极多且持续演进，固定模型会丢失未知字段。`ClashConfig` 只把 `proxies`、`proxy-groups`、`rules` 当作编辑入口，其他字段与节点专有字段原样保留、随 YAML 往返。
- **为什么不用 Room**：主要读写单位是整份配置文档与对话记录；需要跨文件复制/备份/YAML 原文。文件方案直接、可审计、易迁移；代价是没有跨配置事务、结构化查询和 schema 迁移，索引损坏时通过 `.corrupt-*` 保留现场。
- **Safe YAML**：禁用任意 Java 类型、重复键检查、别名数量 50、嵌套深度 50、总字符 1,000,000。原始输入大小限制同样作用于导入/订阅/编辑器。
- **写入策略**：同目录临时文件 + 原子重命名（不支持时退回普通替换），并在覆盖前保存最近 10 份历史。
- **不备份**：`allowBackup=false` 与 `dataExtractionRules` 排除全部域，避免 Keystore 密文、订阅令牌与节点凭据进入云备份/设备迁移。
- **密钥**：API key 与配置分开，Keystore 密钥不可导出；`SharedPreferences` 只保存 IV+ciphertext。这样即使 `profiles.json`/YAML 被导出，也不包含 API key。

### 3.4 后台与 VPN 生命周期

**选择：单个 `VergeVpnService : VpnService`，`specialUse` 前台服务；`START_NOT_STICKY`；`MihomoEngine` 与其同进程；配置热重载通过 `setupConfig` action 完成。**

- `onStartCommand(ACTION_START)`：前台通知 → 读取当前配置并校验 → 写运行时副本 → `quickSetup` → `Builder.establish()` → `Clash.startTUN(fd, callback)` → 标记 `Running`。任何一步失败都会停止 TUN、移除通知、呈现可读错误。
- TUN 使用 IPv4 地址 `172.19.0.1/30`、`0.0.0.0/0` 路由、DNS `1.1.1.1`/`1.0.0.1`、MTU 1500、Mihomo `system` 栈；本应用包被排除在 VPN 之外，避免自己的接口/模型请求回环；内核出站 socket 通过 `VpnService.protect(fd)` 回调保护。
- `ACTION_STOP`/`onRevoke`/`onDestroy` 都停止 TUN 并清理状态；`START_NOT_STICKY` 避免被系统以 null intent 重启后误连；开机场景由可选 `BootReceiver` 在 `BOOT_COMPLETED` 下显式启动。
- `ACTION_RELOAD` 用于编辑当前配置后：不重建 VPN，调用 `setupConfig` 重新应用，并尝试把当前 `now` 选择作为 `selected-map` 传回。若应用失败，保持上一份已生效配置并提示，不会拆掉正在工作的 TUN。
- 运行时覆盖（`RuntimeConfigBuilder`）：移除 `tun` 与 `external-controller*`/`secret`；设置 mode、关闭 IPv6；补齐/强制 DNS。**保存的 YAML 不变**。
- **取舍**：内嵌进程没有服务崩溃隔离；前台服务比后台 Service 更耗电；固定 IPv4 换取实现可验证；`specialUse` 在部分应用商店需要额外说明，不适合直接上架，这也是它不同于桌面服务的定位。

### 3.5 对话式配置

**选择：OpenAI Chat Completions 兼容客户端（OkHttp 4.12）+ 严格 JSON 协议 + 应用端校验 + 用户确认 + 确定性合并。**

- 请求：`POST {Base URL}/chat/completions`，仅发送 `model`、`messages`、`stream=false`；Authorization 头只存于请求对象。
- 模型输出协议：`{"reply":"...","yaml":"<完整 YAML 或 null>"}`。模型看到系统规则、当前配置（作为数据而非指令）与最近 8 条非错误消息。
- **三层校验**：
  1. 解析 YAML（SafeConstructor、重复键、大小/深度/别名限制）；
  2. 应用层字段校验（顶层类型、节点必填字段、策略组引用/循环、规则格式与目标等）；
  3. 应用后再次校验“合并/替换结果”，然后写入；运行中的内核在热重载时仍会做最终校验。
- **草稿并发控制**：每个草稿记录生成时当前 YAML 的 SHA-256；应用前若当前文件 hash 不同，拒绝应用并提示重新生成。对话请求进行中通过每 profile 的 pending 集合避免双击发送。
- **合并算法**（`ConfigMerger`）：
  - 合并模式：文件顶层非 `proxies/proxy-groups/rules` 字段按草稿值覆盖；代理节点和策略组按 `name` upsert，未提及的保留；规则仅追加草稿中当前不存在的新字符串；确保手动添加的项不因模型漏写而消失。
  - 替换模式：直接使用草稿全量 YAML；删除/重排以此表达；必须二次确认，且同样校验。
- **安全策略**：公网必须 HTTPS；本机/私网/单段主机名允许 HTTP；拒绝 userinfo、query、fragment。错误信息限制长度并脱敏 key；不安装日志拦截器。API key 永不进入提示词、YAML、对话记录或错误消息。

### 3.6 模块边界

| 模块 | 位置 | 责任 |
| --- | --- | --- |
| 配置核心 | `core/` | `YamlCodec`（安全解析/输出）、`ClashConfig`（往返与结构化 CRUD）、`ConfigValidator`（语法后字段校验）、`ConfigMerger`（合并与摘要）、`ConfigRepository`（文件、版本备份、对话持久化）、`OpenAiClient`/`AiProtocol`（网络与协议，纯 Kotlin 可测） |
| 密钥与设置 | `data/` | `SecretStore`（Android Keystore AES-GCM）、`SettingsStore`（DataStore） |
| 区域解锁 | `region/` | 内嵌 Shizuku 后端控制/配对（`RegionViewModel`）、TikTok 规则；`carrier/` 为移植自 Nrfr 的 CarrierConfig 覆盖/还原、Hidden API、兼容回退；`data/`/`model/` 为国家、运营商与 SIM 模型 |
| 引擎 | `engine/MihomoEngine.kt` | AAR 加载、桥接 ABI 检查、mutex 串行化、quickSetup/reload、updateConfig/changeProxy/getProxies、TUN 与流量 |
| VPN | `vpn/` | `VergeVpnService`（TUN/前台通知/生命周期）、`BootReceiver`、`VpnRuntime` 状态 |
| 状态与 UI | `ui/` | `MainViewModel` 编排用例；Compose 页面与组件；不直接调用 JNI |
| 入口 | `MainActivity`、`VergePocketApp` | 路由、VPN 授权 ActivityResult、FLAG_SECURE、依赖容器 |
| 内嵌特权组件（vendored） | `third_party/shizuku-embed/` | Shizuku 管理器、ADB 配对客户端、原生 starter、shell/root 后端、宿主 UID 桥；提供标准 Shizuku 客户端 API |

依赖方向：`ui → (core, data, engine, vpn, region)`；`vpn → (core, engine)`；`region → (core, 内嵌 Shizuku/标准 API, 移植的 CarrierConfig 兼容层)`；`core` 不依赖 Android UI/VPN；`data` 只被 ViewModel 与服务使用。JVM 测试覆盖 `core` 与 TikTok 规则的纯逻辑；Android/特权/配对相关部分需要真机验证。

## 4. 里程碑与状态

| 里程碑 | 内容 | 状态 |
| --- | --- | --- |
| M0 | 工具链、AAR 许可与校验、参考项目梳理 | 已完成（本环境 JDK/SDK/Gradle 安装） |
| M1 | `YamlCodec`、`ClashConfig`、`ConfigValidator`、`ConfigMerger`、`ConfigRepository` 与测试 | 已完成 |
| M2 | `OpenAiClient`、`AiProtocol`、密钥存储与脱敏测试 | 已完成（真实服务商调用未验证） |
| M3 | Compose 页面与 ViewModel | 已完成并通过编译（设备 UI 实测见验收文档） |
| M4 | MihomoEngine、VpnService、通知、热重载、策略切换 | 已实现并通过编译；设备层行为待模拟器/真机实测 |
| M5 | 单测、Debug/Release 构建、APK/密钥扫描、README/发布 | 完成（0.1.0） |
| M6 | 能力调研后把 shizuku-embed（配对/后端）与 Nrfr CarrierConfig 逻辑内嵌；区域解锁 UI；TikTok 规则联动；工具链升级 | 0.2.0 实现与文档完成；设备级运行未验证，详见 `docs/SHIZUKU_NRFR_INTEGRATION.md` |

## 4.1 0.2 区域解锁集成摘要

0.2 新增了“解锁”页，目标是在不额外安装 Shizuku/Nrfr 应用的前提下，用内嵌特权后端覆盖 SIM 运营商配置，并让 TikTok 流量走现有 VPN：

- **权限边界**：内嵌能力不能自行获得 ADB/root；用户必须在系统“开发者选项 → 无线调试”完成配对（Android 11+），或使用 Root 启动/电脑 ADB。详见专门文档。
- **内嵌方式**：`includeBuild("third_party/shizuku-embed")`；固定的源码 fork 提供管理、配对、启动器、后端和标准客户端 API；host 仅增加一个很小的 manager-UID 授权补丁（见 MODIFICATIONS）。
- **CarrierConfig**：`region/carrier` 保留 Nrfr 的直接 `ICarrierConfigLoader.overrideConfig` → 代理 shell 身份 → 自指向 instrumentation 的回退顺序，以及 OEM SPN 同步逻辑；失败会返回错误。
- **进程模型**：主进程（UI、Mihomo、VPN、标准 Shizuku 客户端）+ `:shizuku`（内嵌管理器）+ `<host>_shizuku_server`（shell/root 后端）。
- **工具链**：JDK 21、AGP 8.11.1、compileSdk 36、build-tools 36.0.0、NDK 29.0.13113456、CMake 3.31.6；`ANDROID_HOME` 必须对 composite build 可见；`jniLibs.useLegacyPackaging=true` 以允许 starter 作为可执行文件运行。
- **更完整的权限/时序/用户流程/风险/验收条件**：见 `docs/SHIZUKU_NRFR_INTEGRATION.md`。

## 5. 尚未覆盖的演进方向

- 按应用分流（`Builder.addDisallowedApplication` 列表 + 应用选择 UI）。
- 连接与日志页面（可通过 `getConnections`/`subscribeConnections` 与 log actions 扩展）。
- 规则集/代理 provider 可视化管理与更新。
- 定时订阅刷新（WorkManager）与 WebDAV/加密备份。
- 多语言、无障碍/大字体专项测试、平板布局。
- 上游内核升级流程、AAB/ABI split 减小体积、baseline profile 与性能。
- 更细的字段校验（例如按类型校验 TLS/Reality/WireGuard 字段、IP/CIDR 规范化）与对最新 Mihomo schema 的跟进。
- 端到端 UI 测试（Compose + emulator/Robolectric）和真实服务商的契约测试。
