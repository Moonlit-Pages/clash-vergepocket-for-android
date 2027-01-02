# 后续迭代路线图（Roadmap）

> 更新：2027-01-02 · 适用发布：v0.17.0（P0/P1 已交付；P2 诊断/指纹/OEM 矩阵/城市选择/JP-US 出口健康守护已发布；v0.16.0 完成城市应用端到端验证与超时故障注入测试；v0.17.0 完成 RegionViewModel 构造注入/工厂、纯对象/UI 组件拆分与 Robolectric/Compose 测试并真机回归；网络隐私已做可见路由验证，tcpdump/纯 IPv6/其他 OEM 仍待后续）
> 路线图是优先级建议，不是承诺交付日期；实际范围以用户授权和真机验证结果为准。

## 0. 执行状态（2027-01-02）

- **P0（v0.4.1，已发布）**：7890 监听残留修复（真机 10/10）；模拟 GPS 重启自动恢复（真机模拟丢失→打开解锁页恢复）；经当前 VPN 出口验证真实出口 IP 国家（Cloudflare trace → ipinfo，真机 US 一致）；相册二维码导入 + 确认对话框（真机合成订阅全链路通过）；GitHub Actions CI/发布工作流已写入（本地未运行，release 需配置 secrets（缺失时 warning 并跳过））；TikTok `trill` For You 视频流已加载并见画面变化（**Nearby/附近推荐仍未验证**，该客户端无 Nearby 标签）；**实体二维码相机解码**仍待真机验证。
- **P1（已交付）**：**v0.5.0** 完成首批（自检汇总/重新检查、首页首次设置引导卡、系统语言设置与 TikTok 应用信息手动入口）；**v0.5.1** 完成自定义目标国家档案（多时区/城市/运营商/别名，真机持久化）；**v0.6.0** 完成订阅下载 429/5xx/网络异常重试一次、重启后自动恢复完整目标国家系统同步；**v0.7.0** 完成可选系统语言/地区自动切换与一键恢复（安装包内置 system-locale.dex 经特权 shell 切换整机语言，重启自动恢复包含系统语言；真机验证）；**v0.8.0** 完成对话配置非英语输入先做提示词增强+英译、留在输入框由用户再次点发送（可“直接发送原文”），并加固模型返回普通文本时的回复解析（不再因非 JSON 失败；真机两步发送通过）；**v0.9.0** 完成 IPv6 防旁路（默认接管+REJECT）与可选 DNS 防泄露开关（默认关闭，实机验证热重载/解析/路由）。**v0.11.0** 完成远程 Provider（规则/代理）状态与“刷新远程”、可自定义 TikTok 出口 select 组、策略页嵌套组“（组）”标记与说明（p1-provider 完成）。**v0.13.0** 完成应用内中英日界面（设置即时切换/跟随系统/词典与动态模板/导航、Snackbar、Toast、无障碍描述、诊断复制、VPN 前台通知；p1-i18n 完成）。**v0.15.0** 完成对话增强可选关闭/取消/重试/故障内联提示与 TikTok 缓存清理引导（p1 体验项完成）。
- **P2（进行中）**：**v0.6.0** 已交付只读诊断信息卡（版本/内核/Android/Build/目标国家/GPS 期望/向导/当前配置/订阅流量到期，可复制，不含凭据）与订阅流量/到期信息（`subscription-userinfo` 持久化与摘要显示）；**v0.10.0** 已完成 TikTok 当前连接命中（域名/进程、规则、链路）与当前节点延迟（`testDelay` + history）诊断，策略页显示最近延迟；**v0.12.0** 已交付设备指纹只读快照（型号/Build 指纹原值、系统语言/时区、TikTok 应用语言读取结果、整机语言实验状态）与实验边界说明；**v0.13.0** 已交付中英日多语言界面（与 P1 共用显示层词典）；**v0.14.0** 已交付 OEM 兼容矩阵/设置页自检与解锁一致性纯逻辑抽取（p2-oem 完成：真机仅 Xiaomi，其他 OEM 未实测），并新增 6 项 JVM 单测；**v0.15.0** 已交付目标城市选择、日本/美国出口健康守护与可行网络隐私验证/DNS 默认策略决策；**v0.16.0** 完成城市应用端到端验证与超时故障注入测试；**v0.17.0** 完成 RegionViewModel 构造注入/工厂、目标解析/同步文案与城市/守护 UI 抽取，并新增 JVM/Robolectric Compose 测试与真机回归；**待做**——可选定时刷新、到期提醒；如未来模拟 Build 需明示“模拟”并可还原。

- **P0（2027-01-02 网络隐私审计；v0.9.0 已交付基础加固）**：静态 + 设备接口审计确认：默认/未显式代理 DNS 的配置存在上游 DNS 明文直连泄露（模板/默认 nameserver 223.5.5.5、119.29.29.29；未设 `respect-rules`/代理后缀/DoH）；VPN 只捕获 IPv4，`VpnService.Builder` 无 IPv6 地址/路由，双栈环境下 IPv6 可旁路（影响 DNS/QUIC/第三方 WebRTC）；本应用自身无 WebView/WebRTC/STUN 栈。详细证据与验证计划见 [NETWORK_LEAK_AUDIT.md](NETWORK_LEAK_AUDIT.md)。v0.9.0 已实现 IPv6 TUN 全接管/REJECT（默认）与 DNS 防泄露可选开关（默认关闭；DoH 经目标策略组/respect-rules），并在 Android 17 真机验证路由、IPv4/IPv6 对照与开关热重载；仍未做 tcpdump 抓包/纯 IPv6 环境/其他 OEM 验证，DNS 防泄露仍默认关闭。

## 0.1 2027-01-02 泄露审计后的后续迭代路线

1. **v0.9.0（已发布，网络隐私加固；下列为交付内容与仍需补验项）**：① IPv6 全捕获或明确封堵（IPv6 ULA + `::/0` 路由交给 Mihomo/gVisor，或可靠 blackhole；必须用双栈 Wi-Fi/蜂窝验证 `ip -6 route`、IPv6 echo 与 Happy Eyeballs）；② DNS 防泄露模式（运行时/可选设置：`respect-rules`、必要 `proxy-server-nameserver`/`default-nameserver`、DoH/DoT 或 `#PROXY`/`#RULES` 上游；不误改用户显式 dns，失败有回退）；③ 诊断卡展示 DNS 上游/加密/respect-rules/IPv6 路由与可选“泄露检查”；④ 双栈真机抓包与回归（含 TikTok/浏览器 WebRTC 候选、TikTok “附近”复测）。验收：`ip -6 route` 显示 `::/0 dev tun0` 或明确封堵；抓包无明文 UDP/53 去中国公共 DNS，DNS/媒体从代理出口出；有/无自定义 dns 配置均有明确结果。
2. **v0.9.1 网络隐私验证/打磨**：在双栈与纯 IPv6 网络用 tcpdump/抓包确认 DNS 查询确经目标代理 DoH、IPv6 REJECT 后 Happy Eyeballs 表现、目标组选 DIRECT/1.1.1.1 被封锁的失败回退、proxy-server-nameserver 引导域名暴露评估；视结果评估 DNS 防泄露是否默认开启；补充 Android 16/其他 OEM 回归。
3. **v0.9.x 对话增强收尾**：提示词增强失败/超时/空结果与“直接发送原文”的真机故障注入、增强取消/重试、可选关闭/切换模型、无障碍与文案；模型普通文本兜底已有单测。
4. **保留 P1**：中英日 UI 国际化（界面文案仍中文）；远程 `rule-providers`/`proxy-providers` 可达性提示、`url-test`/`fallback` 嵌套策略组说明与手动选节点入口；TikTok 缓存清理引导；诊断卡增强（TikTok 命中规则/当前策略组节点延迟）。
5. **保留 P2/后续**：其他 OEM 真机回归清单（矩阵已建，真机仅 Xiaomi）、`RegionViewModel` 完整拆分/依赖注入、Compose/Robolectric UI 测试、可选定时刷新/到期提醒、发布/隐私工程；设备指纹边界已由 v0.12.0 交付，OEM 自检与一致性纯逻辑抽取已由 v0.14.0 交付，未来若模拟 Build 需明示“模拟”并可还原。
6. **发布门禁**：每项网络改动须有 `ip -6 route`/抓包证据与回滚说明；发布前扫描无真实订阅 URL/API Key/token；公开 GeoIP/GeoSite 仍为 MetaCubeX 数据。

## 1. 当前基线（v0.3.0 → v0.4.0）

- **已发布 v0.3.0**：内置并自动部署 MetaCubeX GeoIP/GeoSite（公开、GPL-3.0）；订阅自动补 TikTok 域名规则；`gvisor` TUN 栈正式发布；大配置摘要 + 局部补丁对话；`response_format=json_object` 与 400/422 回退；热重载首页状态刷新。
- **v0.4.0（本版本）**：
  - 解锁页“目标国家”卡片：28 国档案，一键同步 SIM CarrierConfig 覆盖、系统时区、TikTok 应用语言（Android 13+）、TikTok 定位权限（精确+大致）、系统测试提供者 GPS（gps+network，目标城市坐标）、按名称/旗帜匹配的 TikTok 出口节点；可移除模拟 GPS。
  - 支持用户切换目标国家（下拉选择 → 应用）；卡片逐项展示当前值 → 目标值与已对齐/待同步状态。
  - 配置页新增“扫码导入订阅（二维码）”：支持 `http(s)://` 订阅 URL 与 `clash://install-config?url=…`（含 clashmeta/mihomo 形式）；复用原有下载/校验/自动补 TikTok 规则/保存流程；新增 CAMERA 权限（可选硬件特性）。
  - 交付文档：[TARGET_COUNTRY.md](TARGET_COUNTRY.md)（逐维度改动清单与切换说明）、[ROADMAP.md](ROADMAP.md)（本文）。
- **仍待补的验证**：TikTok 实际视频播放/附近推荐端到端验证；SIM/IP/GPS 一致性在更多 OEM/Android 版本上的兼容性；扫码在真机相机上的端到端测试（需要实体二维码）。

## 2. P0 — 发布后立即做（目标 v0.4.x，约 1–2 周）

| 事项 | 为什么优先 | 实现要点 | 验收标准 |
| --- | --- | --- | --- |
| **TikTok 实际播放与“附近”推荐真机验证** | 当前所有一致性只是信号层对齐，尚未证明 TikTok 展示目标地区的附近内容 | 在测试机登录可用 TikTok 账号；分别用 JP / HK / US 目标国家，强停重开，记录 For You / Nearby 是否出现目标地区内容，以及失败时的提示 | 至少一个目标国家、一个账号能加载视频；记录账号/地区/前置状态的证据与失败截图；失败归因区分为“网络/规则”“SIM/GPS/时区”“账号/风控” |
| **修复“停止代理”后 7890 监听残留** | 0.3.0 起已知问题，失败状态下本地混合端口可能残留；发布说明已披露但未修 | 在 `VergeVpnService.stopProxy()` 中于内核 `stopTun()` 后调用/确认 `stopListener` 动作或等价清理；处理 `startProxy` 失败分支；写可重复的“启动→停止→ss 检查”真机步骤 | 连续 10 次启动/停止后 `127.0.0.1:7890` 均无监听；VPN 停止后应用可再次正常启动 |
| **模拟 GPS 重启后自动恢复 / 更稳的恢复策略** | `cmd location` 测试提供者在重启后失效；用户会误以为一键应用永久生效 | 在 `BootReceiver` 或解锁页 ON_RESUME 时按已保存目标国家重新应用模拟 GPS（需特权服务可用）；在卡片显示“上次同步时间/重启后需重新应用”；保留“移除模拟 GPS” | 重启且特权服务可用时，卡片显示“模拟已启用”或给出重新应用入口；移除后 `provider [mock]` 归零 |
| **目标国家 ↔ 出口 IP 真实国家校验** | 节点名/旗帜匹配仅启发式，不能证明真实出口；目前需用户自行查 IP | 可选方案：在 VPN 运行中经代理请求小型 HTTPS IP-echo（可配置，用户可关闭），或由用户粘贴查询结果；用内置 GeoIP/外部结果对照目标国家，显示“出口国家/未知”，不记录在日志 | 至少对 JP/HK/US 节点给出实际出口国家；不匹配时给出“可选节点/策略”建议；断网/失败不阻塞其他同步；不泄露订阅 URL |
| **扫码导入的 UX 与兼容补完** | 二维码扫描刚落地，长订阅 URL 的密集二维码、相册导入、权限被拒是常见失败点 | 增加“从相册图片识别”；扫码结果先显示“确认导入”对话框（防误扫）；若相机不可用，提示改用 URL 导入；无障碍描述；Camera 权限被拒后引导到系统设置 | 真机扫描 `https://…` 订阅二维码可导入；相册二维码可导入；错误内容/取消不产生错误配置；不记录/显示令牌到日志 |
| **发布工程自动化** | 当前构建/验收/Release 靠本机手工；需要可复现 | GitHub Actions：JDK 21 + SDK 36 + Gradle cache 跑 `:app:testDebugUnitTest`；release 构建用仓库 secrets 签名或仅校验 debug；生成 SHA256SUMS；tag 触发的 release workflow；提交前敏感模式扫描 | 每次 PR/push 有可查看的测试结果；release workflow 产物与本地产物可比较；构建不依赖本机路径/盘符 |

## 3. P1 — 下一两个版本（目标 v0.5.x，约 2–6 周）

| 事项 | 价值 | 实现要点 | 验收标准 |
| --- | --- | --- | --- |
| **“定位一致性自检”面板** | 自动告知用户哪些维度已对齐、哪些需手动 | 汇总出口 IP 国家（P0 引入）、SIM 国家码/运营商、时区、TikTok 应用语言、系统语言、权限、GPS(mock)、Build 指纹；每项给出通过/待处理/手动；一键重新检查 | 用户无需懂命令即可看到所有维度状态；不泄露订阅/节点凭据 |
| **首次使用引导（Onboarding）** | 降低新用户阻力：订阅（扫码/URL/文件）→ 规则 → VPN → 解锁 → 目标国家 | 分步 Compose 页面；每步可跳过；检查 VPN 授权、通知权限、相机权限；根据已安装 TikTok 与系统语言建议目标国家；完成后进入首页 | 新用户从安装到启动 VPN 的步骤减少；可随时在设置重进 |
| **可自定义目标国家档案** | 覆盖多时区/多城市与更多运营商；避免 US 固定纽约等默认值 | 目标下拉支持选择时区/自定义城市坐标（纬度/经度校验）；自定义运营商名；节点别名可编辑；保存为本地 profile（不含凭据） | 自定义城市/时区可应用并生效；无效输入有校验；切换回内置档案不丢设置 |
| **系统语言/地区与重启恢复** | 系统语言目前仍需手动，重启后部分系统覆盖可能失效 | Android 13+ 研究安全设置系统 locale 的方式（特权 shell 或引导）；Android 12 以下手动引导；重启后重应用 SIM/timezone/mock GPS；保存上次值以支持还原 | 重启后卡片显示恢复状态；用户可一键恢复上次已保存的系统设置 |
| **TikTok 应用数据/缓存清理引导** | 区域变更后旧缓存可能影响识别 | 解锁页提供按钮打开 TikTok 应用信息页（不是静默清数据），提示“强停→清缓存→重登”；说明会丢失本地草稿 | 用户可一键到系统页面；不会误删数据；文档有回滚说明 |
| **订阅与规则健壮性** | 订阅刷新失败、远程 `rule-providers` 断网、策略组嵌套导致出口匹配失败 | 远程 provider 可达性提示；对 `url-test`/`fallback` 子组给出解释与手动选节点入口；支持 `PROXY`/首个 select 之外的 TikTok 出口组配置；订阅刷新可重试 | 常见订阅形态（直接节点/url-test/嵌套 select）都有明确结果；不静默失败 |
| **多语言 UI 与无障碍** | 当前界面仅简体中文 | strings.xml 抽取中文文案；增加 English、日本語；Compose 预览/语义检查；TalkBack 关键按钮可读 | 系统语言切换后主要界面可读；关键操作有 contentDescription |

## 4. P2 — 中期（v0.6+ / 按需）

- **区域诊断与连接可观测性（隐私优先）**：展示 TikTok 命中规则、当前策略组/节点、延迟，不做连接历史持久化或默认上传；用户可开关。
- **订阅管理增强**：定时刷新（可选）、多个订阅的流量/到期信息展示（来自响应头，不记录 token）、二维码分享/导出时提醒含令牌风险。
- **设备指纹策略（明确边界）**：可选实验“语言/地区/时区对齐扩展”；不默认伪造 `Build.MODEL/FINGERPRINT`；若未来支持需在 UI 明示“模拟”并保证可还原。
- **测试与兼容性矩阵**：增加 Robolectric/Compose UI 测试、Shizuku/CarrierConfig 集成测试、Camera 二维码 instrumented test（用测试图）；覆盖 Android 11–16 及小米/OPPO/OnePlus/三星等 OEM 的限制提示。
- **架构与维护**：`RegionViewModel` 拆分系统同步/定位读取/UI 状态；引入依赖注入边界；集中管理权限与错误文案；更新 README 架构与 ROADMAP。
- **国际化与发布**：F-Droid/自建渠道评估（注意 GPL 与第三方 GPL 库合规）、应用内版本检查（可选，不强制）。

## 5. 明确不做 / 暂不做（Non-goals）

- **不提供节点、订阅或代理服务**，不代购 VPN；用户自备可用订阅。
- **不内置 TikTok**，不内置/分发抖音；不保证任何账号/地区一定放行或出现附近视频；TikTok 风控、账号历史、定位权限、GPS 精度与 IP 归属共同决定结果。
- 不在默认情况下**伪造硬件设备指纹**（`Build.*`），也不承诺“改指纹”能绕过风控；如需模拟，作为实验功能并标注手动/可还原。
- 不绕过 Android 无线调试/Shizuku 权限、不静默启动特权服务；继续由用户授权配对。
- 不承诺 32 位 x86、所有 OEM CarrierConfig 或所有 Android 版本都支持 `cmd location` 测试提供者；失败时退回手动设置。

## 6. 版本里程碑与出口标准

| 里程碑 | 内容 | 出口标准（验收） |
| --- | --- | --- |
| **v0.4.0** | 目标国家一键一致性 + 扫码导入订阅 | 76 项单测全部通过；Release 构建、签名、哈希校验；真机：HK→MO 同步成功；JP 一致性测试；APK 不含个人订阅信息；文档/路线图落地 |
| **v0.4.1** | P0：7890 残留修复、模拟 GPS 重启恢复、出口 IP 校验、扫码相册/确认、CI | 连续启停 10 次无 7890；重启恢复有证据；出口国家可展示/不匹配有提示；相册二维码可导入；CI 绿 |
| **v0.5.0** | P1：自检面板、Onboarding、自定义档案、多语言初版 | 新用户引导可完成 VPN+目标国家；自检覆盖全部维度；自定义城市/时区生效；英文/中文/日文关键界面可用 |
| **v0.6.0** | P1/P2 增量：订阅重试、重启完整恢复、订阅流量/到期、只读诊断 | 90 项单测；Release 构建/签名/哈希；真机测试提供者丢失后恢复完整目标国家同步并复核时区/自动时区/locale/mock；诊断卡不含凭据 |
| **v0.7.0** | P1：可选系统语言/地区自动切换、一键恢复；重启恢复包含系统语言 | 93 项单测；Release 构建/签名/哈希；真机切换 zh-CN→en-US、恢复 zh-CN、重启自动恢复含系统语言；无真实订阅/密钥泄露 |
| **v0.8.0** | 对话非英语提示词增强+英译两步发送、普通文本回复兜底；DNS/WebRTC 泄露审计 | 97 项单测（本地 Mock HTTP 验证 completeText 无 JSON 模式）；Release 构建/签名/哈希；真机中文→英文增强→手动二次发送成功；审计文档与 v0.9.0 路线图落地 |
| **v0.9.0** | P0：IPv6 接管+REJECT（默认）；可选 DNS 防泄露（DoH 经目标策略组）；诊断/设置开关 | 98 项单测；Release 构建/签名/哈希；Android 17 真机 tun0 IPv6 默认路由、`ip -6 route get` 指向 tun0、IPv4 301 vs IPv6 000、开启后解析正常；**未抓包以证明 DoH 实际出口** |
| **v0.10.0** | P2：TikTok 连接诊断（当前连接规则/链路/进程）与当前节点延迟；进程/UID 解析；策略页最近延迟 | 101 项单测；Release 构建/签名/哈希；Android 17 真机诊断卡显示目标组/节点/延迟与 TikTok 连接（`com.ss.android.ugc.trill · Match · 美国01/Proxy/Others`）；未抓包 |
| **v0.11.0** | P1：远程 Provider 状态/刷新、自定义 TikTok select 出口组、嵌套策略组说明/标记 | 102 项单测；Release 构建/签名/哈希；真机选择 OpenAI 出口组后诊断组/节点切换成功并恢复自动；Provider 卡空状态；当前配置无外部 provider/嵌套组，未真机验证真实刷新/嵌套标签 |
| **v0.12.0** | P2：设备指纹只读卡片（默认不伪造）、实验边界与恢复说明；设置流即时刷新；TikTok 应用语言读取权限限制如实显示 | 104 项单测；Release 构建/签名/哈希；Android 17 真机显示真机 Build 指纹、系统语言/时区与 TikTok 语言“未读取”；开关开→关卡片即时变化；未模拟 Build 指纹 |
| **v0.13.0** | P1：中英日界面（跟随系统/中文/English/日本語）、显示层词典与动态模板、导航/Snackbar/Toast/无障碍描述/诊断复制/VPN 通知本地化 | 109 项单测；Release 构建/签名/哈希；Android 17 真机切换并持久化日本語/English、恢复跟随系统中文；`dumpsys notification` 英文通知 `Connected · Imported configuration`/`VPN status`/`Stop`；未做完整母语审校 |
| **v0.14.0** | P2：OEM 兼容矩阵/设置页只读提示、RegionConsistencyEvaluator 抽取与单测 | 115 项单测；Release 构建/签名/哈希；Android 17 真机 OEM 卡片显示 Xiaomi 四条提示、解锁页 `自检：6 / 7 项已对齐`；其他 OEM 未实测、RegionViewModel DI/Compose 测试仍待后续 |
| **v0.15.0** | 目标主要城市选择；JP/US 出口健康守护（健康同国优先→只 REJECT TikTok）；对话增强可选关闭/取消/重试；TikTok 缓存引导；IPv6 路由/IPv4/域名实测与 DNS 默认关闭决策 | 128 项单测；Release 构建/签名/哈希；Android 17 真机 New York→Los Angeles 城市档案、出口守护 `772 ms`、缓存引导完整弹窗；IPv4/域名/v6 路由与 REJECT 结果；未抓包/未触发真机 REJECT |
| **v0.16.0** | 验证与测试增强版：无运行时变更；城市→应用目标国家→整机时区/模拟 GPS 真机端到端；对话增强超时故障注入单测 | 129 项单测；Android 17 真机 LA→`America/Los_Angeles`、gps/network mock `34.052200,-118.243700`；切回 NY→`America/New_York`、`40.712800,-74.006000`；超时 <1s 可读失败并隐藏 API Key |
| **v0.17.0**（本版本） | 架构与测试：RegionViewModel 构造注入/Factory；抽 RegionTargetResolver、RegionSyncMessages、RegionCityPicker、ExitGuardCard；Robolectric + Compose UI 测试 | 141 项单测 / 26 套件（新增 12 项）；Release 构建/签名/哈希；Android 17 真机 v0.17.0 城市下拉→应用 LA/NY 时区与 gps+network mock 坐标、设置页守护卡渲染；Compose 测试为组件级、RegionViewModel 仍为流程协调者 |
| **v0.9.1** | 网络隐私验证/打磨：抓包、纯 IPv6/其他 OEM、DNS 防泄露默认开启评估；对话增强故障注入 | tcpdump 证明 DNS 经代理；双栈/纯 IPv6 回归；目标组 DIRECT/1.1.1.1 封锁回退；默认开启决策与文档 |
| **v0.6+** | P2：诊断增强/兼容矩阵/国际化 | 诊断可展示 TikTok 命中规则与当前节点；隐私审计；至少 2 个 OEM 真机回归通过；测试覆盖关键路径 |

## 7. 依赖与风险

- **TikTok 服务端行为不可控**：其检测维度与权重会变化；“附近”推荐还依赖账号、内容供给、定位精度与设备环境；**信号一致只是必要条件，不是充分条件**。
- **Android/OEM 限制**：`cmd location providers`、`cmd locale set-app-locales`（Android 13+）、CarrierConfig 覆盖和 Shizuku shell 在部分 ROM 可能不可用或行为不同；应用已逐项报告失败原因并提供手动路径，路线图继续按 OEM 补兼容。
- **特权依赖**：目标国家同步的时区/TikTok 语言/权限/GPS/SIM 均依赖内嵌特权服务运行；VPN 出口切换还要求 VPN 已连接。
- **网络与构建**：依赖 Google Maven/Maven Central/JitPack 的可用性；本次构建曾遇到 `dl.google.com` TLS 握手中断（重试成功）；CI 需缓存 Gradle 依赖。
- **合规与许可**：GPL-3.0-only；内置 MetaCubeX geodata 为公开 GPL-3.0 数据；二维码/Zxing（Apache-2.0）仅在应用内扫码，不额外收集/上传订阅 URL。
- **隐私**：目标国家保存在本机 DataStore；扫码内容只在内存中解析后交给现有下载流程，不写入日志或发布物；发布仓库不含任何真实订阅 URL、API Key 或签名密钥。

---

**来源与文件**：目标国家实现见 `app/src/main/java/.../region/data/TargetCountryProfiles.kt`、`LocationConsistency.kt`、`RegionViewModel.kt`、`ui/screens/RegionScreen.kt`、`docs/TARGET_COUNTRY.md`；扫码见 `core/SubscriptionQr.kt`、`ProfilesScreen.kt`；验收见 `docs/ACCEPTANCE.md` 第 13 节。

## 8. v0.17.0 后后续路线图

> 这是建议顺序，不是承诺日期；每项仍需遵循“实现—测试—构建—真机验证—文档/隐私扫描”的发布门禁。v0.16.0（城市应用端到端、超时故障单测）与 v0.17.0（RegionViewModel 注入/抽取、Robolectric/Compose 组件测试）已完成，以下为剩余工作。

1. **网络隐私证据与出口守护真机故障注入（优先）**
   - 找到可行的 root/抓包/独立 DNS 收集器方案，证明系统 resolver 与上游 DNS/DoH 的实际出口；覆盖 `dnsLeakGuard` 开关前后、`default-nameserver` 引导与目标组 `DIRECT`/1.1.1.1 失败回退。
   - 双栈与纯 IPv6 网络回归；评估 IPv6 REJECT 后 Happy Eyeballs 的体验/回退；补充其他 Android/OEM 回归。
   - 基于证据复核 DNS 防泄露是否默认开启（或按配置自动启用）；若默认开启，先解决引导解析暴露与显式 DNS 兼容。
   - 出口守护真机故障注入：强制无健康同国节点/第三国节点，验证只 REJECT TikTok、其他流量继续 VPN、恢复后自动解除；评估阈值可配置、候选上限与更多国家。
2. **真实路径与故障注入测试**
   - 真实远程 `rule-providers`/`proxy-providers` 的刷新/可达性、`url-test`/`fallback` 嵌套 select 子组标记与失败回退；当前测试配置没有外部 provider，仍待真机覆盖。
   - 把超时/HTTP 5xx/空内容故障注入扩展到 Provider 刷新、订阅刷新与目标同步；保持可复现的本地 HTTP 夹具。
   - 为 RegionViewModel 引入特权桥/同步器接口与假实现，补完整屏幕/状态机集成测试；再评估把轮询/配对与目标同步拆成独立服务类。
3. **体验与提醒**
   - 订阅到期提醒、可选定时刷新（当前仅手动刷新与流量/到期摘要）。
   - 对话增强超时/取消/重试的真实模型端到端；TalkBack/无障碍审计、字体缩放与错误文案整理。
   - 可选“Build/MODEL 指纹模拟”实验（如用户需要；UI 明示“模拟”、可还原、默认不启用）。
4. **多 OEM 真机回归**
   - OPPO/OnePlus/realme、Samsung、Pixel/AOSP、HUAWEI/HONOR、vivo/iQOO 的无线调试/特权服务/CarrierConfig/后台自启动回归；更新 `docs/OEM_COMPATIBILITY.md` 矩阵。
   - 实体二维码相机解码、整机系统语言自动切换、双 SIM 场景补验；当前真机仍只有 Xiaomi 13 Ultra / Android 17。
5. **持续项与发布门禁**
   - 每次发布：敏感信息扫描、公开 GeoIP/GeoSite 尺寸/哈希校验、CI/Release workflow 核对；收集用户反馈的 OEM 差异。
   - 待用户确认：出口守护默认范围/阈值、DNS 防泄露默认策略、是否投入 Build 指纹模拟实验。
