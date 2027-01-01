# Clash Vergepocket for Android v0.6.0

P1/P2 增量版：订阅下载失败重试、重启后自动恢复完整目标国家系统同步、订阅流量/到期信息、只读诊断信息卡。系统语言自动化、中英日多语言、可选设备指纹实验与多 OEM 矩阵仍在路线图中。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增

### P1：重启后自动恢复完整目标系统同步

- 解锁页在特权服务可用且上次已写入模拟 GPS 的前提下，检测到 `gps`/`network` 测试提供者丢失（如重启后）时，不再只补回 GPS，而是重新执行一次完整的目标国家系统同步：SIM 运营商覆盖、系统时区、TikTok 应用语言、定位权限与模拟 GPS；同步结果前缀为 **“已自动恢复目标国家系统同步（目标 XX · 名称）”**。
- 修复桥接尚不可用时只重置标记、不再重试的问题：服务快照显示运行后，每次状态轮询在 `ensureBridge()` 就绪时重试恢复；修复自动恢复调用 `runTargetSync()` 与外层 `OperationState.begin()` 重复占用导致“另一个区域配置操作正在进行”的真机缺陷。
- 仍不会静默启动特权服务：重启后需打开解锁页并启动服务；移除模拟 GPS 后不再自动恢复。系统语言/地区与硬件 Build 指纹仍保持手动/真机原值。

### P1：订阅下载健壮性

- `downloadSubscription()` 对 HTTP 429、5xx 及网络异常自动重试一次；400/401/403/404 等非重试状态立即失败并给出 HTTP 状态码，不泄露订阅 URL 或 token。
- 下载大小上限（约 1 MB）与 HTTPS/本机 HTTP 校验保持不变。

### P2：订阅流量与到期信息

- 新增 `SubscriptionUserInfo` 与 `SubscriptionInfoFormat`：解析订阅响应头 `subscription-userinfo`（`upload`/`download`/`total`/`expire`），归一化 0 值，空/无有效字段返回 null。
- 导入订阅与“更新订阅内容”时保存流量/到期数字到 `ProfileMeta.subscription`（仅数字，不含 URL/token）；配置页的订阅卡片显示已用、总量、剩余与到期摘要；后续普通编辑/对话写入配置默认保留已有订阅信息。
- 仍为手动刷新，不含定时刷新；未提供该响应头的订阅显示为空。

### P2：只读诊断信息卡

- 设置页新增 **“诊断信息（只读）”** 卡片与 **“复制诊断信息”**：版本、内核版本、Android/设备 Build、目标国家与模拟 GPS 期望、首次设置向导状态、当前配置名称/来源、订阅流量/到期摘要。
- 明确不含订阅 URL、API Key、节点地址与登录信息；不写入日志、不上传。

## 质量与验证

- 单测 **13 个套件 / 90 项，0 失败 / 0 错误 / 0 跳过**；新增 `SubscriptionInfoTest` 3 项（完整头解析、空/无效头、摘要格式化）与 `ConfigRepositoryTest.subscriptionUsageIsPersistedAndKeptOnLaterWrites` 1 项。
- `:app:testDebugUnitTest :app:assembleRelease` 构建成功；versionCode **9** / versionName **0.6.0**；无新增权限/依赖。
- 真机（Xiaomi 13 Ultra / Android 16 / HyperOS 3.0）：安装 versionCode 9 成功；设置页诊断卡显示 0.6.0 与设备/目标/配置信息，不含凭据。
- 真机完整恢复：移除 `gps`/`network` 测试提供者，将时区改为 `Asia/Shanghai`（自动时区开）、清空 TikTok 应用 locale；安装重启后启动内嵌特权服务，随即出现同步结果 **“已自动恢复目标国家系统同步（目标 US · 美国）”**，逐项为 SIM1 → US · AT&T、时区 → America/New_York（自动时区关）、TikTok 应用语言 → en-US、定位权限 → 精确+大致位置、系统定位总开关 → 开、模拟 GPS → 40.7128,-74.006（gps+network）。ADB 复核：`persist.sys.timezone=America/New_York`、`auto_time_zone=0`、`cmd locale get-app-locales= [en-US]`、location 中存在 `gps provider [mock]` 与 `network provider [mock]`。
- 未在真机用带 `subscription-userinfo` 的在线订阅复测显示与下载重试；由单测与代码路径覆盖，真实订阅/刷新渠道差异未验证。设备“诊断信息”在 v0.6.0 实测显示 `订阅流量/到期：未提供或未更新`。

## 校验值

| 项目 | 值 |
| --- | --- |
| APK 文件 | `clash-vergepocket-for-android-0.6.0-release.apk` |
| 大小 | **76,713,561 字节**（约 73.2 MiB） |
| SHA-256 | `359a024a931f4676f9daab17be4e4bae4d4010c8824cf66bdb790365f61193a1` |
| 签名证书 SHA-256 | `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634` |
| versionCode / versionName | 9 / 0.6.0 |

同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 17 节与 `docs/ROADMAP.md`。
