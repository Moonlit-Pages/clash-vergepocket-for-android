# Clash Vergepocket for Android v0.15.0

本次升级：**目标国家主要城市选择**、**日本/美国 TikTok 出口健康守护**、**对话增强可选关闭/取消/重试/故障提示**、**TikTok 缓存清理引导**；并完成了一轮可行的网络隐私验证与 **DNS 防泄露默认策略决策**。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增

### 1. 目标城市选择

- 新增 `region/data/TargetCities.kt` 与 `AppSettings.targetCityId`（DataStore `target_city`）：在目标国家内选择主要城市；仅改参考坐标与时区，**不改国家码、TikTok 应用语言、SIM 运营商、VPN 出口**。
- 已收录主要城市：
  - 美国：纽约、洛杉矶、芝加哥、休斯敦、菲尼克斯、迈阿密、西雅图、旧金山、波士顿、华盛顿；
  - 日本：东京、大阪、名古屋、福冈、札幌；
  - 另有英国、加拿大、澳大利亚、德国、法国、意大利、西班牙、韩国、中国台湾、中国大陆（各 4–5 个城市）；其他国家保留档案默认城市。
- 解锁页“目标国家”卡新增 **参考城市（定位 / 时区）** 下拉；选择后档案的参考坐标/时区立即更新，“应用目标国家”与模拟 GPS 恢复均使用所选城市。
- 自定义目标国家档案若国家码有主要城市列表（如自定义 US 档案），保留其自身城市选项并额外列出主要城市，解决“自定义档案不能切城市”的问题。
- 验证：`TargetCitiesTest` 4 项；真机（自定义 US 档案）从 New York 切到 Los Angeles 后，卡片显示 `America/Los_Angeles` 与 `34.0522, -118.2437`。本轮未再点“应用目标国家”对整机时区/GPS 做端到端写入复测。

### 2. 日本 / 美国出口健康守护

- 新增 `region/data/ExitHealthGuard.kt` 与 `CountryExitPlanner.plans(...)`：
  - 仅目标码为 **JP / US**（含自定义档案按两位国家码识别）、规则模式、VPN 运行且设置开启时生效；默认开启；
  - 约每 30 秒检查 TikTok 目标策略组：当前叶子同国且 `testDelay ≤1500 ms` 则保持；否则在目标 select 组及嵌套 select 子组中选延迟最低的健康同国节点并切换；
  - 无健康同国节点或切换失败时，**只在运行时规则中 REJECT TikTok 域名**，其他流量继续走 VPN；健康节点恢复后自动解除；保存的 YAML 不变；
  - 每次最多探测 5 个候选，单次 `generate_204` 3 秒超时；后台服务守护循环随 VPN 生命周期运行。
- `RuntimeConfigBuilder.forVpn(..., rejectTikTokDomains = ...)` 支持运行时 TikTok REJECT 规则；`VergeVpnService` 增加守护循环、pending 重载队列与状态发布；`VpnRuntime.exitGuardStatus` 用于 UI 状态。
- 设置页新增 **“目标出口健康守护（日本 / 美国）”** 开关与状态（守护中/当前出口/延迟、无健康同国出口已暂停 TikTok、等待 VPN 连接、已关闭）。
- 验证：`ExitHealthGuardTest` 5 项、`RuntimeTikTokRejectTest` 2 项；真机（自定义 US 档案）最终包运行时状态显示 `守护中 · 当前出口 🇺🇸美国01- Netflix丨OpenAI · 772 ms`。本轮未在真机强制触发“无健康同国节点 → REJECT TikTok”分支（由纯逻辑与运行时规则测试覆盖）。详见 [docs/EXIT_HEALTH_GUARD.md](../docs/EXIT_HEALTH_GUARD.md)。

### 3. 对话增强补强（可选关闭 / 取消 / 重试 / 故障提示）

- `AppSettings.enhancePromptBeforeSend`（DataStore `enhance_prompt_before_send`，默认开启）；设置页 API 卡新增开关，关闭后非英语输入直接发送。
- 增强中新增 **取消** 按钮；取消会取消协程并保留输入。
- 失败不再只弹 Snackbar：`OpenedProfile.enhanceError` 在输入框下方内联显示（`liveRegion = Polite`），提供 **“重试增强”** 与 **“直接发送原文”**；重试再次调用增强，直接发送绕过增强。编辑输入会清除旧错误。
- 故障/空结果路径：OpenAI 兼容接口返回 HTTP 503 或空 content 时，增强失败并走上述回退；对应 `OpenAiClientTest` 新增 1 项（HTTP 503 / 空内容）；既有“请稍后重试/直接发送原文”错误文案保留。超时走同一失败路径，但未单独注入超时测试。
- 真机只验证了设置/聊天相关文案与开关渲染，未用真实模型逐项触发取消/重试/超时；这些路径由代码和单测覆盖。

### 4. TikTok 缓存清理引导

- 解锁页 TikTok 相关区域新增 **“TikTok 缓存清理引导”** 按钮；弹窗分 3 步：
  1. 打开应用信息，找到“存储”或“存储和缓存”；
  2. 只点“清除缓存”，不要点“清除存储 / 清除数据”（可能丢失登录态和本地草稿）；
  3. 返回桌面重新打开 TikTok；
  - 显示当前 TikTok 包名与“按 OEM 实际按钮文字操作”提示；按钮可直接打开该包的 Android 应用详情页，并有“关闭”。
- 真机最终包验证弹窗 3 条步骤、包名、关闭/打开应用信息按钮均可见；中英日译文已更新。弹窗只引导，不代用户清除数据。

### 5. 网络隐私验证与 DNS 默认策略决策

- 真机（v0.15.0，Android 17/HyperOS 4.0.2.0）VPN 运行下：`ip -6 route get 2001:4860:4860::8888` 走 `tun0`；IPv4 `https://www.gstatic.com/generate_204` 返回 204；`https://example.com` 域名解析并返回 200；IPv6 `https://[2606:4700:4700::1111]/` 连接失败（与运行时 IPv6 REJECT 一致）。
- **决策：`dnsLeakGuard` 保持默认关闭（opt-in）**。原因：本机无 root/tcpdump，尚未取得 DNS 上游抓包；guard 会覆盖用户显式 DNS 且依赖目标组/1.1.1.1 可达；bootstrap 的 `default-nameserver` 仍直连；尚未覆盖纯 IPv6 与其他 OEM。建议重视 DNS 隐私的用户手动开启，待抓包/纯 IPv6/其他 OEM 验证后再评估默认开启。详见 [docs/NETWORK_LEAK_AUDIT.md](../docs/NETWORK_LEAK_AUDIT.md) 第 7 节。
- 既有 IPv6 捕获/REJECT 逻辑不变（默认生效）；DNS 防泄露开关逻辑不变（默认关闭）。

### 6. 测试与构建

- 单测 **23 套件 / 128 项全部通过**（新增/增强：`TargetCitiesTest` 4 项、`ExitHealthGuardTest` 5 项、`RuntimeTikTokRejectTest` 2 项、`OpenAiClientTest` 新增故障/空内容 1 项、`UiTranslatorTest` 新增缓存引导多行翻译 1 项）。
- 词典扩展为每语言 1213 条（源模板 1200 条，另保留旧键）；新增城市名、守护文案、增强开关、缓存引导等译文人工校正。
- 无新增运行时权限/依赖；GeoIP/GeoSite 仍为公开 MetaCubeX 数据，大小不变（country.mmdb 7,671,268 / geoip.dat 16,876,236 / geosite.dat 4,410,457 字节；system-locale.dex 2,704 字节）。

## 真机验证（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 安装 versionCode 18 成功；解锁页“参考城市”下拉显示 New York，切换到 Los Angeles 后卡片更新为 `America/Los_Angeles`、`34.0522, -118.2437`；自定义 US 档案可用；恢复城市后回到 New York。
- 设置页：**“非英语输入先增强为英文”** 开关与说明可见；**“DNS 防泄露（实验）”** 仍默认关闭；**“目标出口健康守护（日本 / 美国）”** 开关与状态可见。
- 出口守护（自定义 US 目标、规则模式、VPN 运行）：状态显示 `守护中 · 当前出口 🇺🇸美国01- Netflix丨OpenAI · 772 ms`。
- 缓存清理引导：弹窗显示 3 条步骤、`当前包：com.ss.android.ugc.trill`、关闭/打开应用信息按钮。
- VPN 隐私验证见上；测试后停止 VPN、强停应用，`tun0`/7890/app pid 清零；恢复锁屏、Sogou 输入法、系统语言中文（`zh-Hans-CN`）、时区 Asia/Shanghai + 自动时区、TikTok 应用语言清空、mock GPS 0；界面语言“跟随系统”；仓库 clean。

## 已知边界 / 未验证

- 多 OEM 真机仍只有 Xiaomi；其他 OEM 真机回归未完成。
- 本轮未在真机点“应用目标国家”验证城市切换写入系统时区/模拟 GPS；未在真机强制触发出口守护的 REJECT 分支（仅纯逻辑/运行时规则单测）。
- 出口守护仅 JP/US、规则模式、默认开启；`generate_204` 延迟≤1500 ms 是启发式；每轮最多 5 候选；自动组不可手动切换；REJECT 仅域名规则；守护循环依赖 App 进程。
- DNS 抓包/纯 IPv6/其他 OEM/DNS 防泄露默认开启结论仍待后续；无 root tcpdump。
- 对话增强的取消/重试/超时路径未在真机用真实模型逐项触发；缓存引导最终 doc 中英日已更新，英文界面未逐项真机复核（旧版本部分验证）。
- 既有边界不变：`RegionViewModel` 仍未完整依赖注入/拆分；Compose/Robolectric UI 测试未加入；多 OEM 真机、TikTok “附近”、实体相机二维码、Android 13 以下系统语言、可选定时刷新/到期提醒仍待后续。

## 后续迭代路线图

详见 [docs/ROADMAP.md](../docs/ROADMAP.md) 的“v0.15.0 后后续路线图”，优先级摘要：

1. **v0.16.0 网络隐私证据与出口守护打磨**：可用的 tcpdump/抓包方案、纯 IPv6/其他 OEM 回归、DNS 默认策略复核、引导解析暴露评估；出口守护真机故障注入（强制无健康节点/第三国节点）、阈值与更多国家评估。
2. **v0.17.0 架构与测试**：`RegionViewModel` 拆分/依赖注入、Compose/Robolectric UI 测试（城市、守护、对话增强、引导）。
3. **v0.18.0 体验补全**：对话增强超时/故障注入与真机流程验证、无障碍/文案审计、订阅到期提醒/可选定时刷新；可选 Build 指纹模拟实验（如确需，明示并保证可还原）。
4. **v0.19.0 多 OEM 回归**：OPPO/OnePlus、三星、Pixel/AOSP、华为/荣耀、vivo/iQOO 真机矩阵，后台/自启动/无线调试稳定性；OEM 文档更新。
5. **持续项**：每次发布做隐私与敏感信息扫描、公开 geodata 校验；收集更多设备信息；按用户确认扩展守护国家与 DNS 默认策略。

## 发布校验

- APK：`clash-vergepocket-for-android-0.15.0-release.apk`
- 大小：**76,909,871 字节**（约 73.3 MiB；比 v0.14.0 增加约 28.4 KB）
- SHA-256：`d18d19eb86951ba85f41764c24a5e307522cd9b81df74ce00681418ff2ac8996`
- 签名证书 SHA-256：`1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`
- versionCode / versionName：**18 / 0.15.0**
- 单测：**23 套件 / 128 项全部通过**（0 失败/错误/跳过）
- minSdk 26 / compileSdk 36 / targetSdk 35；未新增权限/依赖。
- 同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 26 节、`docs/EXIT_HEALTH_GUARD.md`、`docs/NETWORK_LEAK_AUDIT.md` 第 7 节与 `docs/ROADMAP.md`。
