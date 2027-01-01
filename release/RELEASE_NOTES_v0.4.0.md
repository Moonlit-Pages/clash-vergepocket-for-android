# Clash Vergepocket for Android v0.4.0

目标国家定位一致性 + 扫描二维码导入订阅。用户可在解锁页切换目标国家，一键对齐时区、TikTok 语言、定位权限、模拟 GPS、SIM 国家与 VPN 出口；在配置页可扫描订阅二维码导入。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr、JourneyApps 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 升级亮点

### 1. 目标国家定位一致性（解锁页）
- 解锁页顶部新增“目标国家”卡片，内置 28 个国家档案（CN/HK/MO/TW/JP/KR/US/GB/DE/FR/IT/ES/PT/RU/IN/AU/NZ/SG/MY/TH/VN/ID/PH/CA/MX/BR/AR/ZA）。
- 选择目标国家 → 点“应用目标国家（同步设备与 VPN 出口）”，应用会尽力对齐：
  - **SIM 覆盖**：所有活动 SIM 的 CarrierConfig 国家码 + 默认运营商（如 JP → NTT docomo、HK → CMHK、US → AT&T；无预设国家仅国家码）。
  - **系统时区**：关闭自动时区，设为档案时区（JP → Asia/Tokyo、HK → Asia/Hong_Kong、MO → Asia/Macau）。
  - **TikTok 应用语言**（Android 13+）：经特权 shell 设为档案 locale（JP → ja-JP）。
  - **定位权限**：授予已安装 TikTok 包的精确 + 大致位置权限。
  - **模拟 GPS**：用系统测试提供者 `gps` + `network` 定位到目标城市坐标（JP 东京 35.6762,139.6503；HK 22.3193,114.1694；MO 22.1987,113.5439）。
  - **VPN 出口**：在 TikTok 使用的策略组（优先 `PROXY`，否则首个 `select`）中按国旗 emoji / 中英文国家与城市别名匹配并切换到目标节点；支持一层嵌套 select 组。
- 卡片逐项显示“当前值 → 目标值”与“已对齐/待同步”，同步结果会列出每一步成功/失败原因；可“移除模拟 GPS（恢复真实 / 网络定位）”。
- 说明：该功能依赖**内嵌特权服务**（步骤 1 启动）和 **VPN 已连接**（出口切换）；系统语言与硬件 Build 指纹不自动修改（手动项见 `docs/TARGET_COUNTRY.md`）。

### 2. 扫码导入订阅（配置页）
- “配置”页“添加配置”新增 **“扫码导入订阅（二维码）”** 按钮：打开相机扫码（`zxing-android-embedded`），相机权限按需申请（`CAMERA`，相机非必需硬件特性）。
- 支持二维码内容：
  - `https://…` / `http://…` 订阅链接（公网仍要求 HTTPS，本地/私网可用 HTTP）；
  - `clash://install-config?url=…`（也支持 `clashmeta://`、`mihomo://`；URL 可百分号编码；可选 `name` 参数作为配置名）。
- 扫描后自动走现有“订阅 URL 导入”流程：下载 → 校验 → 无 TikTok 规则时自动补充 20 条规则 → 保存并打开配置；不显示或记录订阅 URL 到日志。
- 失败（二维码内容不是订阅地址、下载失败、校验失败）不会创建配置；相机不可用/权限被拒时提示，可改用手动“订阅 URL 导入”。

### 3. 一并修复与改进
- 修复 Android 11+ 包可见性：Manifest 仅声明 3 个 TikTok 包的 `<queries>`（不申请 QUERY_ALL_PACKAGES），使目标国家助手可检测已安装 TikTok、授予定位权限与设置应用语言。
- 新增经 Shizuku 执行只读/设置 shell 的小工具（`PrivilegedShell`）：正确处理 Shizuku 远程进程退出码（shell 内退出码标记，避免 `process hasn't exited` 误报）。
- 复用已有特权服务；无新增危险权限（仅 CAMERA 为可选扫码权限）。
- 目标国家仅保存在本机 DataStore（国家码），不上传；GEOIP/GEOSITE 仍为 MetaCubeX 公开数据，未改。

## 验证摘要

- **单元测试**：10 个套件 **76 项，0 失败、0 错误、0 跳过**（新增 `SubscriptionQrTest` 6 项、`TargetCountryProfilesTest` 10 项）。
- **构建**：`:app:testDebugUnitTest :app:assembleRelease` 成功（3 分 24 秒，含 zxing 依赖解析）；`apksigner` 证书与 v0.3.0 相同；versionCode 5 / versionName 0.4.0。
- **真机（Xiaomi 13 Ultra，Android 16 / HyperOS 3.0）**：
  - 目标国家 **HK** 应用成功：SIM1 → HK · CMHK、时区 → Asia/Hong_Kong（自动时区关）、TikTok 应用语言 → zh-HK、定位权限已授予、系统定位开、gps+network 模拟坐标 22.3193,114.1694、VPN 出口节点名匹配香港并切换。
  - 切换到 **MO** 应用成功：时区 → Asia/Macau、语言 → zh-MO、SIM1 → MO · CTM、模拟坐标 22.1987,113.5439；无澳门节点时卡片提示“名称不匹配，可重试或手动选”。
  - **JP** 一致性测试成功：时区 → Asia/Tokyo、TikTok 语言 → ja-JP、SIM1 → JP · NTT docomo、模拟 GPS 35.6762,139.6503（gps+network 均显示 mock）、定位权限已授予、系统定位开、VPN 出口从台湾节点切换到「🇯🇵日本01-Netflix丨OpenAI」（节点名匹配，实际出口 IP 仍需用户确认）。
  - 扫码入口：配置页按钮显示正常；点击后打开 `CaptureActivity`，CAMERA 权限已授予，扫码提示“扫描订阅二维码”与相机预览正常。
- **尚未在真机验证**：用真实摄像头解码一张订阅二维码（需在实体设备前展示真实二维码）；扫描相册图片；各 OEM 的 `cmd location` 兼容性；TikTok 实际视频播放/“附近”推荐。扫码 URL 解析器已由 6 项单测覆盖。
- 测试期间在测试机发现并修复：TikTok 包不可见导致“未检测到 TikTok”；Shizuku 远程 `Process.waitFor(timeout)`/`exitValue()` 误报 `process hasn't exited` 导致时区/语言/权限/GPS 误判失败。最终构建均复测通过。

## 安装与首次使用

1. 下载并安装 `clash-vergepocket-for-android-0.4.0-release.apk`（与旧版同签名可覆盖升级；首次需允许“未知来源”，扫码时需允许相机权限）。
2. 打开“配置” → **扫码导入订阅（二维码）**（或“订阅 URL 导入”/“导入 YAML 文件”），导入后把配置设为“当前”。
3. 回首页“启动代理”，允许 VPN；内置 GeoIP/GeoSite 自动部署。
4. 需要 TikTok 区域一致性：打开“解锁”页 → 步骤 1 启动内嵌特权服务（无线调试配对仍需用户完成）→ 顶部“目标国家”选择目标国家 → **应用目标国家（同步设备与 VPN 出口）**。查看“同步结果”和卡片逐项状态；需要时手动调整系统语言、到“策略”页选择真正位于目标国家的节点。
5. 自行安装并登录正版 TikTok；强停后重新打开（必要时清缓存/重登）。

## 手动项与限制（详见 docs/TARGET_COUNTRY.md）

- 目标国家同步的时区、TikTok 语言、定位权限、GPS、SIM 覆盖依赖**内嵌特权服务运行**；VPN 出口切换要求 **VPN 已连接**。
- **系统语言/地区** 需手动（设置 → 系统 → 语言和输入法）；应用只设 TikTok 应用语言（Android 13+）。
- **硬件 Build 指纹** 保持真机原值，不伪造；应用不承诺绕过设备指纹风控。
- **模拟 GPS** 使用系统测试提供者，重启设备后需重新应用；不支持 `cmd location providers` 的 ROM 会提示失败并可手动改用模拟位置应用。默认每国一个代表城市/时区（多时区国家如 US=纽约、CA=多伦多、AU=悉尼、BR=圣保罗、RU=莫斯科）。
- **节点名称/旗帜匹配** 只基于订阅命名，不能证明实际出口 IP；应用不查询出口 IP 国家（已在路线图 P0）。
- **TikTok 实际视频播放与“附近”推荐未端到端验证**：账号、地区、语言/时区、定位、IP 与风控共同决定；一致性仅为必要条件，不是保证。
- 扫码：真实相机解码订阅二维码未在本轮真机完成（入口/权限/相机预览已验证，6 项单测覆盖内容解析）；不支持从相册选图（路线图 P0）。
- 已知未修：个别失败状态下“停止代理”后 `127.0.0.1:7890` 监听可能残留（沿用 v0.3.0 已知问题，路线图 P0）。
- `rule-providers` / 顶层 `geox-url` 指向的远程文件仍按配置联网；网络不可达可能影响启动或规则。
- 订阅地址可能含令牌：仅保存在本机；二维码内容只在内存中解析，不写入日志/发布物；发布仓库不含任何真实订阅 URL、API Key 或签名密钥。
- GeoIP/GeoSite 仍为 MetaCubeX `meta-rules-dat` 公开数据（GPL-3.0-only），未改。

## 校验值

| 项目 | 值 |
| --- | --- |
| APK 文件 | `clash-vergepocket-for-android-0.4.0-release.apk` |
| 大小 | **76,669,777 字节**（约 73.1 MiB） |
| SHA-256 | `2ffc2bf5bb22416c960283d4c8d65d1851cb54e25e6d001e756844808538d27b` |
| 签名证书 SHA-256 | `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`（与 v0.2.1/v0.3.0 同证书） |
| versionCode / versionName | 5 / 0.4.0 |
| minSdk / targetSdk / compileSdk | 26 / 35 / 36 |
| 新增权限 | `CAMERA`（可选扫码）；`<uses-feature camera required=false>`；TikTok `<queries>` 包可见性（非权限） |

同一 Release 附带 `SHA256SUMS` 与发布说明。详细验收见 `docs/ACCEPTANCE.md` 第 13 节，目标国家逐维度清单见 `docs/TARGET_COUNTRY.md`，后续迭代见 `docs/ROADMAP.md`。
