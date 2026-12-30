# Shizuku 与 Nrfr 能力集成说明

本文回答四个问题：两个参考仓库各自提供什么、哪些能力可以真正内嵌、哪些仍必须由 Android 系统/用户授权、以及把它们组合起来后“安装 Clash Vergepocket for Android 即可通过 VPN 浏览 TikTok”到底能走到哪一步。代码实现与验证状态见文末。

## 0. 结论先行

1. **可以不额外安装 Shizuku 或 Nrfr 应用。** Clash Vergepocket for Android 内嵌了社区分支 `702fbtngus/shizuku-embed`（基于 RikkaApps/Shizuku，Apache-2.0）的无线调试配对、原生 starter、特权后端和宿主桥接，并移植了 Nrfr 的 CarrierConfig 覆盖/还原逻辑。配对与后端启动都在 Clash Vergepocket for Android 内部完成。
2. **但不能绕过 Android 的授权模型。** 用户必须自己开启“开发者选项 → 无线调试”，并在系统配对弹窗/Clash Vergepocket for Android 通知中完成一次六位配对码确认（或对已 root 设备授权 Root 启动）。普通应用无法自己获得 ADB shell UID 2000 权限；这是系统安全边界，不是工程实现缺口。Android 11 以下未 root 设备仍需电脑 ADB，无法完全在手机内完成。
3. **TikTok 可用性不是代码能保证的。** Nrfr 覆盖的是系统 CarrierConfig 中的 SIM 国家码/运营商显示字段，不修改实体 SIM；TikTok 还会检查网络出口 IP、账号/内容区域、语言/时区/定位、设备指纹与服务端风控。VPN 提供海外出口、CarrierConfig 改变 SIM 区域识别，两者结合只覆盖其中一部分条件。本环境没有真实设备、SIM、TikTok 或可用代理节点，**端到端 TikTok 浏览未验证**，不能宣称已验证成功。
4. **TikTok 本身必须存在。** “只安装 Clash Vergepocket for Android” 是指不再需要额外安装 Shizuku、Nrfr 这类辅助工具；要“浏览 TikTok”，设备上仍需有 TikTok 客户端（或使用其网页版，未验证）。Clash Vergepocket for Android 不打包、不下载、不分发 TikTok，也不规避其区域内容合规要求。

## 1. 参考仓库：Shizuku

分析基于 `RikkaApps/Shizuku` 主分支 `b844bc491f1790c72328e1a8e5b2349f8978f0ea`（2025-06-18）及 `shizuku-embed` 固定提交 `8f96f3fca576d60e12cdbe63fb65b0da873dd45b`（2026-11-12，上游 API 子模块 `a27f6e4151ba7b39965ca47edb2bf0aeed7102e5`）。

### 1.1 核心功能

Shizuku 不是代理或“免 Root 万能钥匙”，而是一个**特权 Binder 中介**：

- 以 ADB shell（UID 2000）或 root（UID 0）身份运行一个 Java 服务进程 `shizuku_server`。
- 把系统服务 Binder 经该服务转发，使获得授权的普通应用可以调用自身权限不足的系统 API（通过 `ShizukuBinderWrapper`/`Shizuku.transactRemote` 或 user service）。
- 提供应用权限管理：客户端必须在自己的清单中声明 API 权限、在运行中收到服务 Binder，并由用户授予 `API_V23`。
- 提供 ADB 配对/连接/启动管理界面和（社区分支中的）无线调试配对通知、自动恢复、TCP 监听、Watchdog 等辅助能力。

### 1.2 运行前提、权限来源与版本/形态

| 项目 | 上游 Shizuku / 本集成实际前提 |
| --- | --- |
| 权限来源 | 非 root：电脑或 Android 11+ 设备自身的 ADB（无线调试）；root：Magisk/KernelSU 等弹出 `su` 授权；另有 Sui（Magisk 模块）路线 |
| 是否必须 ADB | 非 root 必须经 ADB：Android 11+ 可本机无线调试配对/启动；Android 11 以下通常需要电脑；root 启动不需要 ADB |
| 是否必须 root | 否（ADB shell 通常足够修改 CarrierConfig）；root 只是可选更高权限路径 |
| 上游支持 | Android 6.0+；本集成实际 `minSdk 26`，无线调试配对要求 API 30+ |
| 应用形态 | 上游是独立 manager APK + 可选 Sui；API 是库。`shizuku-embed` 把 manager/server/starter 作为 Android library 嵌入宿主，不要求安装官方 manager |
| 关键系统接口 | 通过 Binder 代理调用 `IActivityManager`、`IPackageManager`、`ICarrierConfigLoader` 等；`libshizuku.so` 以 `app_process` 启动服务；`ShizukuProvider` 经 ContentProvider 接收 Binder |
| 已知限制 | ADB 权限集合随 Android 版本变化；Android 9+ hidden API 限制（依赖 HiddenApiBypass）；Android 8.0 上 ADB 缺少 `registerUidObserver`；厂商可改变后台/无线调试行为 |

### 1.3 无法直接照搬 / 无法由应用授予的部分

- **“获得 ADB/root 权限”这个动作本身**：必须由系统设置、用户配对码或 Root 管理器授权。Clash Vergepocket for Android 只能把实现和引导放进自己的 APK，不能替用户开启开发者选项，也不能静默配对。
- **上游 manager 的完整品牌/商店分发形态**：Apache-2.0 明确禁止把 `Shizuku` 用作应用名、使用官方 applicationId、声明 `moe.shizuku.manager.permission.*` 权限或使用其启动图标（除非展示 Shizuku 本身）。`shizuku-embed` 用宿主自己的 applicationId、权限和图标，满足这些条款；本集成保留其归属文件与许可证。
- **跨应用权限生态**：Clash Vergepocket for Android 不是另一个“通用 Shizuku 平台”，没有向第三方 App 提供授权/调用接口；只有宿主 UID 能访问内嵌管理 Provider。

## 2. 参考仓库：Nrfr

分析基于 `lmh-codes/Nrfr` 提交 `16f2236b74ce597afcf80c68e7fcaf967c6eb373`（2026-10-05），Apache-2.0，衍生自 `Ackites/Nrfr`。

### 2.1 核心功能

- 单 APK 的 SIM 运营商配置覆盖 UI；**本身不包含 Shizuku 后端**，安装说明要求另外安装并启动 Shizuku（上游 README 指向 Shizuku 项目）。
- 同时列出 SIM1/SIM2 当前覆盖状态，并支持分别保存/恢复国家码与运营商名。
- 面向 Android 16/17（`compileSdk 36`、`targetSdk 35`、`minSdk 26`）。
- 主要用途之一：把中国 SIM 的国家码/运营商覆盖为 TikTok 支持的地区（README 的 TikTok 案例），以缓解“SIM 区域不支持/网络错误”。
- 重启后按保存的配置重新写入；应用内在线更新（与本次目标无关，未移植）。

### 2.2 关键实现与前提

| 方面 | Nrfr 的做法 |
| --- | --- |
| 权限来源 | 依赖已运行的 Shizuku（shell 或 root）；通过 `Shizuku.checkSelfPermission()` 判断可用性 |
| 修改对象 | `CarrierConfigManager.overrideConfig(subId, PersistableBundle, persistent=false)`，经 `ShizukuBinderWrapper` 包装 `ICarrierConfigLoader`；或调用 `CarrierConfigManager.overrideConfig` 的隐藏方法 |
| 覆盖字段 | `KEY_SIM_COUNTRY_ISO_OVERRIDE_STRING`（两字母国家码）；`KEY_CARRIER_NAME_OVERRIDE_BOOL`、`KEY_CARRIER_NAME_STRING`、`KEY_FORCE_HOME_NETWORK_BOOL`（运营商显示名） |
| 回退路径 | 直接调用被 shell 拒绝时，使用 `startDelegateShellPermissionIdentity` 在主进程代理 shell 身份；仍失败则用 `startInstrumentation` 启动自指向的 `PrivilegedCarrierConfigInstrumentation`（带隐藏 API 豁免 flag） |
| 兼容处理 | `SubscriptionHiddenApi` 在覆盖/还原后通过 ITelephony、`TelephonyManager.setOperatorBrandOverride`、OPPO 扩展接口与重试同步 SPN/状态栏显示；`parseDumpsysCarrierConfig` 和 `dumpsys isub` 解析回读结果 |
| 系统前提 | 有效 SIM（subId）；Android 10+ 的 shell 通常可调用 `ICarrierConfigLoader.overrideConfig`，Android 16/17 部分 ROM 进一步限制；OPPO/OnePlus 额外路径未必可用 |
| 不改的东西 | 不修改 SIM 卡、EF 文件、MCC/MNC 本身；应用被卸载、系统重启、系统重建配置或换卡后覆盖可能丢失；不是通用的“改机工具” |

### 2.3 需要在 Clash Vergepocket for Android 中实现的部分

1. 把 Shizuku 的配对、启动、特权后端和 Binder 桥真正内嵌（否则用户仍需安装 Shizuku）。
2. 移植 SIM 读取、CarrierConfig 覆盖/恢复、兼容回退和回读校验。
3. 用 Clash Vergepocket for Android 自己的设计语言重做 UI/引导（不复制 Nrfr 的图标与界面），并与 VPN/配置能力衔接。
4. 持久化覆盖结果，在可用的特权后端恢复后尝试回写（Nrfr 的 `ensureClearedAfterReboot` 逻辑随 `getSimCards` 保留）。
5. 明确不做/无法保证：不改实体 SIM、不伪造账号、不绕过设备指纹/定位/语言检测、不保证所有 ROM 生效。

## 3. 可行性判断与替代方案

| 能力 | 能否内嵌 | 采用方案 | 代价 / 失败边界 |
| --- | --- | --- | --- |
| Shizuku 客户端 API（Binder 包装、权限检查） | **可以**（库） | 使用 `shizuku-embed` 暴露的 `:api` 类，宿主进程注入服务 Binder | 与上游 API 同源；只支持本宿主 UID；AAR 体积与构建复杂度增加 |
| Shizuku 管理器 / 无线调试配对 / 启动器 / 特权后端 | **可以内嵌，但需要系统配对授权** | 引入 `shizuku-embed` 的 `embedded` 库与原生 starter；用户从 Clash Vergepocket for Android 内发起配对/启动 | 首次和重启后通常需用户操作；Android <11 需 root 或电脑 ADB；0-star 社区 fork，需要自行审计和固定提交；JDK 21/NDK 29/AGP 8.11.1 工具链更重 |
| 由应用自行获取 shell/root 权限 | **不可以（权限模型禁止）** | 不尝试。只能通过系统无线调试配对、root `su` 或电脑 ADB 启动内嵌后端 | 用户不授权则所有 SIM 覆盖功能不可用；VPN 仍可单独使用 |
| Nrfr 的 SIM 覆盖/恢复逻辑 | **可以移植** | 已移植其 manager 代码到本应用，目标代码保持 Apache-2.0 归属 | 依赖特权后端及 Android 隐藏 API；部分 ROM 拒绝；不修改物理 SIM；重启后可能需重做；没有真实设备验证 |
| Nrfr 的 Shizuku 安装/启动引导 | 不应照搬 | 由内嵌管理器完成；不再跳转外部 Shizuku | 用户需要理解“系统无线调试”这一新步骤 |
| Nrfr 的在线更新/独立 APK 分发 | 不需要 | 不移植；统一走 Clash Vergepocket for Android 更新 | 不再有独立 Nrfr 升级节奏 |
| TikTok 网络出口 | 可以联动，但不是 Shizuku/Nrfr 的能力 | 向当前配置添加 TikTok 域名规则并启动现有 VPN（Mihomo） | 需要用户有可用海外节点/订阅；规则只覆盖所列域名；TikTok 可能根据 IP/账号/风控拒绝 |
| SIM 区域识别之外的因素（账号、语言、时区、定位、设备指纹、Google 服务） | **不能靠这两个仓库解决** | 明确不伪造；只在文档中提示用户使用合法、真实且符合服务条款的账号与环境 | 可能需要切换系统语言/时区、关闭定位或使用海外账号，但那些属于系统设置/用户选择，本集成不暗中修改，也不保证有效 |
| Android 11 以下非 root 的纯手机流程 | **无法保证** | Root 启动或电脑 ADB；否则不支持该场景 | 需要额外设备/权限，属于无法避免的系统限制 |

### 3.1 为什么选择社区 fork `shizuku-embed` 而不是只引入官方 API

- 只引入官方 `dev.rikka.shizuku:api` 仍需用户安装官方 Shizuku，直接违背本次目标。
- `shizuku-embed` 是当前发现的、明确以“宿主内嵌、自有 applicationId、无独立管理器”为目标并带配对/后端/恢复实现的开源分支；它保留了上游许可证与修改说明。
- 代价是它很新、GitHub 星标很少、维护者单一，并且打包了完整上游管理器 UI 与大量资源；因此本次把它**完整 vendored（源码级固定）**，而不是从网络动态获取或允许自动升级。未发现可用的稳定 Maven 发布物。
- 我们对它做了两处工程修改（见 `third_party/shizuku-embed/MODIFICATIONS.md`），其中授权修改使宿主（同时是 manager）能使用标准 Shizuku 客户端 API；该修改只放行同一个 manager UID。

## 4. 集成设计

### 4.1 模块与职责

| 模块 | 位置 | 职责 |
| --- | --- | --- |
| 内嵌 Shizuku（vendored） | `third_party/shizuku-embed/` | 管理页组件、无线调试配对、ADB 客户端、原生 starter、后端服务、host-UID-only 管理与 Binder 桥、标准 Shizuku 客户端 API |
| 区域控制 | `app/.../region/` | `RegionViewModel`、`PrivilegedSnapshot`；控制配对/启动/停止/轮询；把内嵌服务 Binder 注入宿主进程 |
| 运营商兼容层（移植自 Nrfr） | `app/.../region/carrier/` | `CarrierConfigManager`、`DelegatedCarrierConfigOverride`、`PrivilegedCarrierConfigRunner/Instrumentation`、`TelephonyHiddenApi`、`SubscriptionHiddenApi`、`ShizukuHelper` |
| 预设与规则 | `region/data`、`region/model`、`TikTokRules` | 国家/运营商预设、SIM 模型、TikTok 域名规则与插入策略 |
| 区域 UI | `ui/screens/RegionScreen.kt` | 三步进度、配对/启动引导、手动配对备用、Root 启动、SIM1/SIM2 编辑、还原、VPN 联动 |
| VPN 联动 | `MainViewModel.addTikTokRulesToActive()` + `MihomoEngine` | 只追加缺失的 TikTok 规则、校验、保存、生成历史备份、VPN 运行中触发热重载；实际分流仍由 Mihomo 执行 |

应用进程划分：

- 主进程：Compose UI、`MainViewModel`、`RegionViewModel`、Mihomo（`libclash.so`）、`VergeVpnService`，以及注入后的标准 Shizuku 客户端静态 Binder。
- `:shizuku` 进程：内嵌管理 Provider、初始化 Provider、配对/启动前台服务和恢复组件；`EmbeddedShizuku.getService()` 通过仅宿主 UID 可调用的桥返回后端 Binder。
- 后端进程：由 `libshizuku.so` 经 `app_process` 启动的 `<applicationId>_shizuku_server`，运行 UID 2000（ADB）或 0（root），是实际执行特权 Binder 转发的进程。

### 4.2 首次配对/启动时序

```mermaid
sequenceDiagram
    actor U as 用户
    participant UI as Clash Vergepocket for Android UI (:main)
    participant VM as RegionViewModel
    participant M as EmbeddedShizuku 管理端 (:shizuku)
    participant ADB as Android 无线调试 (adbd)
    participant S as 特权后端 (shell/root)
    U->>UI: 点“通知配对”，允许通知
    UI->>VM: startNotificationPairing()
    VM->>M: manage("pair_notification")
    M-->>U: 发出配对通知.input，开始本地端口发现
    U->>ADB: 打开 开发者选项 → 无线调试 → 使用配对码配对设备
    U->>M: 在 Clash Vergepocket for Android 通知里输入六位码
    M->>ADB: 加密配对、保存 ADB 密钥
    ADB-->>M: 配对成功
    U->>UI: 回到 Clash Vergepocket for Android，点“启动特权服务”
    UI->>VM: startService(root=false)
    VM->>M: manage("start", {root:false,...})
    M->>ADB: 经本机无线调试连接并执行 libshizuku.so
    ADB->>S: app_process 启动后端（UID 2000）
    S-->>M: 发布 Shizuku Binder
    UI->>VM: 轮询 snapshot → running=true, uid=2000
    VM->>M: getService() → 宿主进程 Shizuku.onBinderReceived(binder, packageName)
    S-->>VM: attachApplication，manager UID 被允许
```

说明：

- “通知配对”需要用户允许通知；配对码由系统无线调试弹窗生成，用户在 Clash Vergepocket for Android 的通知输入中填写，**不经过应用日志、页面状态或对话记录**。适配失败时可展开“手动输入端口/配对码”，输入同一个系统弹窗中的端口与六位码。
- `snapshot` 由 `RegionViewModel` 在页面可见时每 2 秒拉取一次，用来显示实际 `running/uid/operation/errorCode/adbAccess`。命令提交成功不等于服务已启动，最终以 `running=true` 为准。
- 页面只在用户点击时发起操作；没有开机自动配对、自动点同意等行为。
- 可选路径：`Root 启动` 会让 Root 管理器弹窗确认，以 `su` 启动同一 start/binder 流程；用于已 root 设备或 Android 11 以下无法无线配对的情况，默认不启用。
- Android 11 以下未 root：`pairingSupported=false`，应用会说明限制；需电脑 ADB 预先启动内嵌后端，或使用 Root 启动。这条路径没有在本环境实际验证。

### 4.3 宿主进程 Binder 注入与授权

`shizuku-embed` 的标准 `getService()` 只返回 `IShizukuService`，不自动初始化宿主进程里的 `rikka.shizuku.Shizuku` 静态状态。区域模块在运行 SIM 操作前执行：

1. `EmbeddedShizuku.getService(context)` 拿后端 Binder；
2. 如果宿主进程还没有活着的 Shizuku Binder，调用公共的 `Shizuku.onBinderReceived(binder, packageName)`，注册客户端并绑定死亡监听；
3. 用 `ShizukuBinderWrapper` 包装 `ICarrierConfigLoader` 等系统 Binder，经 `Shizuku.transactRemote` 以 shell/root 身份调用。

本仓库对内嵌服务端做了一处小修改：`ShizukuService.attachApplication` 在调用包正是宿主 manager 包时，把对应的 `ClientRecord.allowed` 置为 `true`。这样宿主 UID 能直接使用标准 Shizuku API，而不必再请求一个不可能由系统界面授予自己的 `API_V23` 运行时权限。只有同一个宿主 package/UID 会命中这个分支；其他应用既不共享 UID，也不能通过 Provider 的 UID 校验。

### 4.4 CarrierConfig 覆盖/恢复时序

```mermaid
sequenceDiagram
    actor U as 用户
    participant UI as RegionScreen
    participant VM as RegionViewModel
    participant C as CarrierConfigManager（宿主内移植代码）
    participant B as Shizuku 后端（shell）
    participant T as system_server
    U->>UI: 点击 SIM1 的“保存生效”（US / T-Mobile USA）
    UI->>VM: applyOverride(slot=1, "US", "T-Mobile USA")
    VM->>C: carrier 层：ensureBridge() + getSimCards()
    C->>B: ShizukuBinderWrapper(ICarrierConfigLoader).overrideConfig(subId, bundle, false)
    B->>T: 以 shell 身份转发 Binder 调用
    T-->>C: 应用覆盖（可能延迟）
    C->>B: dumpsys carrier_config / ISub 回读与同步
    B-->>C: 当前国家码/运营商名
    C->>VM: 返回最新 SIM 列表与 currentConfig
    UI->>U: 显示“已覆盖：US · T-Mobile USA”
```

实际调用顺序（与 Nrfr 一致）：

1. 直接通过 `TelephonyHiddenApi.overrideConfig` 调用 `ICarrierConfigLoader.overrideConfig(subId, bundle, false)`；
2. 若抛 “cannot be invoked by shell”，用 `DelegatedCarrierConfigOverride` 暂时代理 shell 身份调用 `CarrierConfigManager.overrideConfig`；
3. 仍失败则启动自指向的 `PrivilegedCarrierConfigInstrumentation` 作为最后回退（我们在该进程里改为经 `EmbeddedShizuku.getService` 注入 Binder；Nrfr 原实现等待标准静态 Binder）；
4. 覆盖后调用 `SubscriptionHiddenApi` 同步 SPN/运营商显示，等待并回读 `dumpsys carrier_config` 验证；失败会作为错误返回，而不是静默成功；
5. 还原会清空 override，并尝试清除显示残留；
6. 入口读取 SIM 时保留 Nrfr 的 `ensureClearedAfterReboot`/回写逻辑，因此“后端重新运行后第一次加载 SIM”会尝试恢复上次保存的覆盖。**这不是一个独立常驻服务**：后端未随系统启动时不会自动生效。

### 4.5 与 VPN/配置系统的衔接

- `MainViewModel.addTikTokRulesToActive()` 仅操作**当前配置**：解析 YAML → 选取 `PROXY` 或第一个 `select` 策略组 → 在第一条 `MATCH` 前插入缺失的 `DOMAIN-SUFFIX` 规则（共 20 个域名）→ 再次校验 → 原子保存（有历史备份）→ 如果 VPN 正在运行则请求内核热重载。
- 不修改代理节点、不改写现有规则、不删除任何内容；无 `select`/策略组时会明确报错，让用户先创建策略组。
- 这是“让 TikTok 流量走当前代理出口”的协助，不是强制的全局分流。若用户选择 `global` 模式或已有其他规则，实际出口仍由现有配置决定。
- TikTok 的区域/网络检测是端到端系统行为，Mihomo 规则与 CarrierConfig 覆盖只是两个可调整的环境因素，不存在“代码保证成功”的验收口径。

## 5. 端到端用户流程（以及是否依赖额外独立应用）

假设：Android 11+、已安装 TikTok、设备有 SIM 卡、Wi-Fi 可用、用户有可用的海外代理节点/订阅。若 TikTok 未安装，用户必须自行安装 TikTok；Clash Vergepocket for Android 不包含它。

| 步骤 | 操作位置 | 需要额外独立应用？ | 说明 |
| --- | --- | --- | --- |
| 1 | 安装 Clash Vergepocket for Android、现有 VPN 配置（导入 YAML/订阅或手动节点、添加策略组）；可先在“配置/解锁”页补充 TikTok 规则 | 否（代理节点服务由用户已有订阅提供） | 需要至少一个非中国大陆出口的可用节点；本应用不提供节点 |
| 2 | 首页授权并启动 VPN，确认通知/状态为“代理已连接” | 否 | 使用现有 Mihomo/VpnService；海外 IP 是 TikTok 可用的前提之一 |
| 3 | 打开“解锁”标签；允许 Clash Vergepocket for Android 通知 | 否 | 通知用于配对码输入；拒绝通知则用手动端口/配对码备用 |
| 4 | 点“通知配对（推荐）”；在系统开发者选项打开“无线调试”→“使用配对码配对设备”；保持弹窗，打开通知并输入 6 位配对码 | 否；使用 Android 系统设置和通知 | 必须由用户操作系统配对弹窗；应用不能代填、不能跳过 |
| 5 | 回到 Clash Vergepocket for Android，点“启动特权服务”；等待显示“运行中”及 UID 2000（或 Root 启动时为 0） | 否 | 内嵌后端进程由应用自身 APK 启动；不需要官方 Shizuku 应用 |
| 6 | 在 SIM 卡片逐一设置国家码/运营商（如 US + T-Mobile USA），点“保存生效”；双卡则分别操作 | 否 | 读取/写入由内嵌后端执行；失败时按错误提示处理 |
| 7 | 回到“解锁”的步骤 3，若尚未有 TikTok 规则则点“添加 TikTok 代理规则”，再确认 VPN 运行、出口在海外 | 否 | 规则只辅助分流；实际网络出口取决于节点/策略组/模式 |
| 8 | 强行停止/重新打开 TikTok（必要时清除 TikTok 缓存，而不是 Clash Vergepocket for Android 配置），验证可浏览 | 否（TikTok 本身已安装） | 结果受 TikTok 账号、IP、地区、设备/风控影响；不保证 |
| 9 | 还原：SIM 卡片“还原”并停止服务，或 VpnService 停止；重启/卸载也会移除临时覆盖（具体依系统） | 否 | 需要保留恢复机制；不要向他人分享配对码 |

**关于“不额外安装独立应用”的结论：**

- Shizuku、Nrfr、Root 管理器（非 root 路线）都**不需要**安装。
- Android 系统设置/通知/无线调试是系统 UI，不是需要下载安装的独立应用。
- **无法避免的条件**：必须完成系统无线调试配对（或 root/电脑 ADB）；必须已安装 TikTok 本身；必须拥有可用的海外出口与有效账号；某些旧设备或 ROM 上即使全部步骤完成，CarrierConfig 覆盖也可能失败。
- Android 11 以下未 root 时，配对需要电脑 ADB（额外设备，非额外应用）；否则无法仅靠手机完成。Root 路线需要已 root 和 Root 管理器（这是设备既有条件，不属于普通用户路线）。

## 6. 风险与限制

### 6.1 权限安全与滥用风险

- 引入内嵌特权后端等于在 Clash Vergepocket for Android 内携带一个可执行 ADB shell 操作的后端。虽然本应用只暴露宿主 UID 的管理 Provider，并只调用有限的 CarrierConfig 操作，但如果应用被篡改、设备被 root/调试、或攻击者控制了应用进程，其可造成的危害**远大于普通代理客户端**（接近 ADB 调试权限）。
- 配对密钥由内嵌服务在应用私有数据中保存；配对码不得被记录或分享。共享配对码/备份数据可能使他人获得 ADB 授权；本应用未提供导出配对密钥/配置的功能。
- 内嵌管理器仍打包了 Shizuku 的备用管理 UI/Rish/恢复能力。本应用 UI 默认不启用 TCP、Watchdog、离线启动实验选项；在备用管理页手动开启这些高级功能会增大攻击面与耗电。TCP 模式可能暴露一个经认证的 ADB 监听端口，普通用户不应开启。
- Rish/外部 `clash://` 等入口未作为 Clash Vergepocket for Android 功能开放；Provider 仅接受宿主 UID 调用；Instrumentation 只指向本应用自身，且仅由内嵌特权服务触发。
- 内嵌的 `Shizuku` 服务不是本团队原创安全代码。我们固定了源码提交并复核关键接口，但未进行独立密码学/安全审计。发行前建议第三方审计；对安全要求高的用户，应等待更长验证周期。

### 6.2 Android/厂商兼容性

- 无线调试配对 UI 的 Activity 生命周期在部分 ROM 上会关闭配对端口；因此“通知配对”优先，手动端口/码作为备用。极端 ROM 可能两者都需要重试。
- Android 11 以下没有应用内配对；非 root 需电脑 ADB。Android 8/9 上 ADB 权限受限，更可能失败。
- CarrierConfig 隐藏接口受 Android 9+ hidden API 限制，我们和 Nrfr 一样使用 `HiddenApiBypass`；该绕过不代表系统一定允许 shell 调用目标方法。部分 OEM（尤其 OPPO/OnePlus 自定义 Telephony、部分 Android 16/17 ROM）可能拒绝覆盖、拒绝 `startDelegateShellPermissionIdentity`、或拒绝 instrumentation 回退。失败时不能保证回退成功。
- 状态栏/运营商名称同步依赖 `SubscriptionHiddenApi` 的 OEM 分支（AOSP/OPPO 等）；其他厂商可能只生效国家码或不生效。
- 后台恢复、开机后自动重启后端受 Android 15+ 前台服务/后台启动/JobScheduler 与 OEM 电池策略影响。每次重启后不能保证自动恢复；可能需要用户重新打开“解锁”页、开启无线调试并点启动。
- 覆盖不是持久化修改 SIM 卡：换卡、系统升级、重置 APN/载体配置、重启后可能丢失；还原依赖系统实现。

### 6.3 对目标应用检测行为的影响

- CarrierConfig 覆盖改的是系统向应用提供的 SIM 国家码/运营商显示字段，**不是** SIM 的 ICCID/IMSI/MCC-MNC 本身。TikTok 可能从其他 Telephony API、历史缓存、服务端账号区域、IP 归属、设备语言/时区、定位、传感器、Google 服务可用性等路径判断地区；因此覆盖后仍可能被识别为原地区，或者部分功能可用、部分不可用。
- VPN 会让 TikTok 看到代理节点的 IP，但 VPN 检测本身也是 TikTok 风控的一环；节点被标记、共享人数过多、时区/语言不一致都可能触发验证码、内容降级或“网络错误”。应用不提供任何“绕过检测”的承诺或隐藏 hook。
- 若 TikTok 读取双卡中的任一中国 SIM，或缓存了旧的 CarrierConfig，可能仍按中国区域处理；需要双卡都处理并彻底重启目标应用。我们不会自动清理 TikTok 数据，也不会修改系统语言/时区/定位。
- 不同 TikTok 版本/区域包（含国内版与海外版）行为不同；本集成面向海外版 TikTok 的常见社区用法，不适用于绕过法律或平台限制的其他目的。

### 6.4 合规与分发

- **许可证**：Clash Vergepocket for Android 整体 GPL-3.0；内嵌 Shizuku-embed（Apache-2.0，基于 Shizuku）、Nrfr 移植代码（Apache-2.0）保留归属与许可证；详见 `THIRD_PARTY_NOTICES.md` 和 vendored 目录中的 LICENSE/README/MODIFICATIONS。上游 Shizuku 的品牌条款禁止把 `Shizuku` 作为应用名、使用官方 ID、声明其 manager 权限、使用其启动图标（展示 Shizuku 自身除外）——本应用没有这样做，仍请保留归属声明。
- **应用商店**：`specialUse` 前台服务、`WRITE_SECURE_SETTINGS`/`NEARBY_WIFI_DEVICES` 等权限、内嵌 ADB 后端与“区域解锁”功能很可能触发应用商店审核/政策问题（尤其 Google Play）。当前定位是源码/自签名 Release 分发，不保证可上架。
- **用户告知**：必须在 UI 中显著说明特权风险、配对方式、覆盖不持久、Root 风险、TikTok 可用性不保证；不得默认为用户开启 Root/TCP/开机恢复。
- **使用边界**：仅限用户自己的设备和合法用途；使用 VPN、修改运营商配置可能违反运营商条款、TikTok 服务条款或当地法律。本项目不鼓励规避地区法律限制，也不对账号封禁、网络异常或设备问题承担责任。

## 7. 验收标准

以下检查中，标注“自动/编译”可在本环境完成；其余必须在真机上执行并记录结果。**当前环境未完成真机/模拟器运行验证，因此第 7.9 的状态表必须视为发布前门槛，而非既成事实。**

### 7.1 内嵌后端安装形态

- **AC-S1** 在目标设备上仅安装 Clash Vergepocket for Android APK；`adb shell pm list packages | grep -Ei 'shizuku|nrfr'` 不出现本应用依赖的 Shizuku/Nrfr 包（若用户另有同名应用，需记录并排除）。
- **AC-S2** 应用清单中存在 `${applicationId}.shizuku` Provider，且它的 `android:permission` 为 `INTERACT_ACROSS_USERS_FULL`、`exported=true`、`multiprocess=false`；管理/获取 Binder 的方法仅接受宿主 UID（内嵌代码中的 UID 检查），其他应用调用应失败。
- **AC-S3** 启动后没有额外管理器 Activity 被自动拉起；未安装官方 Shizuku 应用时，Unlock 页面仍能进入流程并给出可读状态。

### 7.2 配对与后端启动

- **AC-P1** Android 11+：允许通知后点“通知配对”，系统开发者选项中完成配对；UI 在轮询后显示“配对完成/已配对时间”，`snapshot.operation` 从 `pairing` 到 `paired`，无错误码。
- **AC-P2** 手动输入错误端口/配对码被拒绝并显示可读错误；正确端口/码在同一次系统弹窗有效期内完成配对。
- **AC-P3** 点“启动特权服务（使用无线调试）”后 `running=true`、`uid=2000`（或 root 启动时 `uid=0`）；停止后 `running=false`；重启服务得到新的可用 Binder。
- **AC-P4** 服务运行后，区域页 SIM 读取成功（非“特权服务未运行”错误）；重启应用进程或后端后，重新进入页面可自动重新注入 Binder 并继续使用。
- **AC-P5** 未配对/配对过期/无线调试关闭时，启动失败显示明确错误，不把 `busy=false` 误判为成功。
- **AC-P6** 页面上不存在自动开启 TCP、Watchdog、开机恢复或默认 Root 启动的行为；这些只可能由用户在内嵌备用管理页中手动开启。

### 7.3 SIM 读取与覆盖

- **AC-R1** 特权服务运行后，“重新读取 SIM”显示设备真实 SIM1/SIM2（无 SIM/仅单卡时显示对应空状态/单卡），不会伪造第二张卡。
- **AC-R2** 对 SIM1 选择 `US`、`T-Mobile USA` 并保存后，卡片显示“已覆盖：US · T-Mobile USA”；重新读取或重进页面后仍显示（直到系统/重启清除）。
- **AC-R3** 双卡时 SIM1 的保存/还原不改变 SIM2 的覆盖，SIM2 独立保存/还原。
- **AC-R4** 系统侧检查：`adb shell dumpsys carrier_config`（或对应 OEM）中该 subId 的覆盖包含 `sim_country_iso_override_string=us` 和运营商覆盖字段；应用内回读与国家码/运营商匹配。
- **AC-R5** “还原”后当前覆盖字段清空，UI 显示“未覆盖”；如系统仍保留状态栏残留，记录 OEM 限制而非把失败当作通过。
- **AC-R6** 无 SIM、已停用 SIM、特权服务停止、后端被系统杀死、拒绝 shell 调用等异常均有可读错误，不写入错误成功状态。
- **AC-R7** 不修改实体 SIM 文件；换卡/重启后若覆盖丢失，重新进入并启动特权服务后可触发已保存覆盖的回写（Nrfr 兼容逻辑）；不能自动恢复时文档与 UI 必须一致说明。

### 7.4 TikTok 路由规则与 VPN 联动

- **AC-T1** 对没有 TikTok 规则的当前配置点“添加 TikTok 代理规则”，20 个规则被追加到第一条 `MATCH` 之前，目标为 `PROXY` 或首个 `select` 组；已有规则、节点、策略组保持不变；YAML 校验通过。
- **AC-T2** 再次点击不再重复追加；当前配置没有策略组时返回明确错误；没有当前配置/配置无效时返回明确错误。
- **AC-T3** VPN 正在运行时添加规则会触发安全的热重载，不破坏 VPN 授权/连接；下一次启动 VPN 后规则仍在配置中生效。
- **AC-T4** 使用海外节点并以 rule 模式连接后，`tiktok.com` 等规则命中目标策略组（可通过内核连接/策略页或 `dumpsys`/核心查询验证实际选择）；不改变未列出的其他流量规则。

### 7.5 端到端 TikTok 验证（人工）

- **AC-E1** 按第 5 节完成配对、启动、双卡覆盖、TikTok 规则和 VPN 启动；设备上只有 Clash Vergepocket for Android（+ 原有 TikTok）为本次新增工具，没有 Shizuku/Nrfr 应用。
- **AC-E2** 彻底重启 TikTok 后，记录：是否仍出现“网络错误/区域不支持/加载失败”，首页/搜索/视频播放是否可用；附上截图/日志（不含账号隐私）与节点国家、CarrierConfig 回读结果。
- **AC-E3** 由于 TikTok 服务端风控与版本变化，失败结果也必须记录为“集成步骤完成、TikTok 端未成功”，不得改写成成功；成功只能以实际视频加载/播放的可重复观察为准。

### 7.6 回归与安全

- **AC-Q1** 原 Clash Vergepocket for Android 的 42+ 单元测试继续通过；新增的 TikTok 规则测试通过；Debug/Release 均可构建并打包内嵌原生 starter/管理组件。
- **AC-Q2** 合并后的 Manifest 中，`VpnService`、原 `BootReceiver`、内嵌服务、Provider、`PrivilegedCarrierConfigInstrumentation` 均存在；没有把管理 Provider 暴露给非宿主 UID。
- **AC-Q3** 在配对通知、日志、崩溃栈、应用偏好文件名中不出现明文配对码（仅测试/验证时记录操作结果，不记录码）。
- **AC-Q4** 检查新增权限并在 README/SECURITY 中如实披露；不得把内嵌后端描述成“无需任何授权”。
- **AC-Q5** 不把真实已 root/已配对设备的 `adb` 密钥、配对码、运营商配置或账号信息提交到仓库或测试。

### 7.7 当前验证状态

见本文末尾更新与 `docs/ACCEPTANCE.md`；在没有设备的情况下，只应报告：源码/许可证核查、编译、单元测试、APK 内容静态检查的结果，以及明确的未验证清单。
