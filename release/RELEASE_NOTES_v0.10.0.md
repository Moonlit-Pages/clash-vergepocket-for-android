# Clash Vergepocket for Android v0.10.0

P2 诊断增强：设置页新增 **TikTok 连接诊断（只读）**，实时展示目标策略组/当前节点/当前节点延迟，以及当前 TikTok 连接命中的规则与链路；`VergeVpnService` 接入 Android UID/包名解析，解决 TUN 连接 host 为空时无法归属 TikTok 的问题。仍在 [docs/ROADMAP.md](../docs/ROADMAP.md) 中保留 v0.9.1 网络隐私抓包验证与网络失败守护等后续项。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增

### P2：TikTok 连接诊断与当前节点延迟

- 设置页新增 **“TikTok 连接诊断（只读）”** 卡片（在“网络隐私”与“后台与启动”之后、“诊断信息（只读）”之前）：
  - 目标策略组：按 `PROXY` → 首个 `select` → 首个策略组的顺序解析；
  - 当前节点：沿嵌套组的 `now` 递归解析到叶子节点；
  - 当前节点延迟：刷新时通过核心 `testDelay` action 对当前节点测一次（`https://www.gstatic.com/generate_204`，5 秒超时）；失败回退显示核心 `history` 中最近一次记录的延迟，或“探测失败/暂无”；
  - 当前连接数、TikTok 连接列表（最多 8 条）：`命中规则`（类型 + payload）、`网络`（tcp/udp）、`链路`（chains，如 `美国01 / Proxy / Others`）；没有 TikTok 连接时说明当前共 N 条连接。
  - `LaunchedEffect(VPN 运行状态)` 在进入设置页且 VPN 运行时自动刷新；另有“刷新”按钮（VPN 运行时可用）。每个当前连接仅本地内存快照，不保存历史、不写入日志、不显示订阅 URL/API Key/其他应用连接详情；刷新会经当前节点请求一次 gstatic generate_204。
- 新增 `VergeVpnService.resolveProcess(protocol, source, target, uid)`：
  - Android 10+（API 29）通过 `ConnectivityManager.getConnectionOwnerUid(protocol, source, target)` 查 UID，再经 `PackageManager.getPackagesForUid(uid)` 返回 `"uid\n包名"` 给 libmihomo 的 process resolver；旧系统使用核心传入的 UID。根因：接入前 `getConnections` 的 TUN 连接为 `uid=0, process=""`，且 `host` 可为空，诊断无法识别 TikTok。
  - 包名解析将电信/系统共享 UID 中已知 TikTok 包优先（`com.ss.android.ugc.trill`、`com.zhiliaoapp.musically`、`com.zhiliaoapp.musically.go`），否则取首个包名；失败返回空字符串，不阻断连接。
- 新增 `MihomoEngine.testDelay(proxyName, testUrl, timeoutMs)`（`testDelay` action；核心返回正整数延迟，否则 null）；`TikTokConnectionDiagnostics` 纯解析器负责 `metadata.host/sniffHost/process/processPath/destinationIP`、`rule/rulePayload`、`chains` 解析，并按域名后缀、规则 payload 或进程包名识别 TikTok；新增 3 项单测。
- 策略页（`StrategyScreen`）在已选出口下方显示“最近延迟：N ms（内核记录）”或“延迟：暂无内核测速记录（等待内核探测）”；由 `getProxies` 的 `history` 读取，不额外发请求。嵌套组 `now` 解析与诊断卡共用同一逻辑。

### 诊断显示的真实结果（说明当前配置状态）

- 真机当前配置（“导入的配置（对话）”）的 TikTok 目标策略组为 `Proxy`，当前选中美国节点；刷新时节点延迟约 1 秒级。但当前 **TikTok 连接命中的规则是 `Match`**，链路为 `美国节点 / Proxy / Others`（不是 TikTok 专用规则）；说明该配置的 TikTok 流量最终由 `MATCH,Others` 兜底，而不是被 TikTok 域名规则单独指向 Proxy。这是诊断如实暴露的配置问题，应用不会自动改配置。

## 质量与验证

- 单测 **16 个套件 / 101 项，0 失败 / 0 错误 / 0 跳过**：新增 `TikTokConnectionDiagnosticsTest` 3 项（TikTok 域名/规则/链路解析、非 TikTok 与 sniffHost 回退、进程/UID 识别）；此前 v0.9.0 的 98 项（含 ConfigEditingTest DNS/IPv6 加固测试）保持通过。
- `:app:testDebugUnitTest :app:assembleRelease` 成功；versionCode **13** / versionName **0.10.0**；无新增权限/依赖；APK **76,747,763 字节**，SHA-256 `da3ea81ae1e117caaafbca51e31e9bc27b5543a9e432a33f969b2d70f4dc8779`，证书不变。
- 真机（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）：
  - 安装最终 versionCode 13；启动 VPN 后设置页诊断卡显示 `目标策略组：Proxy`、`当前节点：🇺🇸美国01- Netflix丨OpenAI`、`当前节点延迟：1062 ms（刚刚探测）`、`显示前 8 条（当前共 25 条连接）`；TikTok 连接列表显示 `com.ss.android.ugc.trill · udp/tcp · Match · 美国01 / Proxy / Others`。
  - 调试构建抓取的原始连接：`metadata.uid=10281, process=com.ss.android.ugc.trill, destinationIP=142.251.150.120, host=""`（以及 UDP/443 等），证明 UID/包名解析已生效；最终包不再打印日志。诊断卡在进入设置页与点击刷新时均正常刷新。
  - 测试后停止代理、强停应用；`tun0`、7890、app pid、mock GPS 均清零；`locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai+自动时区、TikTok locale []；仓库 clean。

## 未验证 / 边界

- `testDelay` 仅测试当前选中节点（若解析到叶子键）；嵌套组/不可测节点可能回退历史或“探测失败/暂无”。延迟取决于 gstatic generate_204 可达性与当时网络，并非 TikTok 实际连接延迟或丢包；刷新会经当前节点发起一次 HTTPS 请求。
- 诊断只显示 `getConnections` 的当前快照（最多 8 条 TikTok 连接），不保存历史、不做持久化/自动轮询；TikTok 连接 host 为空时以 `process` 包名作为显示 host，无法给出具体域名。`process` 解析依赖 Android 10+ `getConnectionOwnerUid` 与系统包可见性；共享 UID/多包名只取一个已知/首个包。
- 策略页“最近延迟”依赖核心 `history` 是否已有记录；本轮未单独对策略页做真机延迟复测（诊断卡 `testDelay` 已真机验证）。
- 未实现目标国家出口健康守护/自动切换（日本健康池、无日本时仅暂停 TikTok 等）；`CountryExitPlanner` 仍按名称/旗帜选择，`url-test/fallback` 由内核处理。
- 原有未验证项（DNS 抓包/纯 IPv6 环境/其他 OEM、TikTok “附近”、实体相机二维码、Android 13 以下系统语言切换、中英日 UI 等）不变。

## 校验值

| 项目 | 值 |
| --- | --- |
| APK 文件 | `clash-vergepocket-for-android-0.10.0-release.apk` |
| 大小 | **76,747,763 字节**（约 73.2 MiB） |
| SHA-256 | `da3ea81ae1e117caaafbca51e31e9bc27b5543a9e432a33f969b2d70f4dc8779` |
| 签名证书 SHA-256 | `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634` |
| versionCode / versionName | 13 / 0.10.0 |

同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 21 节与 `docs/ROADMAP.md`。
