# DNS / WebRTC 泄露审计（2027-01-02）

适用版本：v0.8.0 审计基线；v0.9.0 的加固结果见第 6 节（v0.8.0 仅新增对话提示词增强与普通文本回复解析，未改 VPN/DNS 路由）。
方法：静态审查源码、依赖清单与 Android `VpnService` 语义，并结合测试机（Xiaomi 13 Ultra / Android 16 / HyperOS 3.0）的接口/地址观察。**本轮未做数据包抓包**，因此结论区分“源码确定”“设计缺口”“待真机验证”。

## 0. 结论摘要

| 项目 | 结论 | 说明 |
| --- | --- | --- |
| **DNS 泄露** | **存在（默认配置 / 未显式把 DNS 走向代理的订阅）** | 客户端 DNS 被 TUN 劫持到 Mihomo，但 Mihomo 的上游 `nameserver` 默认是明文中国公共 DNS，且 `respect-rules` 未设置（Mihomo 默认 `false`），查询连接直连底层网络，不经代理。 |
| **WebRTC 泄露（本应用自身）** | **不存在** | 应用没有 WebView、WebRTC/ICE/STUN/TURN 代码或相关依赖；界面与业务网络只用 Compose + OkHttp。 |
| **WebRTC 泄露（TikTok/浏览器等其他应用）** | **间接风险，需真机/抓包确认** | 这些应用的 IPv4 UDP/WebRTC 流量会进入 TUN；但本应用 VPN 未接管/封堵 IPv6，双栈网络下 IPv6 候选/媒体可能绕过 TUN（见 IPv6 旁路）。本轮未对 TikTok WebRTC 抓包。 |
| **IPv6 旁路** | **存在设计缺口（跨 DNS/WebRTC/QUIC）** | `VpnService.Builder` 只有 IPv4 地址和 `0.0.0.0/0` 路由，没有 IPv6 地址/路由；`ipv6:false` 只是 Mihomo 运行时配置，不会在 Android 路由层封堵 IPv6。测试机底层 `rmnet_data1` 当时存在全局 IPv6 地址。 |
| **本应用自身流量直连** | 设计如此，需知悉 | `addDisallowedApplication(packageName)` 让应用自身（OkHttp 的 AI、订阅下载、出口探测等）绕过 VPN；不是 WebRTC 泄露，但与“全部流量走代理”的预期不同。 |

## 1. DNS 泄露：确定存在默认路径

### 1.1 数据路径

1. `VpnService.Builder` 只声明 IPv4 地址 `172.19.0.1/30` 与默认 IPv4 路由 `0.0.0.0/0`，并把 VPN DNS 设为 `1.1.1.1` / `1.0.0.1`（`VergeVpnService.kt:95-101`）。
2. `MihomoEngine.startTun()` 把 `dns = "1.1.1.1,1.0.0.1"` 传给 `libmihomo`（`MihomoEngine.kt:204-218`）。按依赖 `libmihomo-android v0.3.23` 的 `startTUN` 实现（核对 `src/main/jni/core/tun/tun.go`），该参数转成 `Tun.DNSHijack` 的 `1.1.1.1:53, 1.0.0.1:53`。即：只有这两个 IPv4:53 地址被 TUN 劫持。
3. 进入 Mihomo 的查询按配置的 `dns` 解析。`RuntimeConfigBuilder.forVpn()` 强制 `dns.enable=true`、`dns.ipv6=false`，缺失时补 `fake-ip`/`fake-ip-range`；若 `nameserver` 为空则补 **`223.5.5.5`, `119.29.29.29`**，若 `default-nameserver` 为空也补这两个（`ClashConfig.kt:137-150`）。默认模板同样使用它们（`ClashConfig.kt:93-103`）。
4. 运行时**没有**设置 `dns.respect-rules`、`proxy-server-nameserver`、`dns.nameserver` 的代理后缀（如 `#PROXY`）、DoH/DoT 或 `fallback`。Mihomo 官方配置语义：`respect-rules` 默认 `false`，未特别指定的 `nameserver`/`fallback`/`nameserver-policy` 连接直连（参考文末官方/上游资料）。
5. 应用进程被 `addDisallowedApplication(packageName)` 排除在 VPN 之外（`VergeVpnService.kt:111`），Mihomo 自己的优化/保护出口走底层网络；因此这些上游 DNS 连接出底层接口，而不是再次进 TUN。

**结果**：默认模板或没有显式代理 DNS 的订阅，其域名查询会以**明文 UDP/53 直连 223.5.5.5 / 119.29.29.29**（中国公共 DNS），本地网络/ISP 与解析器都能看到查询域名，且解析结果可能是中国就近 CDN，而不是目标国家/代理出口视角。客户端 DNS（Android 向 1.1.1.1/1.0.0.1 发的查询）本身已进入 TUN，这属于“上游 DNS 离开隧道直连”的泄露，不是 DNS 完全绕过 VPN。

### 1.2 边界与不确定性

- 若用户 YAML 自己写了 `dns.nameserver`（如 `https://...`、`tls://...`、带 `#PROXY`/`#RULES` 后缀）或 `respect-rules: true`、`proxy-server-nameserver`，可能已经避免；应用不覆盖有效用户配置，但**不保证**。
- `default-nameserver` / `proxy-server-nameserver` 用于解析 DNS 服务器/代理节点域名，通常是直连 bootstrap 查询；即使业务 DNS 走代理，仍可能暴露代理服务器域名或 DNS 服务器域名。需按目标配置逐项设计，不能承诺“零 DNS 暴露”。
- 应用自身 OkHttp 请求（AI、订阅、探测等）被排除在 VPN 外，其系统 DNS 由底层网络解析，属于独立的直连路径。
- Android Private DNS（DoT）、应用硬编码 DNS（如 `8.8.8.8`）或 DoH 不受 `1.1.1.1:53` hijack 完全控制：TCP/853 或 HTTPS 会作为普通 TCP 流按规则路由（若走 IPv4 TUN），但不保证走代理；IPv6 时还会见下文旁路。
- 测试机 `ip -s addr` 仅观察到地址/接口（`rmnet_data1` 有全局 IPv6），**没有**抓包看到实际 DNS 查询目的地址；上述“默认直连”依据代码与 Mihomo 语义，置信度高，但未量化真实环境中的解析器与域名泄露。

## 2. WebRTC 泄露

### 2.1 本应用自身

- `app/build.gradle.kts` 依赖只有 Compose/AndroidX、OkHttp、SnakeYAML、zxing、libmihomo、Shizuku-embed 等；**没有** WebView、Chromium、WebRTC 或 ICE 库。
- 源码搜索 `android.webkit`、`WebView`、`WebRTC`、`STUN`、`ICE`、`iceServers` 在 `app/src/main/java` 与资源中无业务命中。
- 因此本应用没有浏览器式 WebRTC 本地 host candidate/STUN 泄露路径；本应用自身的 AI/订阅/探测走 OkHttp，按 `addDisallowedApplication` 直连底层网络（设计选择，不是 WebRTC）。

### 2.2 TikTok、浏览器等第三方应用

- 其他应用的 IPv4 TCP/UDP（包括 QUIC/WebRTC/STUN）都进入 `0.0.0.0/0` 的 TUN；没有按应用排除（只排除了本应用），所以 IPv4 路径下没有发现额外 WebRTC 专项泄露。
- **但 IPv6 旁路会影响它们**：若应用拿到 IPv6 地址（含 literal、DoH/DoT 返回的 AAAA、缓存/系统解析），`0.0.0.0/0` 只捕获 IPv4，IPv6 的 STUN/媒体/QUIC 会直接走底层网络，暴露真实 IPv6 或本地候选。此为“间接 WebRTC 泄露风险”，不是本应用 WebView 导致的。
- 本轮未用浏览器 WebRTC 测试页或 TikTok 媒体 UDP 抓包验证；需要下一轮按第 4 节测试计划确认。
- 没有 VPN kill switch：VPN 进程异常退出时系统回退底层网络，这是可用性/隐私策略问题，不等同于 WebRTC 特有泄露。

## 3. IPv6 旁路：跨 DNS/WebRTC 的设计缺口

- `VergeVpnService.kt:95-115` 只有 `addAddress("172.19.0.1", 30)`、`addRoute("0.0.0.0", 0)`、`addDnsServer` 两个 IPv4 DNS；没有 IPv6 地址、IPv6 路由、IPv6 DNS，也未调用 `allowFamily`。
- Android `VpnService.Builder` 语义：加入某地址家族地址会隐式允许该家族走 VPN；没有 IPv6 地址/路由时，IPv6 流量可以走底层网络（Android 官方文档与上游 VPN 实现均提醒 IPv6 bypass；参考 Android `VpnService.Builder`）。
- 运行时的 `root["ipv6"] = false`、`dns.ipv6 = false` 只控制 Mihomo 内部 DNS/出站行为，**不改变 Android TUN 路由**。测试机在审计时 `ip -o addr show` 显示 `rmnet_data1` 上有全局 IPv6 地址（240e:…，公开文档不记全地址），说明双栈网络条件现实存在。
- 审计时尝试通过 `am start-foreground-service` 启动已安装的 VPN 服务查看运行中路由，但服务 `exported=false`，shell 启动被权限拒绝（`Requires permission not exported from uid …`）；本轮没有取得 VPN 运行时的 `ip -6 route`/抓包数据，列为待验证。
- 影响：IPv6 DNS（硬编码/DoH）、WebRTC IPv6 候选、QUIC/HTTPS Happy Eyeballs 都可能绕过 TUN；TikTok 目标国家一致性也可能受 IPv6 出口真实位置影响。

## 4. 建议的修复与验证（按优先级）

### P0（下一优先版本，建议 v0.9.0“网络隐私加固”）

1. **IPv6 全捕获或显式封堵**
   - 方案 A（全捕获）：`Builder.addAddress("fd00::1", 64)` + `addRoute("::", 0)`，并把 IPv6 地址/路由交给 Mihomo TUN（`address` 参数支持 CIDR 列表，需在 `libmihomo` 的 gVisor 栈上验证 IPv6 TCP/UDP 与 DNS）；同时评估 `ipv6:false` 与 IPv6 DNS/AAAA 的行为。
   - 方案 B（不改 Mihomo IPv6 能力时）：在 TUN 上加入 IPv6 地址与 `::/0` 路由并由内核丢弃/明确 blackhole，避免底层泄露；需确认 IPv6 流量不会卡死 Happy Eyeballs 或需要回退 IPv4。
   - 验收：双栈 Wi-Fi/蜂窝下 `ip -6 route` 显示 `::/0 dev tun0`；访问 IPv6 echo 站点/浏览器 WebRTC 页面时源地址为代理出口或完全无 IPv6 出站；TikTok/浏览器 IPv4 正常。
2. **DNS 走代理 / 防泄露选项**
   - 增加“DNS 走代理（防泄露）”设置/运行时模式：为 Mihomo 生成或覆盖 `dns.respect-rules: true`、必要的 `proxy-server-nameserver`/`default-nameserver` 与 DoH/DoT 或 `#PROXY` 的上游 `nameserver`；无 `PROXY`/首 select 组的自定义配置要有回退。
   - 模板/默认订阅在无法走代理时至少标明“DNS 直连”，并在启动/设置页显示当前上游 DNS 模式与是否加密；不要把 223.5.5.5/119.29.29.29 伪装成“安全”。
   - 评估 `default-nameserver`/`proxy-server-nameserver` 的 bootstrap 最小暴露，使用 IP literal + 加密 DNS 减少泄露；应用自身 OkHttp 流量是否也走代理（可选项）单列。
   - 验收：用独立 DNS 收集器/抓包确认查询来自代理出口、无明文 UDP/53 去往中国公共 DNS；有/无用户自定义 `dns` 两种配置均给出明确结果；VPN 启动失败时仍给出手动 DNS 建议。
3. **泄露自检与诊断**
   - 设置页诊断卡新增：当前 VPN IPv4/IPv6 路由、DNS 上游、`respect-rules`、是否 `fake-ip`、当前出口 IPv6（有则显示）；可选“一键泄露检查”仅用户点击时访问公开 echo/DNS 服务，不自动上传。
   - WebRTC：本应用无自带 WebRTC 的结论写入 UI/文档；给 TikTok/浏览器验证步骤，或在下一版增加系统浏览器 WebRTC 测试提示（不内嵌 WebView）。
4. **回归测试**
   - JVM 单测覆盖 `RuntimeConfigBuilder` 的 DNS 规范化（保留用户 dns、补齐选项、不误改 IPv6 开关）。
   - 真机矩阵：Wi-Fi IPv6-only/双栈、蜂窝 IPv6、VPN 启动/停止、关闭代理后；抓包/`ip -6 route` 结果写入 `docs/ACCEPTANCE.md`；同时复测 TikTok “附近”/现有 CDN 影响。

### P1（随后）

- 中英日 UI 国际化（当前所有界面文案硬编码中文；系统语言切换后应用自身仍中文）。
- 远程 `rule-providers`/`proxy-providers` 可达性提示、`url-test`/`fallback` 嵌套策略组说明与手动选节点入口（v0.6.0 已有订阅下载重试与流量/到期）。
- 诊断卡增强：TikTok 命中规则、当前策略组/节点延迟/连接状态（只读、默认不上传）。
- 对话增强后续：可选模型/关闭、增强历史可撤销、直接发送原文入口的可用性/无障碍（本轮已实现两步发送与直接发送原文）。

### P2（中期）

- 可选设备指纹实验（默认不伪造、可恢复），多 OEM 兼容矩阵与测试，`RegionViewModel` 拆分与依赖注入、Compose UI/Robolectric 测试。
- 发布/隐私工程：在 release 说明固定“DNS/IPv6 防泄露”状态；应用自身流量代理开关；F-Droid/自建渠道评估。

## 5. 关键参考

- Mihomo DNS 文档（`respect-rules` 默认 false、`nameserver` 直连语义、`proxy-server-nameserver`）：<https://wiki.metacubex.one/en/config/dns/>；MetaCubeX 官方示例注释：<https://raw.githubusercontent.com/MetaCubeX/mihomo/72214858cf424211fbdae67dd75030609d4603dc/docs/config.yaml>
- Android `VpnService.Builder`（加入地址隐式允许地址家族、未声明的家族可走底层；`allowFamily` 语义）：<https://developer.android.com/reference/android/net/VpnService.Builder>
- Android VPN 实现中的 IPv6 旁路问题示例（Mullvad 等上游讨论）：<https://github.com/mullvad/mullvadvpn-app/pull/9360>
- 本项目源码：`app/src/main/java/io/github/moonlitpages/vergepocket/vpn/VergeVpnService.kt`、`engine/MihomoEngine.kt`、`core/ClashConfig.kt`、`app/build.gradle.kts`；依赖 `libmihomo-android v0.3.23` 的 `startTUN` / `tun.go`。

> 提醒：以上是 2027-01-02 的静态审计。实际 DNS 目的地址、IPv6 旁路与第三方 WebRTC 行为必须在启用 VPN 的双栈网络下抓包/`ip -6 route` 验证后才能升级为“已实测”。

## 6. v0.9.0 加固结果（2027-01-02）

- **IPv6 旁路（默认生效）**：`VergeVpnService.Builder` 增加 `fd00:1:2:3::1/64` 与 `::/0` 路由；`MihomoEngine.startTun` 地址参数为 `172.19.0.1/30,fd00:1:2:3::1/64`；`RuntimeConfigBuilder` 运行时首条规则为 `IP-CIDR6,::/0,REJECT,no-resolve`（原始 YAML 不变）。真机（Android 17 / HyperOS 4.0.2.0）确认 `tun0` 有 IPv6 地址、`ip -6 route` 的默认路由为 `dev tun0 table 1057`、`ip -6 route get 2001:4860:4860::8888` 走 `tun0`；`curl -4 https://1.1.1.1/` 返回 301，而 `curl -6 https://[2606:4700:4700::1111]/` 返回 `http=000`（超时），与 IPv6 REJECT 一致。仍**未抓包**；纯 IPv6 环境/其他 Android/OEM 未验证。
- **DNS 防泄露（可选，默认关闭）**：设置页“网络隐私”开关（`AppSettings.dnsLeakGuard`，DataStore `dns_leak_guard`）；开启时 `RuntimeConfigBuilder` 运行时把 `nameserver` 换为 `https://1.1.1.1/dns-query`、`https://1.0.0.1/dns-query`，设 `respect-rules: true`、`proxy-server-nameserver`（来自 `default-nameserver`），移除 `fallback`/`fallback-filter`/`nameserver-policy`/`direct-nameserver`，并在规则最前加入 `IP-CIDR,1.1.1.1/32,<目标组>,no-resolve` 与 `1.0.0.1/32,<目标组>,no-resolve`（目标组：`PROXY` → 首个 `select` → 首个策略组）。只改运行时副本，保存的 YAML 不变。真机开启后诊断显示“已开启（DoH 经目标策略组）”，VPN 热重载，`ping example.com` 解析为 IPv4 并成功、IPv4 HTTPS 仍 301；关闭后恢复。**未抓包**确认 DoH 实际出口；`proxy-server-nameserver` 的引导解析仍直连 `default-nameserver`（代理服务器域名可能暴露）；目标组选 `DIRECT` 或 1.1.1.1 被封锁时可能仍直连/解析失败，可关闭开关。
- **WebRTC**：本应用仍无 WebView/WebRTC/STUN 依赖；第三方应用的 IPv4 UDP 仍进 TUN，IPv6 路径现被 TUN 接管并 REJECT（影响 WebRTC/QUIC 的 IPv6 候选）；未做 TikTok/浏览器 WebRTC 抓包。
- **仍未做**：双栈与纯 IPv6 网络的 tcpdump/抓包证明 DNS 实际出口；其他 Android 16 及 OEM 回归；DNS 防泄露默认开启的决策；应用自身 OkHttp 流量是否也走代理的选项。

## 7. v0.15.0 网络隐私验证与 DNS 默认策略决策（2027-01-02）

### 7.1 真机可见证据（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- VPN 运行（TUN IPv4+IPv6 + 运行时 `IP-CIDR6,::/0,REJECT,no-resolve`）时：
  - `ip -6 route get 2001:4860:4860::8888` → `dev tun0 ... src fd00:1:2:3::1`；
  - `curl -4 -I https://www.gstatic.com/generate_204` → `HTTP/1.1 204 No Content`；
  - `curl -4 -I https://example.com` → `HTTP/1.1 200 OK`（域名解析成功，说明系统 resolver → Mihomo DNS 链路在本配置下可用）；
  - `curl -6 -I https://[2606:4700:4700::1111]/` → TLS connect error / 无响应（与 IPv6 流量在 TUN 中被 REJECT 一致，不是 IPv6 直连成功）。
- VPN 停止后 `tun0`/7890/app pid 清零；`locksettings`、Sogou 输入法、时区、TikTok 应用语言、mock GPS 均恢复。

### 7.2 仍未取得的关键证据

- 未安装可用 `tcpdump`、无 root；本轮没有抓到系统 resolver/上游 DNS 数据包，因此**没有证明** DNS 查询最终经哪个代理出口、是否仍有明文 UDP/53 去往默认名称服务器。
- 未在纯 IPv6 网络、其他 OEM/ROM 或蜂窝 IPv6-only 环境回归；`curl -6` 失败只说明 TUN 捕获/REJECT 生效，不证明纯 IPv6 网络可正常回退到 IPv4。
- `default-nameserver` 引导（223.5.5.5 / 119.29.29.29）在 DNS 防泄露开启时仍可能直连；代理节点域名/DoH 域名引导仍是潜在暴露点。

### 7.3 决策

**v0.15.0 保持 `dnsLeakGuard` 默认关闭（opt-in）**，不把 DoH 防泄露强行设为默认。理由：

1. 缺少抓包证明；默认开启会在无实测依据下改变所有配置的 DNS 路径。
2. 该模式会覆盖用户显式 `nameserver`/`fallback`/`nameserver-policy`/`direct-nameserver`，并依赖 TikTok 目标策略组与 1.1.1.1/1.0.0.1 可达；默认开启可能破坏自定义/内网 DNS 配置。
3. 引导解析仍直连 `default-nameserver`，即使开启也不是“零 DNS 暴露”方案；需先解决/验证引导暴露与纯 IPv6，再评估默认化。

建议需要严格 DNS 隐私的用户手动开启（设置 → 网络隐私）；在抓包、纯 IPv6 与其他 OEM 回归完成后，下一轮再决定是否改为默认开启或按配置类型自动启用。
