# Clash Vergepocket for Android v0.12.0

P2 设备指纹边界：设置页新增 **“设备指纹（默认不伪造）”** 只读卡片，展示真机 Build 指纹、型号、系统语言/时区、TikTok 应用语言读取结果，以及可选“整机系统语言/地区”实验的开启状态与恢复方式。默认不改写 `Build.MANUFACTURER/MODEL/FINGERPRINT`；不新增权限或依赖。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增

### P2：设备指纹只读快照与实验边界

- 设置页新增 **“设备指纹（默认不伪造）”** 卡片（在 TikTok 连接诊断后、诊断信息前）：
  - 设备型号/代号与 Android 版本；
  - 真机 `Build.FINGERPRINT` 原值；
  - 系统语言/地区、当前时区及自动时区开关；
  - 已安装 TikTok 包的应用语言读取结果；读不到时明确显示“未读取（受系统权限/版本限制）”，不再误报“跟随系统”；
  - 可选“整机系统语言/地区”实验是否开启（默认关闭），并说明可在“解锁”页一键恢复；
  - 策略说明：Build 指纹/型号/设备代号保持真机原值，本应用不改写；Android ID、广告 ID 等未改动；若未来模拟 Build，会在卡片标注“模拟”并可还原。
- 本轮实验范围为路由图既有定义：**语言/地区/时区对齐扩展**（整机系统语言/地区 + 时区 + TikTok 应用语言），不是伪造硬件指纹。整机语言实验仍默认关闭，可恢复；TikTok 应用语言/时区/模拟 GPS/运营商覆盖由“应用目标国家”同步。

### 修复

- `MainViewModel` 现在持续订阅 DataStore 的 `settings` 流。此前只在启动时读取一次，在“解锁”页更改“同时切换系统语言/地区”或目标国家后，返回首页/设置仍可能看到旧值；现在设置页指纹卡片的实验开关状态会即时更新。
- Android 13+ 查询**其他应用**的应用级语言需要签名/安装器权限 `android.permission.READ_APP_SPECIFIC_LOCALES`（普通应用通常没有）。`LocationConsistencyReader` 现在区分“未单独设置”和“无法读取”，并新增 `TiktokAppInfo.appLocaleKnown` 标记。
  - 指纹卡显示 `未读取（受系统权限/版本限制）`；
  - “解锁”页的 TikTok 语言一致性在无法读取时显示“无法读取（系统限制）”，不再拿系统语言代替应用语言并误报已对齐。
  - 本版**未新增** `READ_APP_SPECIFIC_LOCALES` 权限；应用内设置 TikTok 应用语言仍通过现有特权 shell `cmd locale set-app-locales`。

### 测试

- 新增 `DeviceFingerprintReportTest` 2 项：
  - 真机型号/Build 指纹原样展示，系统语言/时区、TikTok 语言（可读取/未知/未单独设置）与实验开关状态分区正确；
  - 未安装 TikTok 时显示“未检测到已安装的 TikTok 包”，实验默认关闭。
- 全量单测：**17 套件 / 104 项全部通过**，0 失败/错误/跳过。
- 无新增运行时权限、无新增第三方依赖；GeoIP/GeoSite 仍为公开 MetaCubeX 数据且大小不变。

## 真机验证（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 覆盖安装 versionCode 15 成功。
- 设置页“设备指纹（默认不伪造）”显示：
  - `设备：Xiaomi 2304FPN6DC`
  - `Android 17（SDK 37）`
  - `Build 指纹：Xiaomi/ishtar/ishtar:17/CP2A.260605.016/OS4.0.2.0.XMACNXM:user/release-keys`（真机 `Build.FINGERPRINT`）
  - 系统语言/地区、时区、自动时区状态与当前系统实际值一致（测试中解锁页自动恢复目标 US 后为 `America/New_York`、自动时区关；收尾已恢复 Asia/Shanghai + 自动时区）。
  - `TikTok 应用语言：· com.ss.android.ugc.trill：未读取（受系统权限/版本限制）`。设备上通过特权 shell 的 `cmd locale get-app-locales` 可读到 `[en-US]`，普通应用进程经 `LocaleManager.getApplicationLocales(pkg)` 读取受限；卡片不再误显示“未单独设置”。
- 在“解锁”页打开“同时切换系统语言/地区”后返回设置，卡片显示 `整机系统语言/地区实验：已开启`；再关闭并返回设置，卡片显示 `未开启（默认）`，证明主界面设置状态会随 DataStore 更新。
- 本版未应用新的整机语言；系统语言仍为 `zh-CN`。观察到的时区/自动时区变化来自“解锁”页已有的目标国家自动恢复路径；收尾已恢复设备。
- 收尾：强停应用，无 VPN/7890/app pid；时区 Asia/Shanghai、自动时区开、系统语言 zh-CN、TikTok 应用语言清空、mock GPS 提供者 0、锁屏恢复、Sogou 输入法。

## 已知边界

- **仍不模拟硬件设备指纹**：`Build.MODEL/FINGERPRINT`、Android ID、广告 ID 等不伪造；本版只把实验范围与当前真机值展示清楚。未来若模拟 Build，需在 UI 标注“模拟”并可还原。
- TikTok 应用级语言通过 `LocaleManager` 读不到（Android 13+ 需要签名/安装器权限）；本版选择不新增权限，改为如实显示“未读取”。如需精确展示，可用特权 shell 查询，或在未来单独申请权限。
- 可以一键盘恢复的是“整机系统语言/地区”（解锁页），不会撤销 TikTok 应用语言/时区/模拟 GPS/运营商覆盖；这些由目标国家应用流程管理。
- 既有未验证项不变：v0.9.1 DNS 抓包/纯 IPv6/其他 OEM、TikTok “附近”、实体相机二维码、Android 13 以下系统语言、中英日 UI、多 OEM 兼容矩阵。
- 日本线路变差时的“严格同国健康池/无日本时只暂停 TikTok”出口守护仍未实现。

## 发布校验

- APK：`clash-vergepocket-for-android-0.12.0-release.apk`
- 大小：**76,759,667 字节**（约 73.2 MiB）
- SHA-256：`919bd5a8003407f416498cb594c701293ff32db2ae2c0486b9d9049f1af06106`
- 签名证书 SHA-256：`1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`
- versionCode / versionName：**15 / 0.12.0**
- minSdk 26 / compileSdk 36 / targetSdk 35；AAR 与内核来源同 v0.11.0，GeoIP/GeoSite 数据大小不变。
- 同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 23 节与 `docs/ROADMAP.md`。
