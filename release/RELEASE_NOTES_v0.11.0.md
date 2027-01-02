# Clash Vergepocket for Android v0.11.0

P1 剩余项 `p1-provider`：新增**远程 Provider（规则/代理）状态与刷新**、**可自定义 TikTok 出口 select 组**，并完善策略页**嵌套策略组说明/成员标记**。不改变默认行为；原有订阅重试、重启恢复与诊断保留。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增

### 远程 Provider 状态与刷新

- `MihomoEngine` 新增 `queryProviders()`（核心 `queryExternalProviders` action，解析 `name`/`type`/`vehicle-type`/`count`/`update-at`）与 `updateExternalProvider(type, name)`（核心 `updateExternalProvider` action）。
- 设置页新增 **“远程 Provider（规则 / 代理）”** 卡片：
  - 列出当前核心已知的 rule/proxy providers：名称、类型、vehicle type（HTTP/File 等）、条目数、最近更新时间；`count <= 0` 标为“空 / 可能不可达”；
  - **“刷新远程”** 按钮逐个调用核心 `updateExternalProvider` 重新拉取，再重新读取状态；失败仅显示“某 provider：刷新失败”（不显示 URL/token）；
  - 进入设置页且 VPN 运行时自动读取一次；仅内存快照、不保存历史、不改 YAML；无外部 provider 时显示空状态。
- 当前测试机活跃配置没有外部 rule/proxy provider，真机验证了空状态、刷新/查询按钮与 UI；真实远程 provider 的拉取/失败回退未用该配置真机复测（见下）。

### TikTok 出口策略组可配置

- `AppSettings.tiktokExitGroup`（DataStore `tiktok_exit_group`，默认空=自动）：设置页新增 **“TikTok 出口策略组”** 卡片；下拉只列出当前配置的 **select** 组，另有“自动（PROXY / 首个 select）”。
- `TikTokRules.targetGroup(config, preferred)`：若 preferred 是当前配置的 select 组则优先，否则回退 PROXY（仅 select）→ 首个 select → 首个策略组。`prepareForSubscription(yaml, preferred)` 自动补充 TikTok 规则时也使用该目标组。
- 所有相关链路使用偏好：导入/更新订阅自动补 TikTok 规则、手动“添加 TikTok 规则”、目标国家出口切换、TikTok 连接诊断、区域解锁页目标组节点显示；保存的 YAML 不被改写。
- 修改后提示需重新“应用目标国家”或在策略页选择节点生效；真机将 TikTok 出口组从自动切换为 `OpenAI` 后，诊断卡目标策略组/当前节点随之变为 `OpenAI` / `🇯🇵日本03-Netflix丨OpenAI`（延迟 495 ms），随后恢复自动。

### 嵌套策略组说明与手动入口

- 策略页给成员名中属于其他策略组的成员加 **“（组）”** 后缀；在 select 组中提示“带（组）的是嵌套策略组：先在父组选中子组，再到下方子组卡片手动选节点；子组为 url-test/fallback 时由内核自动选”。
- 自动组（url-test/fallback/load-balance）卡片说明由内核测试/故障转移；提示需要手动固定 TikTok 出口时可在“设置 → TikTok 出口策略组”选择一个 select 组。
- 仍保留现有手动选择：select 组内点击成员切换（VPN 运行时）；`url-test/fallback/load-balance` 不接受手动指定。
- 真机策略页验证了 `Proxy` 当前出口/最近延迟 708 ms（来自核心 `history`）和分组卡片；当前活跃配置的可见部分没有出现嵌套组成员，故“（组）”标签与嵌套说明仅经代码路径/编译验证，未在该配置中实际观察到。

## 质量与验证

- 单测 **16 个套件 / 102 项，0 失败 / 0 错误 / 0 跳过**；`TikTokRulesTest` 新增 `preferredSelectGroupOverridesAutoAndFallsBackForUnknownOrAutoGroup`（自定义 select 组优先、自动/未知组回退、`prepareForSubscription` 使用偏好目标组并校验通过）。
- `:app:testDebugUnitTest :app:assembleRelease` 成功；versionCode **14** / versionName **0.11.0**；无新增权限/依赖；APK **76,758,151 字节**，SHA-256 `a0f3cbf5b770d344129432533489d3a79d6b89442e718600dc03e9af16567246`，证书不变。
- 真机（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）：
  - 安装最终 versionCode 14 成功；启动 VPN 后设置页显示“远程 PROVIDER（规则 / 代理）”，当前配置无外部 provider 时显示“当前配置没有外部 rule/proxy provider，或内核未报告。”；“TikTok 出口策略组”下拉列出 `自动（PROXY / 首个 select）`、`Proxy`、`OpenAI`、`Netflix`、`DisneyPlus`、`TWMedia`、`Bilibili` 等 select 组。
  - 选中 `OpenAI` 后卡片值/提示更新，诊断卡显示 `目标策略组：OpenAI`、`当前节点：🇯🇵日本03-Netflix丨OpenAI`、`当前节点延迟：495 ms（刚刚探测）`；恢复“自动”后下拉值恢复。
  - 策略页显示 `Proxy` 当前节点、`最近延迟：708 ms（内核记录）`；策略列表可见时未出现嵌套组标记（当前配置这一屏为叶子节点）。
  - 测试后已停止 VPN/强停应用；`tun0`、7890、app pid 归零；恢复 `locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai+自动时区、TikTok locale []、mock GPS 0；TikTok 出口组恢复自动。

## 未验证 / 限制

- 远程 Provider 卡片的真实远程 provider 刷新未在测试机活跃配置上验证（当前配置无外部 provider）；`queryExternalProviders`/`updateExternalProvider` action 与 UI 空状态/按钮已编译并真机显示，但实际拉取成功/失败提示路径需有远程 provider 的配置再测。
- Provider 状态依赖内核报告；`count=0` 只是“空/可能不可达”提示，不区分网络错误、URL 无效或尚未加载；刷新错误只显示 provider 名称+“刷新失败”，保留 URL/token 隐私但无法精确归因。配置 provider 的 URL 是否含 token 仍由用户订阅/配置决定；应用不显示。
- 仅 **select** 组可作为 TikTok 偏好出口；url-test/fallback 自动组仍由内核选择、不能手动固定。偏好组需在重新应用目标国家或策略页手动选择后生效；切换当前配置后若偏好组不存在自动回退。
- 嵌套组“（组）”标签与手动路径说明未在当前活跃配置真机观察到（配置该屏无嵌套组）；策略页历史延迟仅当核心有 `history` 时显示。
- 既有边界不变：v0.9.1 DNS 抓包/纯 IPv6/其他 OEM、TikTok “附近”推荐、实体相机二维码、Android 13 以下系统语言、中英日 UI、可选指纹/OEM 矩阵等。

## 校验值

| 项目 | 值 |
| --- | --- |
| APK 文件 | `clash-vergepocket-for-android-0.11.0-release.apk` |
| 大小 | **76,758,151 字节**（约 73.2 MiB） |
| SHA-256 | `a0f3cbf5b770d344129432533489d3a79d6b89442e718600dc03e9af16567246` |
| 签名证书 SHA-256 | `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634` |
| versionCode / versionName | 14 / 0.11.0 |

同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 22 节与 `docs/ROADMAP.md`。
