# Clash Vergepocket for Android v0.17.0

本次为 **架构与测试升级版**：将 `RegionViewModel` 改为构造函数注入并加入手动 ViewModel 工厂，抽出目标/城市解析、同步报告文案与两块可复用 Compose 组件；新增 **Robolectric + Compose UI 测试**，并在 Xiaomi 13 Ultra 上重新完成城市切换与“应用目标国家”的整机时区/模拟 GPS 回归。运行时用户流程与 v0.16.0 相同。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版变更

### 1. RegionViewModel 依赖注入与拆分

- `RegionViewModel` 不再是 `AndroidViewModel`，改为 `ViewModel` 并构造注入 `VergePocketApp` 与 `SettingsStore`；新增 `RegionViewModelFactory`，`RegionScreen` 通过 `viewModel(factory = remember(appContext) { RegionViewModelFactory(appContext) })` 创建实例。
- 新增纯对象 `RegionTargetResolver`：集中内置/自定义目标档案与主要城市的解析、自定义档案国家码解析。解锁页初始映射、模拟 GPS 恢复与 `VergeVpnService` 出口守护国家码均复用该解析器。
- 新增纯对象 `RegionSyncMessages`：抽出目标同步/恢复报告中的 14 类文案（目标头、服务未运行、Binder 不可用、操作繁忙、指纹说明、恢复原语言、SIM 结果等），减少 ViewModel 内联文案并便于单测。
- 抽出可复用 Compose 组件：`RegionCityPicker`（参考城市下拉及说明）与 `ExitGuardCard`（出口健康守护卡，含状态与开关）。解锁页与设置页改用这些组件。
- **拆分边界**：特权服务的轮询/配对与 SIM/时区/定位等实际同步仍由 `RegionViewModel` 作为流程协调者完成，本版未把它们进一步拆成多个服务类。

### 2. 新增 JVM 纯单测与 Robolectric/Compose UI 测试

- 新增 `RegionTargetResolverTest` 5 项：内置国家+城市解析、默认城市与未知城市回退、自定义档案保留身份并可叠加主要城市、未知国家/非法自定义档案、内置与自定义国家码。
- 新增 `RegionSyncMessagesTest` 4 项：目标头、服务/恢复失败文案、SIM 结果与运营商说明、指纹说明保留真机 Build 原值与目标语言。
- 新增 `RegionControlsUiTest` 3 项（Robolectric 4.16.1 + Compose `ui-test-junit4`，SDK 35，NATIVE 图形模式）：
  - 打开城市下拉并点击“纽约”，断言回调收到所选城市；
  - 出口守护卡显示“守护中 · 当前出口 日本01 · 620 ms”，点击开关触发 false 回调；
  - 出口守护卡显示 REJECT 状态，关闭开关后切换为“状态：已关闭”。
- 构建配置：`testOptions.unitTests.isIncludeAndroidResources = true`；仅在测试/debug 配置加入 Compose test 与 Robolectric 依赖，不改变运行时权限。Robolectric 4.16.1 运行时所需的 `org.robolectric:android-all-instrumented:15-robolectric-13954326-i7` 作为 Gradle 依赖预解析并复制到构建目录，测试启用 `robolectric.offline=true` 与 `robolectric.dependency.dir`，避免 CI 在运行测试时经 MavenArtifactFetcher 二次下载。

## 真机与构建校验

- APK：`clash-vergepocket-for-android-0.17.0-release.apk`
- 大小：**76,912,971 字节**（比 v0.16.0 增加 3,100 字节，来自新增/拆分代码与 UI 组件）
- SHA-256：`d13ee19b27361389efbfa02d548605c68b489d114ee3abf616c6903c093a64e5`
- versionCode / versionName：**20 / 0.17.0**；签名证书 SHA-256 仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`
- 单测：**26 套件 / 141 项全部通过**（v0.16.0 为 23 套件 / 129 项；本版新增 12 项）；`:app:testDebugUnitTest :app:assembleRelease` 成功（5 分 08 秒）。
- GeoData 不变：country.mmdb 7,671,268 / geoip.dat 16,876,236 / geosite.dat 4,410,457 字节；system-locale.dex 2,704 字节。
- 真机（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0，覆盖安装 versionCode 20；内嵌特权服务 UID 2000）：
  - 解锁页通过新 Factory 正常显示；参考城市下拉（新 `RegionCityPicker`）可从 New York 切到 Los Angeles，卡片显示 `America/Los_Angeles` 与 `34.0522, -118.2437`。
  - 点“应用目标国家”后：`persist.sys.timezone=America/Los_Angeles`、`auto_time_zone=0`；`gps provider [mock]` 与 `network provider [mock]` 的 last location 均为 `34.052200,-118.243700`（mock）；系统语言与 TikTok 应用语言保持 `en-US`。
  - 再切回 New York 并应用：`persist.sys.timezone=America/New_York`；gps/network mock 均为 `40.712800,-74.006000`。
  - 设置页拆分后的出口守护卡正常渲染（系统语言为英文时显示 `TARGET EXIT HEALTH GUARD (JAPAN / US)` 与运行状态），无崩溃。
- 测试后已恢复设备：系统语言 `zh-Hans-CN`、时区 `Asia/Shanghai` + 自动时区、TikTok 应用 locale 清空、mock GPS 提供者移除、应用强停且无 tun0/7890；`locksettings set-disabled false`、输入法 Sogou。
- 发布前扫描无真实订阅 URL/API Key/token/keystore 密码。

## 已知边界

- Robolectric/Compose 测试为**组件级**：使用固定状态测城市下拉与守护卡的渲染/回调，不是完整 `RegionScreen`、真实 `RegionViewModel` 工厂或 Shizuku/DataStore 的集成测试；Factory 创建由真机解锁页渲染验证。
- UI 测试运行在 Robolectric SDK 35 / NATIVE 图形模式，不等于设备渲染、字体/系统语言/弹窗与 TalkBack 的完整验证。
- `RegionViewModel` 仍是特权同步的协调者，未进一步拆分为独立服务类；本版 DI 覆盖 App 与 SettingsStore 及上述纯对象/组件。
- 既有边界不变：无 root/tcpdump，DNS/DoH 实际出口、纯 IPv6、其他 OEM 的隐私证据仍待后续；出口守护的 REJECT 分支仍未在真机强制；真机只覆盖 Xiaomi 13 Ultra / Android 17。

## 关联文档

- [RELEASE_NOTES_v0.16.0.md](RELEASE_NOTES_v0.16.0.md)、[ACCEPTANCE.md](../docs/ACCEPTANCE.md) 第 28 节、[ROADMAP.md](../docs/ROADMAP.md) 第 8 节、[EXIT_HEALTH_GUARD.md](../docs/EXIT_HEALTH_GUARD.md)、[NETWORK_LEAK_AUDIT.md](../docs/NETWORK_LEAK_AUDIT.md) 第 7 节。
