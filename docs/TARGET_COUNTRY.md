# TikTok 目标国家定位一致性（v0.4.0）

> 目标：让 TikTok 看到的一组地理位置信号（时区、定位权限、GPS、语言/设备指纹软件层、SIM 国家、VPN 出口）尽量指向同一个目标国家，并允许用户自行切换目标国家。**对齐只提高信号一致性，不保证 TikTok 一定推荐附近视频或放行账号**；实际视频播放至今仍未端到端验证。

**入口**：应用底部 **解锁** → 顶部 **目标国家** 卡片 → 选择国家 → **应用目标国家（同步设备与 VPN 出口）**。

---

## 1. 按维度的改动总览

| 维度 | 当前取值（v0.3.0 / 测试机 2027-01-01 现值） | 目标取值（v0.4.0） | 实现方式（配置项 / API / 规则） | 配置层可控制？ | 自动 / 手动 |
| --- | --- | --- | --- | --- | --- |
| **时区** | 测试机 `Asia/Shanghai`；`auto_time_zone=1`、`time_zone=null`（随网络自动） | `TargetCountryProfile.timezone`（如 US `America/New_York`、HK `Asia/Hong_Kong`） | `RegionViewModel.syncTimezone()` 经特权 shell：`settings put global auto_time_zone 0` + `cmd alarm set-timezone <IANA>`；`LocationConsistencyReader` 读取当前 `TimeZone.getDefault().id` 与自动时区开关 | **Clash YAML 不能控制**；属系统设置，需要内嵌特权服务（Shizuku shell） | 有特权服务时自动；否则手动（设置 → 日期和时间） |
| **定位权限** | 测试机 TikTok `com.zhiliaoapp.musically`：`ACCESS_FINE_LOCATION`、`ACCESS_COARSE_LOCATION` 均已授予；`appops FINE_LOCATION=allow`、`COARSE_LOCATION=foreground` | 目标 TikTok 包（`com.zhiliaoapp.musically`、`com.ss.android.ugc.trill`、`com.zhiliaoapp.musically.go`）**精确 + 大致位置均授予** | `syncTiktokApps()` 经特权 shell：`pm grant <pkg> android.permission.ACCESS_FINE_LOCATION`、`pm grant <pkg> android.permission.ACCESS_COARSE_LOCATION`；再 `appops set <pkg> android:fine_location allow` / `coarse_location allow`；`LocationConsistencyReader` 用 `PackageManager.checkPermission` 回读 | **Clash 配置/规则不能控制**；只能通过系统权限或 Shizuku shell 授予 | 有特权服务时自动（仅已安装的 TikTok 包）；否则手动（系统设置 → 应用 → TikTok → 权限 → 位置） |
| **GPS 定位** | 测试机定位总开关 **开**（`location_mode=3`）；真实 GPS 最后位置在**中国境内**（约 `32.206954,119.452115`），`network` 约 `32.206800,119.452161`；无模拟提供者 | 目标国家代表城市坐标：`TargetCountryProfile.latitude/longitude`（如 US 纽约 `40.7128,-74.0060`、HK `22.3193,114.1694`、JP 东京 `35.6762,139.6503`） | `syncLocationAndGps()` 经特权 shell：`cmd location set-location-enabled true`；`appops set <uid> android:mock_location allow`；`cmd location providers remove-test-provider gps/network` → `add-test-provider gps --requiresSatellite --supportsAltitude --supportsSpeed --supportsBearing`、`add-test-provider network --requiresNetwork` → `set-test-provider-enabled gps/network true` → `set-test-provider-location gps --location lat,lon --accuracy 30`（network accuracy 50）。`detectMockGps()` 用 `dumpsys location` 检查 `gps provider [mock]`；`removeMockGps()` 移除测试提供者 | **Clash 配置/规则不能控制**；属于 Android 位置服务。依赖特权服务；模拟提供者在**重启设备后失效**，需重新应用 | 有特权服务时自动；无服务/失败时手动（开“位置信息”，开发者选项选模拟位置应用或实体位于目标国） |
| **设备指纹** | 测试机（Xiaomi 13 Ultra）：`Xiaomi 2304FPN6DC`；Build 指纹 `Xiaomi/ishtar/ishtar:16/BP2A.250605.031.A3/OS3.0.308.0.WMACNXM:user/release-keys`；系统语言 `zh-CN`；TikTok 应用语言 `[]`（跟随系统） | 硬件/Build 指纹**保持真机原值、不伪造**；TikTok 应用语言对齐到 `TargetCountryProfile.locale`（如 en-US、zh-HK、ja-JP）；系统语言/地区默认不动；可选（v0.7.0）开启“同时切换系统语言/地区”后改为目标值、保存原值并支持一键恢复 | `LocationConsistencyReader` 读取 `Build.MANUFACTURER/MODEL/FINGERPRINT`、系统 locale、TikTok 应用 locale（Android 13+ `LocaleManager.getApplicationLocales(pkg)`）；`syncTiktokApps()` 在 Android 13+ 执行 `cmd locale set-app-locales <pkg> --locales <locale>`；v0.7.0 `SystemLocaleSync` 经特权 shell 的 `app_process` 运行内置 `system-locale.dex`，调 `ActivityManager.updatePersistentConfiguration` 改整机 LocaleList（另有 `syncSystemLocale`、`restoreSystemLocale`） | **硬件 Build 指纹不可由配置层修改**；系统语言属系统设置；TikTok 应用语言可由 shell 设置（Android 13+） | 应用语言：有特权服务且 Android 13+ 时自动；**系统语言/地区默认手动**（设置 → 系统 → 语言和输入法），v0.7.0 起可开启自动切换并一键恢复；硬件指纹不修改、不承诺可骗过风控 |
| **SIM 卡（与目标一致）** | 测试机 SIM1（`subId=8`）当时为外部自动化写入的覆盖：`sim_country_iso_override_string=jp`、`carrier_name_string=NTT docomo`（此前曾为 US / AT&T 或 CN / 中国电信未覆盖）；物理 SIM 仍为中国电信 | `TargetCountryProfile.code` + `defaultCarrier`（如 US `AT&T`、HK `CMHK`、JP `NTT docomo`、GB `EE`；无预设国家仅写国家码），写入**所有活动 SIM** | 复用现有 `CarrierConfigManager.setCarrierConfig(app, subId, code, carrier)`（CarrierConfigLoader 覆盖，不改实体 SIM）；`RegionViewModel.syncSims()` 批量调用；`SimEditor` 无覆盖时默认值改为目标国家；手动“保存生效/还原”仍保留 | **Clash 配置不能控制**；属于 Android CarrierConfig 系统覆盖，需要内嵌特权服务；部分 OEM/双卡可能限制，重启后可能需重新应用 | 有特权服务时自动写所有活动 SIM；否则步骤 2 手动保存；可撤销 |
| **VPN 出口（与目标一致）** | 0.3.0 由用户在**策略**页选择出口；测试时曾选“🇭🇰香港01 官网:conyss.uk”。应用**不检查节点真实国家** | 在 TikTok 使用的策略组（优先 `PROXY`，否则首个 `select` 组）中，挑选**名称/旗帜匹配目标国家**的可切换节点（如 🇭🇰 香港、🇺🇸 US、东京） | `MainViewModel.applyTargetCountryExit(code)`：读取 `MihomoEngine.queryProxies()`，把节点/组映射为 `ExitGroup`；`TikTokRules.targetGroup(config)` 找 TikTok 出口组；`CountryExitPlanner.plan()` 只切换 `Selector` 组（允许一层嵌套 select 子组）；逐条 `MihomoEngine.changeProxy(group, member)` 后刷新策略状态。匹配靠 `CountryNodeMatcher`：国旗 emoji + 中英文国家/城市别名，ASCII 别名需词边界（避免把 Russia 当成 US） | **YAML 里的策略组与规则**决定 TikTok 走哪个组（v0.3.0 已自动补齐 20 条 TikTok 域名规则）；**实际选哪个节点是运行时 select 选择**，不写回 YAML，也不改订阅 | VPN 必须已连接才可自动切换；无匹配节点/组不是 select/嵌套 url-test 时提示手动选择。**节点名不保证真实出口**，应用不查询出口 IP 国家，需用户自行确认 |
| **TikTok 路由规则** | v0.3.0 起订阅导入/更新时，若没有 TikTok 规则且存在 `PROXY`/`select`，自动补 20 条 `DOMAIN-SUFFIX`（`tiktok.com`、`tiktokv.com`、`tiktokcdn-us.com`、`tiktokv.us`、`tiktokv.eu`、`ttwstatic.com` 等）到第一条 `MATCH` 前；解锁页步骤 3 可手动补 | **不变**：仍把这 20 个 TikTok/ByteDance 域名交给 TikTok 出口策略组（`PROXY` 或首个 `select`）；切换目标国家只改该组出口节点，不改域名规则内容 | `TikTokRules` 未改；目标切换不会删除/重写订阅原有规则；需要时点“为当前配置添加 TikTok 代理规则”或重新导入/更新订阅 | **是 Clash YAML 规则层**；订阅自带 TikTok 规则时不会覆盖（沿用订阅） | 导入/更新订阅时自动补；也可手动按钮 |
| **GeoIP / GeoSite** | 公开数据：MetaCubeX `meta-rules-dat`（GPL-3.0-only）的 `country.mmdb`、`geoip.dat`、`geosite.dat`，随 v0.3.0 内置并在启动/重载前自动复制到内核私有目录 | **不变**：仍是同一套公开数据；目标国家切换不下载新数据、不改 `geodata` | `app/src/main/assets/geodata/*` 与 `MihomoEngine.ensureBundledGeoData` 未改；`GEOIP/GEOSITE` 规则行为不变 | 数据随 APK 打包，公开、不含个人订阅 | 自动（与 v0.3.0 相同） |

---

## 2. 逐项改动清单（可直接落地到仓库文件）

### 2.1 时区

- **当前值**：`LocationConsistencyReader` 从 `TimeZone.getDefault().id` 读取（测试机 `Asia/Shanghai`）；`Settings.Global.AUTO_TIME_ZONE`（测试机为 1，表示自动）决定网络是否会改回。
- **目标值**：`TargetCountryProfile.timezone`。目标国家表见第 4 节；多时区国家（US、CA、AU、BR、RU）在档案中用**一个默认时区**（US=纽约 `America/New_York`、CA=多伦多 `America/Toronto`、AU=悉尼 `Australia/Sydney`、BR=圣保罗 `America/Sao_Paulo`、RU=莫斯科 `Europe/Moscow`），其余城市可在系统设置手动改。
- **改动位置**：
  - `region/data/TargetCountryProfiles.kt`：新增 `TargetCountryProfile.timezone` 与 28 国档案。
  - `region/RegionViewModel.kt`：`syncTimezone()` 写系统时区；`RegionUiState.consistency.systemTimezone/autoTimezone` 供 UI 展示当前值。
  - `ui/screens/RegionScreen.kt`：`TargetCountryCard` 的“时区”行显示当前值、目标值与“已对齐/待同步”。
- **实现方式**：特权 shell（UID 2000 shell 或 root）执行
  `settings put global auto_time_zone 0` → `cmd alarm set-timezone <IANA>`。不改任何 Clash YAML 字段；不读取/回显任何订阅 URL。
- **边界**：无特权服务或命令被 OEM 拒绝时，同步结果会给出原因，用户需在 **设置 → 日期和时间** 关闭“自动设置时区”，手动选目标时区。系统“自动时区”开启时，网络可能覆盖手动值，因此自动路径会先关闭它。

### 2.2 定位权限

- **当前值**：测试机 TikTok 精确 + 大致位置权限均已授予（`dumpsys package` 的 `ACCESS_FINE_LOCATION: granted=true`、`ACCESS_COARSE_LOCATION: granted=true`；`appops` 为 `FINE_LOCATION: allow`）。新装 TikTok 的默认值取决于用户是否授权，应用会实时回读，不能假定已授予。
- **目标值**：所有已安装的受支持 TikTok 包均获得 `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION`，且 appops 允许（精确/大致）。
- **改动位置**：
  - `region/LocationConsistency.kt`：`TIKTOK_PACKAGES`、`LocationConsistencySnapshot.tiktokApps`、`LocationConsistencyReader.readTiktokApps()`。
  - `region/RegionViewModel.kt`：`syncTiktokApps()` 执行授权并回读；`RegionScreen.kt` 显示“定位权限”当前/目标与状态。
- **实现方式**（需要内嵌特权服务运行）：
  `pm grant <pkg> android.permission.ACCESS_FINE_LOCATION`、`pm grant <pkg> android.permission.ACCESS_COARSE_LOCATION`，随后 `appops set <pkg> android:fine_location allow`、`appops set <pkg> android:coarse_location allow`。只对已安装的 `com.zhiliaoapp.musically`、`com.ss.android.ugc.trill`、`com.zhiliaoapp.musically.go` 操作；不含抖音 `com.ss.android.ugc.aweme`。
- **边界**：应用不内置、不安装 TikTok；未安装时同步结果会提示先安装。无特权服务时手动路径：**设置 → 应用 → TikTok → 权限 → 位置 → 仅在使用时允许**，并开启“精确位置”。
- **包可见性**：Android 11+ 默认看不到其他应用；`AndroidManifest.xml` 只声明 3 个已知 TikTok 包的 `<queries>`（`com.zhiliaoapp.musically`、`com.ss.android.ugc.trill`、`com.zhiliaoapp.musically.go`），**不申请 `QUERY_ALL_PACKAGES`**。若只看到“未检测到 TikTok”，请确认已安装的是这三个包名之一（本应用不包含抖音包 `com.ss.android.ugc.aweme`）。

### 2.3 GPS 定位

- **当前值**：测试机系统定位总开关 **开**（`cmd location is-location-enabled=true`、`location_mode=3`）；真实 GPS 最后位置 `32.206954,119.452115`（中国境内），network 最后位置 `32.206800,119.452161`；无模拟测试提供者。其他手机/不同时间会变化；请以“解锁 → 目标国家”卡片显示为准。
- **目标值**：`TargetCountryProfile.city` 的 `latitude/longitude`（见第 4 节；例如 US 纽约 `40.7128,-74.0060`、HK `22.3193,114.1694`、JP 东京 `35.6762,139.6503`）。系统层面用 `gps` + `network` 两个测试定位提供者都指向该坐标，避免 TikTok 只取到真实网络位置。
- **改动位置**：
  - `region/RegionViewModel.kt`：`syncLocationAndGps()`、`detectMockGps()`、`removeMockGps()`。
  - `region/carrier/PrivilegedShell.kt`：用已授权的 Shizuku binder 执行 shell（不改内嵌后端、不新增系统权限申请）。
  - `RegionScreen.kt`：“GPS 定位”当前/目标行、“移除模拟 GPS（恢复真实 / 网络定位）”按钮、模拟 GPS 重启失效提示。
- **实现方式**（需要内嵌特权服务运行；已在测试机用等价 adb shell 命令验证成功）：
  1. `cmd location set-location-enabled true`
  2. `appops set <uid> android:mock_location allow`（`<uid>` 为特权服务身份：shell 2000 或 root 0；`cmd location` 帮助要求先给调用 UID 该 appop）
  3. `cmd location providers remove-test-provider gps`、`remove-test-provider network`（幂等）
  4. `cmd location providers add-test-provider gps --requiresSatellite --supportsAltitude --supportsSpeed --supportsBearing`
  5. `cmd location providers add-test-provider network --requiresNetwork`
  6. `cmd location providers set-test-provider-enabled gps true`、`... network true`
  7. `cmd location providers set-test-provider-location gps --location <lat>,<lon> --accuracy 30`
  8. `cmd location providers set-test-provider-location network --location <lat>,<lon> --accuracy 50`
- **为什么这样**：TikTok 属于普通应用，本应用无法直接授予 TikTok 定位或写入其 GPS；系统 `LocationManager` 的测试提供者由特权 shell 注册后，TikTok 按正常路径读取到的精确/融合位置就是目标坐标（测试机 `dumpsys location` 曾显示 `gps provider [mock]` 的 last location 为 `22.319300,114.169400 mock`）。
- **边界**：
  - **重启设备后测试提供者失效**，需要在卡片再次点“应用目标国家”；卡片会显示模拟 GPS 是否仍启用。
  - 部分 ROM/Android 版本的 `cmd location providers` 不支持 `add-test-provider`，此时同步结果给出失败原因，手动路径：开启“位置信息”，在**开发者选项 → 选择模拟位置信息应用**中选一个模拟定位工具，把坐标设为上表目标坐标（或实体位于目标国家）。
  - 应用**不修改真实 GPS 硬件**，不伪造 `Build.*`；关闭模拟用“移除模拟 GPS”按钮或重启。

### 2.4 设备指纹

- **当前值**：测试机硬件 `Build.MANUFACTURER/MODEL = Xiaomi 2304FPN6DC`，`Build.FINGERPRINT = Xiaomi/ishtar/ishtar:16/BP2A.250605.031.A3/OS3.0.308.0.WMACNXM:user/release-keys`；系统 locale `zh-CN`；TikTok 应用 locale 为空（跟随系统）。`LocationConsistencyReader` 实时读取这些值并在卡片“设备指纹”行展示。
- **目标值**：
  - **硬件/Build 指纹**：保持真机原值（配置层不改、不伪装成别的机型/系统）。
  - **TikTok 应用语言/地区**（设备指纹中可由应用影响的软件环境）：对齐 `TargetCountryProfile.locale`（en-US、zh-HK、ja-JP 等）。
  - **系统语言/地区**：默认建议手动改为目标语言/地区（例如 US → English (United States)）；系统级语言属于整机设置，应用默认不静默修改。v0.7.0 起可在目标卡片打开 **“同时切换系统语言/地区”**（默认关闭，整机生效），应用会保存切换前的系统语言列表并提供 **“恢复原系统语言/地区”** 按钮。
- **改动位置**：
  - `region/LocationConsistency.kt`：读取 Build 型号/指纹、系统 locale、TikTok 应用 locale（`LocaleManager.getApplicationLocales`，API 33+）。
  - `region/RegionViewModel.kt`：`syncTiktokApps()` 在 Android 13+ 用 `cmd locale set-app-locales <pkg> --locales <locale>` 设置 TikTok 应用级语言（测试机已验证从 `[]` 设为 `[en-US]` 并恢复）；默认不改系统语言。v0.7.0 新增 `syncSystemLocale()` / `restoreSystemLocale()`（开关默认关闭、保存 before、失败不阻断其他步骤）。
  - `RegionScreen.kt`：“设备指纹”行明确写“硬件不可配置层修改”“部分可对齐（手动/自动混合）”。
- **边界**：**设备指纹整体无法由 Clash 配置或 YAML 规则控制**。TikTok 还会看硬件型号、系统版本/ROM、Android ID、广告 ID、屏幕分辨率、账号历史等；本版本**不伪造**这些，也不清除 TikTok 数据/登录。系统语言默认需用户手动改；v0.7.0 起可开启整机语言自动切换并一键恢复（见 `SystemLocaleSync` 与 `docs/ACCEPTANCE.md` 第 18 节）；账号/设备风控无法由此功能保证绕过。

### 2.5 SIM 卡（保证与目标一致）

- **当前值**：测试机 SIM1（`subId=8`）当时的外部覆盖为 `sim_country_iso_override_string=jp`、`carrier_name_string=NTT docomo`（写入时间 2027-01-01T17:25:12；此前曾为 US / AT&T 与 CN / 中国电信未覆盖）。物理 SIM 仍是中国电信，覆盖只改系统识别。
- **目标值**：`profile.code` + `profile.defaultCarrier`（完整表见第 4 节）。无预设运营商的国家写国家码、运营商留空；不伪造实体 SIM。
- **改动位置**：
  - `region/RegionViewModel.kt`：`syncSims()` 读取 `CarrierConfigManager.getSimCards(app)`，对每个活动 SIM 调用 `CarrierConfigManager.setCarrierConfig(app, subId, code, carrier)`，随后回读 `SimCardInfo`。
  - `ui/screens/RegionScreen.kt`：`SimEditor` 初始国家码/运营商默认值改为 `targetCountry`（已有覆盖时保留当前值），手动“保存生效/还原”按钮不变。
- **实现方式**：沿用 0.2.0 已内嵌的 Nrfr 风格 CarrierConfigLoader 覆盖（需要特权服务；部分 OEM/双卡限制；重启后可能需重新应用）。不修改订阅文件、不修改本应用以外的数据文件。
- **边界**：无特权服务时步骤 2 手动选国家码与运营商；双卡需分别生效；覆盖后需**强停并重启 TikTok**（首选项/缓存可能保留旧区域）。

### 2.6 VPN 出口（保证与目标一致）

- **当前值**：0.3.0 没有按国家自动选节点；出口是“策略”页中 `select` 策略组的当前选择。测试机曾选中“🇭🇰香港01 官网:conyss.uk”（香港）。应用不查询该节点真实出口 IP 的国家。
- **目标值**：目标国家的节点。匹配规则见 `CountryNodeMatcher`：国旗 emoji（如 🇺🇸/🇭🇰/🇯🇵）+ 国家/代表城市的中英文别名；ASCII 别名需词边界（`US` 不匹配 `Russia`，但匹配 `US01`/`US-01`）。找不到时保持用户当前选择并提示。
- **改动位置**：
  - `region/data/TargetCountryProfiles.kt`：`TargetCountryProfile.nodeAliases` 与 `CountryNodeMatcher`、`CountryExitPlanner`。
  - `ui/MainViewModel.kt`：`applyTargetCountryExit(countryCode)` 查询内核 `queryProxies()`，以 `TikTokRules.targetGroup(config)` 为根组，只切 `Selector` 及其一层 `Selector` 子组（`ExitGroup`/`ExitSwitch`/`ExitPlan`），逐条 `MihomoEngine.changeProxy`；`refreshGroups()` 后提示匹配节点名。
  - `RegionScreen.kt`：“VPN 出口”行显示当前组 → 节点 vs 目标；状态为“节点名匹配（仍需验证）”“名称不匹配…”或“VPN 未连接”。
- **限制**：**必须已启动 VPN**（运行中才能调用 `changeProxy`）；若 TikTok 目标组是 `url-test`/`fallback` 而非 `select`，无法强制选节点，请到“策略”页手动选；节点名由订阅商命名，**不能证明真实出口**（可能标“美国”实为其他地区）。应用不新增出口 IP 探测/外部接口，避免联网与隐私面扩大；用户可在切换后用其信任的 IP 查询确认。`url-test` 子组自动按延迟选择，本版本不改它。

### 2.7 TikTok 路由规则（保持并确保生效）

- **当前值**：v0.3.0 的 `TikTokRules` 已有 20 个域名后缀（`tiktok.com`、`tiktokv.com`、`tiktokcdn.com`、`tiktokcdn-us.com`、`tiktokv.us`、`tiktokv.eu`、`tiktokw.us`、`ttwstatic.com`、`musical.ly`、`muscdn.com`、`byteoversea.com`、`byteoversea.net`、`ibytedtos.com`、`ipstatp.com`、`isnssdk.com`、`pstatp.com`、`snssdk.com`、`bytegsdk.com`、`bytedns.net`、`pangle.io`），插入第一条 `MATCH` 前，指向 `PROXY`（没有则首个 `select`）。
- **目标值/改动**：**不变**。v0.4.0 没有改 `TikTokRules.kt` 或自动补齐逻辑；订阅无 TikTok 规则时仍在导入/更新时自动补 20 条，已有规则不改写。
- **入口**：解锁页 **步骤 3** 的“为当前配置添加 TikTok 代理规则”仍可用；确保配置为“当前”、模式 `rule`/`global`，VPN 已连接。若订阅服务商已有自己的 TikTok 规则，目标国家切换只改它们指向的策略组所选出口，不重写域名列表。
- **为什么不能靠目标国家自动加更多规则**：TikTok 的域名/地区变体会变化，规则过多可能误代理其他字节系服务；保持公开的现有 20 条，并把策略组选择/出口作为变量处理。

### 2.8 GeoIP / GeoSite（仍用公开数据）

- **当前值/目标值**：`app/src/main/assets/geodata/{country.mmdb,geoip.dat,geosite.dat}` 来自 **MetaCubeX `meta-rules-dat`**（`latest`，published 2027-01-01T03:01:44Z；GPL-3.0-only）；`LICENSE.txt`、`NOTICE.txt` 随包；`MihomoEngine.ensureBundledGeoData` 在首次启动/重载时按 `.geo-data-revision=meta-rules-dat-2027-01-01` 复制到 `filesDir/mihomo`。
- **改动**：v0.4.0 不改资产、不改版本/hash；target-country 档案是静态公开国家元数据，与 GeoIP 数据相互独立。**不含个人订阅信息**（档案里只有国家码、时区、城市坐标、语言/地区标签、运营商预设、节点名别名）。
- **验证**：APK 内三个数据文件 SHA-256 仍须与 v0.3.0 相同（见 `docs/ACCEPTANCE.md` 第 12 节与 `THIRD_PARTY_NOTICES.md`）。

---

## 3. 目标国家切换说明

### 3.1 切换入口

- **解锁页顶部“目标国家”卡片**：下拉框列出全部 28 个预设国家（`US · 美国`、`HK · 中国香港`、`JP · 日本`…）。
- 选择后先保存目标到本地 DataStore（`target_country`），界面立即显示目标档案与“当前值 → 目标值”；**选择本身不会修改系统**，只有点 **“应用目标国家（同步设备与 VPN 出口）”** 才执行同步。这样用户可先确认再改整机时区/定位。
- 执行条件：
  1. 至少 **步骤 1 特权服务运行中**（`解锁`页显示“运行中”）；否则系统侧同步会跳过并在结果里提示启动服务（VPN 出口若已连接仍会尝试）。
  2. **VPN 已连接**才能自动切出口；未连接时提示启动后再点一次。
  3. TikTok 已安装（`com.zhiliaoapp.musically` 等）才能自动授权/设应用语言；未安装时只同步时区/模拟 GPS，并提示安装。
  4. 权限：内嵌特权服务已由用户完成无线调试配对/启动；本应用不绕过系统授权。

### 3.2 切换后各维度如何同步变化

| 维度 | 点“应用目标国家”后发生什么 | 需要条件 | 卡片/结果如何反映 |
| --- | --- | --- | --- |
| 时区 | 关闭自动时区，系统时区设为 `profile.timezone` | 特权服务运行；shell 有权限 | “时区”行当前值变为目标值并显示“已对齐”；结果列出 `时区 → <IANA>` |
| 定位权限 | 对每个已安装 TikTok 包 `pm grant` 精确+大致并设 appops | 特权服务 + TikTok 已安装 | “定位权限”行变“已授予（精确+大致）”；否则显示具体包缺失 |
| GPS 定位 | 定位总开关打开；注册 `gps`+`network` 测试提供者到 `profile` 坐标并启用 | 特权服务 + ROM 支持 `cmd location providers` | “GPS 定位”行显示“模拟已启用”；`detectMockGps` 通过 `dumpsys location` 查询。重启后变回“未启用” |
| 设备指纹 | Build 指纹不变；TikTok 应用语言设为 `profile.locale`；系统语言默认不动（v0.7.0 起开启开关时设为 `profile.locale` 并保存原值） | TikTok 已安装且 Android 13+（应用语言）；系统语言切换需特权服务与开关开启 | “TikTok 语言”显示 `locale`（应用级）；“系统语言/地区”行显示当前/目标（开启时计入自检 8 项）；“设备指纹”行显示真机 Build；同步结果含系统语言切换/原值 |
| SIM 卡 | 所有活动 SIM 的 CarrierConfig 覆盖为目标国家码 + 默认运营商名；无预设时仅国家码 | 特权服务 + 活动 SIM | “SIM 卡”行显示每个 SIM 当前国家码/运营商与“已覆盖/待覆盖”；结果逐卡列出 |
| VPN 出口 | 在 TikTok 目标组（`PROXY` 或首个 `select`）中按名称/旗帜匹配，切到一个 `Selector` 节点（或一层嵌套 select 子组） | VPN 运行中 + 存在名称匹配的 `select` 节点 | “VPN 出口”行更新为组 → 节点；状态“节点名匹配（仍需验证）”，否则“名称不匹配…可重试或手动选” |
| TikTok 规则 | 不新增/删除规则；若配置尚无 TikTok 规则，先走步骤 3 按钮或订阅自动补齐 | 当前配置可解析 | 步骤 3 显示“TikTok 规则已存在/尚未添加” |
| GeoIP/GeoSite | 不变（仍为内置公开数据） | 无 | 与 v0.3.0 相同 |

### 3.3 还原/撤销

- **移除模拟 GPS**：卡片上点击“移除模拟 GPS（恢复真实 / 网络定位）”，执行 `cmd location providers remove-test-provider gps` / `network`；重启设备也会自动移除测试提供者。
- **SIM 覆盖**：步骤 2 每张卡仍有“还原”按钮，恢复真实运营商配置。
- **时区**：同步会把“自动时区”关闭；若想恢复自动，到 **设置 → 日期和时间** 重新打开“自动设置时区”（或手动选回原时区）。应用不自动还原旧时区（避免覆盖用户其他选择）。
- **TikTok 应用语言**：系统设置 → 应用 → TikTok → 语言（若系统提供入口）或把系统语言改回；`cmd locale set-app-locales <pkg> --locales ''` 可清空应用级覆盖（仅高级用户/ADB）。
- **VPN 出口**：在“策略”页点任意成员即可改回；目标切换不写回 YAML。
- **目标国家**：下拉重新选择会立即更新目标档案（需再次点“应用”才会改系统）；本地 DataStore 仅存国家码，不含订阅信息。

---

## 4. 目标国家档案表（28 个预设；`TargetCountryProfiles`）

| 代码 | 目标时区 | 代表城市（候选坐标） | TikTok 应用语言 | SIM 默认运营商（无预设时仅国家码） |
| --- | --- | --- | --- | --- |
| CN | Asia/Shanghai | 上海 31.2304,121.4737 | zh-CN | China Mobile |
| HK | Asia/Hong_Kong | 香港 22.3193,114.1694 | zh-HK | CMHK |
| MO | Asia/Macau | 澳门 22.1987,113.5439 | zh-MO | CTM |
| TW | Asia/Taipei | 台北 25.0330,121.5654 | zh-TW | Chunghwa Telecom |
| JP | Asia/Tokyo | 东京 35.6762,139.6503 | ja-JP | NTT docomo |
| KR | Asia/Seoul | 首尔 37.5665,126.9780 | ko-KR | SK Telecom |
| US | America/New_York | 纽约 40.7128,-74.0060 | en-US | AT&T |
| GB | Europe/London | 伦敦 51.5074,-0.1278 | en-GB | EE |
| DE | Europe/Berlin | 柏林 52.5200,13.4050 | de-DE | T-Mobile DE |
| FR | Europe/Paris | 巴黎 48.8566,2.3522 | fr-FR | Orange FR |
| IT | Europe/Rome | 罗马 41.9028,12.4964 | it-IT | Telecom Italia |
| ES | Europe/Madrid | 马德里 40.4168,-3.7038 | es-ES | Movistar |
| PT | Europe/Lisbon | 里斯本 38.7223,-9.1393 | pt-PT | —（仅国家码） |
| RU | Europe/Moscow | 莫斯科 55.7558,37.6173 | ru-RU | MTS |
| IN | Asia/Kolkata | 新德里 28.6139,77.2090 | en-IN | Reliance Jio |
| AU | Australia/Sydney | 悉尼 -33.8688,151.2093 | en-AU | Telstra |
| NZ | Pacific/Auckland | 奥克兰 -36.8485,174.7633 | en-NZ | —（仅国家码） |
| SG | Asia/Singapore | 新加坡 1.3521,103.8198 | en-SG | Singtel |
| MY | Asia/Kuala_Lumpur | 吉隆坡 3.1390,101.6869 | ms-MY | Maxis |
| TH | Asia/Bangkok | 曼谷 13.7563,100.5018 | th-TH | AIS |
| VN | Asia/Ho_Chi_Minh | 胡志明市 10.8231,106.6297 | vi-VN | Viettel Mobile |
| ID | Asia/Jakarta | 雅加达 -6.2088,106.8456 | id-ID | Telkomsel |
| PH | Asia/Manila | 马尼拉 14.5995,120.9842 | en-PH | Globe Telecom |
| CA | America/Toronto | 多伦多 43.6532,-79.3832 | en-CA | Bell Mobility |
| MX | America/Mexico_City | 墨西哥城 19.4326,-99.1332 | es-MX | Vivo |
| BR | America/Sao_Paulo | 圣保罗 -23.5505,-46.6333 | pt-BR | Vivo |
| AR | America/Argentina/Buenos_Aires | 布宜诺斯艾利斯 -34.6037,-58.3816 | es-AR | —（仅国家码） |
| ZA | Africa/Johannesburg | 约翰内斯堡 -26.2041,28.0473 | en-ZA | —（仅国家码） |

**说明**：
- 表中每个国家是**一个确定性默认值**，不是该国全部时区/城市。多时区国家默认城市见上（US=纽约、CA=多伦多、AU=悉尼、BR=圣保罗、RU=莫斯科）；若你在其他城市且需要本地附近视频，可手动在系统设置改时区，并在开发者选项/模拟位置工具里改成该城市坐标（本版本 UI 不提供自定义坐标输入）。
- `nodeAliases` 额外包含每个国家的若干代表城市及中英文名（如 US 含洛杉矶、旧金山、西雅图、纽约等），用于匹配订阅节点名；**只是命名字符串匹配**，不是 IP 地理查询。

---

## 5. 手动设置项（配置层 / 自动路径无法覆盖时）

| 项 | 为什么不能自动/配置层控制 | 手动操作（无需 ADB 的路径） |
| --- | --- | --- |
| 系统语言/地区 | 整机语言属于系统设置；默认只设 TikTok 应用语言（Android 13+）。v0.7.0 起可开启“同时切换系统语言/地区”（整机生效、默认关闭）；无特权服务/开关关闭/失败时需手动 | **已开启自动切换且需手动时**：设置 → 系统 → 语言和输入法 → 语言（添加目标语言并置顶），或回到解锁页用“恢复原系统语言/地区”；未开启时同上手动设置；地区可在同样位置调整 |
| 时区（无特权服务/命令被拒） | 需要系统权限；Clash YAML 无时区字段 | 设置 → 日期和时间 → 关闭“自动设置时区” → 选择目标时区（表 4） |
| 定位权限（无特权服务） | TikTok 的权限归系统/TikTok 管 | 设置 → 应用 → TikTok → 权限 → 位置 → 使用期间允许 + 精确位置 |
| GPS 定位（无特权服务/ROM 不支持测试提供者） | 普通应用不能写系统 GPS | 打开“位置信息”；若不在目标国家，开发者选项 → 选择模拟位置信息应用（用可信模拟定位工具设坐标到表 4），或实体位于目标国 |
| 设备硬件/Build 指纹 | 由硬件和 ROM 决定；本应用不伪造 | 无（保持真机）；若必须改需 root/Xposed 等工具，本版本不提供，也不承诺有效 |
| VPN 出口（无匹配节点/组非 select/未启动 VPN） | 运行时选择由内核/用户决定；应用不探测真实出口 IP | **策略**页选目标国家的节点；或改订阅配置让 `PROXY`/目标组包含该国节点并重启 VPN |
| TikTok 登录/账号地区/缓存 | 账号与服务端风控、应用数据 | 强停并重新打开 TikTok；必要时在系统设置清除缓存/数据并重新登录（会丢本地草稿等，需用户自行确认） |
| 无线调试配对 / 特权服务启动 | Android 系统授权，不可绕过 | **解锁**页步骤 1：通知配对 → 启动特权服务；Android 11 以下非 root 需电脑 ADB |

**高级/测试用 shell 命令（可选；需要 shell UID 2000 或 root）**：

```sh
# 时区（先关闭自动）
settings put global auto_time_zone 0
cmd alarm set-timezone Asia/Hong_Kong

# TikTok 应用语言（Android 13+；清空用 --locales ''）
cmd locale set-app-locales com.zhiliaoapp.musically --locales en-US

# 定位权限
pm grant com.zhiliaoapp.musically android.permission.ACCESS_FINE_LOCATION
pm grant com.zhiliaoapp.musically android.permission.ACCESS_COARSE_LOCATION

# 模拟 GPS（gps + network；uid 为执行命令的 uid，shell=2000）
appops set 2000 android:mock_location allow
cmd location set-location-enabled true
cmd location providers remove-test-provider gps
cmd location providers remove-test-provider network
cmd location providers add-test-provider gps --requiresSatellite --supportsAltitude --supportsSpeed --supportsBearing
cmd location providers add-test-provider network --requiresNetwork
cmd location providers set-test-provider-enabled gps true
cmd location providers set-test-provider-enabled network true
cmd location providers set-test-provider-location gps --location 22.3193,114.1694 --accuracy 30
cmd location providers set-test-provider-location network --location 22.3193,114.1694 --accuracy 50
# 移除
cmd location providers remove-test-provider gps
cmd location providers remove-test-provider network
```

以上命令只在应用内由特权服务执行（经 Shizuku `newProcess`）；不进入应用日志、不包含订阅凭据。

---

## 6. 文件清单（本次改动落点）

| 文件 | 改动 |
| --- | --- |
| `app/src/main/java/.../region/data/TargetCountryProfiles.kt` | 新增：28 国 `TargetCountryProfile`、`CountryNodeMatcher`、`ExitGroup/ExitSwitch/ExitPlan`、`CountryExitPlanner` |
| `app/src/main/java/.../region/LocationConsistency.kt` | 新增：`TIKTOK_PACKAGES`、`TiktokAppInfo`、`LocationConsistencySnapshot`、`LocationConsistencyReader`（读时区/locale/权限/定位开关/Build） |
| `app/src/main/java/.../region/carrier/PrivilegedShell.kt` | 新增：经 Shizuku binder 执行 shell（复用既有授权，无新增外部权限） |
| `app/src/main/java/.../region/RegionViewModel.kt` | `RegionUiState` 新增目标字段；`selectTargetCountry`、`applyTargetCountry`、`runTargetSync`、`syncSims/syncTimezone/syncTiktokApps/syncLocationAndGps`、`detectMockGps`、`removeMockGps`、`refreshConsistency` |
| `app/src/main/java/.../data/SettingsStore.kt` | `AppSettings.targetCountry`（DataStore key `target_country`）与 `setTargetCountry()`；仅本地保存 |
| `app/src/main/java/.../ui/MainViewModel.kt` | `applyTargetCountryExit()`：按目标国家在 TikTok 目标策略组中选择名称匹配的节点 |
| `app/src/main/java/.../ui/screens/RegionScreen.kt` | 新增 `TargetCountryCard`、`ConsistencyLine`；SIM 默认值跟随目标；接入“应用/移除模拟 GPS”与结果展示 |
| `app/src/main/AndroidManifest.xml` | 新增 3 个 TikTok 包的 `<queries>`（Android 11+ 包可见性；不申请 `QUERY_ALL_PACKAGES`） |
| `app/src/test/java/.../region/TargetCountryProfilesTest.kt` | 新增 10 项单测：档案完整性/合法性、匹配规则、出口切换计划（直接/嵌套/非 select/无匹配/优先当前子组） |
| `docs/TARGET_COUNTRY.md` | 本文档：按维度当前值→目标值、实现方式、手动边界、切换说明、国家档案 |
| `README.md`、`docs/ACCEPTANCE.md`、`release/RELEASE_NOTES_v0.4.0.md`、`release/SHA256SUMS`、`app/build.gradle.kts` | 版本升级/发布说明/验收记录（构建后填实际 APK 字节数、SHA-256、测试数） |

**隐私与发布内容**：
- 国家档案与 `TARGET_COUNTRY` 都是公开/本地静态数据；目标国家仅保存在本机 DataStore，不上传。
- 没有把你的订阅 URL、节点、API Key、`keystore.properties`、`release.jks` 写入代码/文档/资源；发布仍由 `.gitignore` 排除密钥文件。
- GeoIP/GeoSite 仍为 MetaCubeX 公开数据（GPL-3.0-only），SHA-256 见 `THIRD_PARTY_NOTICES.md`；`release/SHA256SUMS` 只含发布 APK 的哈希。
