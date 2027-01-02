# Clash Vergepocket for Android v0.14.0

P2 收尾：**OEM 兼容性自检/兼容矩阵**，以及**把解锁页定位一致性判定从 UI 抽成纯逻辑并加单测**。本版不声称其他 OEM 已通过真机回归：真实设备仍只有 Xiaomi 13 Ultra / Android 17；OPPO/OnePlus、三星、Pixel、华为/荣耀、vivo/iQOO 的条目是明确的“未实测”提示与待回归清单。设置页新增“OEM 兼容性提示（只读）”卡片，读取本机厂商/品牌与 Android API 级别，不上传信息、不新增权限。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增

### P2：OEM 兼容性矩阵与设置页自检

- 新增 [docs/OEM_COMPATIBILITY.md](../docs/OEM_COMPATIBILITY.md)：
  - 记录唯一真机回归环境（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）与已验/未验内容；
  - 按厂商族列出无线调试/内嵌后端、CarrierConfig 覆盖、后台/通知等风险提示；**所有非 Xiaomi 行明确标记“未实测”**；
  - 给出新 OEM 的 11 步真机回归清单和已知限制。
- 新增 `region/OemCompatibility.kt`：
  - 仅依据 `Build.MANUFACTURER` / `Build.BRAND` 与 Android API 级别，映射 Xiaomi/Redmi/POCO、OPPO/OnePlus/realme、Samsung、Google/Pixel、HUAWEI/HONOR、vivo/iQOO 与其他厂商；
  - 生成 4 条只读提示：实测范围、无线调试配对（Android 11 以下自动提示需要电脑 ADB）、CarrierConfig 与运营商覆盖、后台与通知；
  - 无网络、无权限、无隐藏 API 探测；明确说明其他 OEM 未实测。
- 设置页（设备指纹卡片与诊断信息卡片之间）新增 **“OEM 兼容性提示（只读）”** 卡片，展示本机 `MANUFACTURER`/`BRAND`、归属厂商族和上述提示；支持既有的中英日显示层翻译。
- `OemCompatibilityTest` 3 项：厂商识别/未知回退、Xiaomi 已验证范围与 SIM 提示、Android 11 以下与 BBK/Samsung/未知厂商提示。

### 架构拆分：一致性评估移出 UI

- 新增 `region/RegionConsistency.kt`：纯 Kotlin 的 `RegionConsistencyEvaluator.evaluate(...)`，输入目标档案、本机一致性快照、系统语言同步开关、SIM 列表、VPN 策略组/节点、出口匹配结果与 `ExitProbeView`，返回 9 条 `ConsistencyCheck` 与 `alignedCount` / `alignmentTotal`：
  - 时区、系统语言/地区（仅开启自动切换时计入）、TikTok 语言（读不到时不计“已对齐”）、定位权限、GPS、SIM、VPN 出口、出口 IP、设备指纹（只展示，不计入对齐数）；
  - 不依赖 Compose/Android API，可在 JVM 直接单测。
- `RegionScreen.kt` 删除约 140 行内联判定/文案拼装，改为调用求值器并把结果映射到原有 `ConsistencyLine`；修复汇总颜色条件原先硬编码 `alignedCount == 7` 的问题，改为与 `alignmentTotal` 比较。
- `RegionConsistencyTest` 3 项：系统语言同步开启时 9 条中 8 条计入且全部对齐、关闭时不计系统语言且 TikTok 语言读取受限显示“无法读取（系统限制）”、出口探测 busy/error 状态。
- 说明：`RegionViewModel` 仍是 `AndroidViewModel`，完整依赖注入/拆分与 Compose/Robolectric UI 测试仍是后续项；本版完成的是最重的内联判定提取与可测边界。

### 词典/本地化

- 同步扩展中英日显示词典：新增 OEM 卡片与提示等 26 个源模板（当前词典每语言 1143 条，源模板 1138 条，另保留 5 条旧键）；关键 OEM 术语、厂商族名与注释入口做了人工校正，其余为构建期机器翻译初稿。
- 既有中文/English/日本語切换、`LocalizedText` 显示层与 VPN 通知本地化不变；本版未新增权限/依赖。

## 真机验证（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 安装 versionCode 17 成功；设置页滚动到 **“OEM 兼容性提示（只读）”**：
  - 显示 `厂商：Xiaomi Xiaomi · 归属：小米 / Redmi / POCO（MIUI / HyperOS）`；
  - 显示 `实测范围`、`无线调试配对`、`CarrierConfig 与运营商覆盖`、`后台与通知`；小米 CarrierConfig 提示引用本机已验证的 SIM1 US/AT&T 写入，后台提示给出 MIUI/HyperOS 自启动/电池优化/前台通知建议；
  - 提示底部引用 `docs/OEM_COMPATIBILITY.md`，声明只读本机厂商信息不上传。
- “解锁”页重构后正常打开并显示 9 项判定；`自检：6 / 7 项已对齐`（当前 `syncSystemLocale=false`，系统语言不计入；出口 IP 未检测），配色/重新检查按钮正常；无崩溃。
- OEM 提示文案仅在中文界面设备查看；英文/日文新增词条由 `UiTranslatorTest` 词典/占位符一致性和既有语言切换覆盖，未逐条在真机英文 OEM 卡上复核。
- 测试后停止 VPN（`tun0`/7890/app pid 清零）、强停应用；恢复 `locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai、自动时区开、TikTok 应用语言清空、mock GPS 0；应用界面语言保持“跟随系统”；仓库 clean。

## 已知边界

- **多 OEM 真机只验证了 Xiaomi 13 Ultra**；OPPO/OnePlus/三星/Pixel/华为/荣耀/vivo/iQOO 等未实测，矩阵中的提示不等价于“支持”，CarrierConfig 隐藏 API 与 OEM SPN 行为仍需真实设备确认。
- OEM 自检只读 `Build`/SDK，不探测 ROM 当前是否真的允许 CarrierConfig；无网络/无权限/不上传。
- Android 11 以下无线调试配对、无 GMS、纯 IPv6 网络等场景仍只在文档/逻辑/单元测试层面覆盖；重启后无线调试/后端/VPN 自动恢复仍是 best-effort，未做完整重启链路真机回归。
- `RegionViewModel` 仍含 Android 依赖，未完成依赖注入与 Compose/Robolectric UI 测试；本版抽取的是一致性纯逻辑。
- 机器翻译初稿未做完整母语审校；既有中英日边界（系统弹窗仍随系统语言、VPN 通知需重建才更新语言、用户内容不翻译等）不变。
- v0.9.1 网络隐私验证（tcpdump/DNS 抓包、纯 IPv6、其他 OEM、DNS 防泄露默认开启评估）、可选定时刷新/到期提醒、TikTok “附近”、实体相机二维码、日本线路出口健康守护仍未完成/未确认。

## 发布校验

- APK：`clash-vergepocket-for-android-0.14.0-release.apk`
- 大小：**76,881,455 字节**（约 73.3 MiB；比 v0.13.0 增加约 16.7 KB，来自 OEM/一致性逻辑与新增词典）
- SHA-256：`6026b4ae4f1ce8bb509da1c909dc81b89fd6786676bea260ead72413f6c0e5ed`
- 签名证书 SHA-256：`1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`
- versionCode / versionName：**17 / 0.14.0**
- 单测：**20 套件 / 115 项全部通过**（0 失败/错误/跳过）
- minSdk 26 / compileSdk 36 / targetSdk 35；未新增权限/依赖；GeoIP/GeoSite 大小不变（country.mmdb 7,671,268 / geoip.dat 16,876,236 / geosite.dat 4,410,457 字节；system-locale.dex 2,704 字节）。
- 同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 25 节与 `docs/OEM_COMPATIBILITY.md`。
