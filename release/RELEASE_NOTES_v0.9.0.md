# Clash Vergepocket for Android v0.9.0

网络隐私加固：IPv6 流量默认被 Android TUN 接管并在运行时 REJECT，封堵双栈网络下的 IPv6 旁路；新增可选的 **DNS 防泄露** 开关（DoH 经 TikTok 目标策略组 + `respect-rules`），并在诊断卡中显示 DNS 防泄露与 IPv6 路由状态。DNS 防泄露默认关闭（实验），需要在“设置 → 网络隐私”手动开启。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增

### IPv6 防旁路（默认生效）

- `VergeVpnService.Builder` 现在同时添加 IPv6 地址 `fd00:1:2:3::1/64` 与 `::/0` 路由，并使 VPN 的 IPv4 `0.0.0.0/0` 与 IPv6 `::/0` 默认路由都指向 `tun0`。
- `MihomoEngine.startTun()` 的 `address` 参数扩展为 `172.19.0.1/30,fd00:1:2:3::1/64`，让 Mihomo 的 gVisor TUN 同时知道 IPv6 地址；`ipv6:false` 与 `dns.ipv6:false` 仍保持 IPv4 优先的 DNS/出站语义。
- `RuntimeConfigBuilder.forVpn()` 在运行时规则最前插入 **`IP-CIDR6,::/0,REJECT,no-resolve`**，使所有被 TUN 接管的 IPv6 流量在 Mihomo 中被拒绝（不会从底层网络泄漏）；原始保存的 YAML 不改。`mode=global` 下同样生效。
- 首页说明更新为“VPN 出口以 IPv4 为主；Android TUN 同时接管 IPv6 并 REJECT”。

### DNS 防泄露（可选，默认关闭）

- 设置页新增 **“网络隐私”** 卡片与 **“DNS 防泄露（实验：DoH 走目标策略组）”** 开关（`AppSettings.dnsLeakGuard`，DataStore `dns_leak_guard`）；切换时若 VPN 已连接会热重载运行时配置，不重启 VPN 授权。
- `RuntimeConfigBuilder.forVpn(config, mode, dnsLeakGuard=true)` 在存在策略组时：
  - 运行时 `dns.nameserver` 设为 `https://1.1.1.1/dns-query`、`https://1.0.0.1/dns-query`（Cloudflare DoH，IP 字面量，无需解析主机名）；
  - `dns.respect-rules = true`，并在规则最前加入 `IP-CIDR,1.1.1.1/32,<目标策略组>,no-resolve` 与 `IP-CIDR,1.0.0.1/32,<目标策略组>,no-resolve`，让 DoH 连接按目标策略组（优先 `PROXY`，否则首个 `select`，否则首个策略组）走代理；
  - `dns.proxy-server-nameserver` 设为现有 `default-nameserver`（为空时用 `223.5.5.5`/`119.29.29.29`）作为代理节点域名引导解析；
  - 运行时移除 `fallback`、`fallback-filter`、`nameserver-policy`、`direct-nameserver` 等可能让部分查询直连的字段；**只改运行时副本，不修改保存的 YAML**。
- 设置页与诊断卡新增 DNS 防泄露状态、`VPN 路由：IPv4 + IPv6 接管（IPv6 流量 REJECT）` 文案。默认关闭以兼容自定义 DNS/受限网络；开启后如 DoH 被墙或目标组选中 `DIRECT`，可能仍为直连或解析失败，可关闭开关回退。

### 测试与验证

- 单测 **15 个套件 / 98 项，0 失败 / 0 错误 / 0 跳过**；`ConfigEditingTest` 新增 `dnsLeakGuardRoutesDohViaTargetGroupAndKeepsSavedConfig`，并扩展运行时变换测试断言 IPv6 REJECT 规则与保存的 YAML 不变。
- `:app:testDebugUnitTest :app:assembleRelease` 成功；versionCode **12** / versionName **0.9.0**；无新增权限/依赖。
- 真机（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0，设备由 Android 16 OTA 升级后）：
  - 安装 v0.9.0，诊断卡显示 `Clash Vergepocket for Android 0.9.0`、`Android 17（SDK 37）`、`DNS 防泄露：关闭`、`VPN 路由：IPv4 + IPv6 接管（IPv6 流量 REJECT）`。
  - VPN 运行时 `ip -o addr show`：`tun0` 有 `172.19.0.1/30`、`fd00:1:2:3::1/64` 与 link-local IPv6；`ip -4/-6 route show table all`：`default dev tun0 table 1057` 同时存在于 v4 与 v6；`ip -6 route get 2001:4860:4860::8888` 返回 `dev tun0 ... src fd00:1:2:3::1`。
  - IPv4 出站 `curl -4 https://1.1.1.1/` 返回 `301`；IPv6 出站 `curl -6 https://[2606:4700:4700::1111]/` 返回 `http=000`（5 秒超时），与 IPv6 REJECT 一致。
  - 开启“DNS 防泄露”后界面开关即时为选中，诊断卡显示 `DNS 防泄露：已开启（DoH 经目标策略组）`，VPN 热重载后仍可解析并访问 `example.com`（ping 得到 IPv4 地址并成功；IPv4 HTTPS 仍 301）；关闭开关后诊断显示关闭、VPN 继续运行。
  - 测试后停止 VPN/强停应用：`tun0` 消失、v6 默认路由消失、7890 无监听、app pid 为空；恢复 `locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai+自动时区、TikTok locale []、mock GPS 0。
  - 最终 APK（哈希 `8218…`）重新构建后已再次 `adb install -r` 成功；真机完整功能验证基于同版本候选包（仅首页 IPv6 说明文案在最终包更新）。

## 未验证 / 限制

- **没有抓包**：未用 tcpdump 验证 DoH 查询确实从目标代理出口发出，也未在 Android 17 之外/纯 IPv6 网络测试；`ip -6 route` 与 IPv4/IPv6 curl 对照是当前证据。
- DNS 防泄露默认关闭；开启只支持 IPv4 DoH `1.1.1.1/1.0.0.1`，若网络封锁 1.1.1.1 或目标策略组选择 `DIRECT`/无可用代理，可能解析失败或仍直连；`proxy-server-nameserver` 的引导解析仍直连 `default-nameserver`，代理服务器域名可能暴露。
- 第三方应用（TikTok/浏览器）的 WebRTC/QUIC 行为未做真机抓包；本应用自身无 WebView/WebRTC 栈。IPv6 流量被 REJECT 后依赖应用 Happy Eyeballs 回退 IPv4，极端仅 IPv6 的环境不可用。
- v0.8.0 的提示词增强/普通文本兜底、v0.7.0 系统语言、v0.6.0 诊断等既有未验证边界不变（见 ACCEPTANCE）。

## 校验值

| 项目 | 值 |
| --- | --- |
| APK 文件 | `clash-vergepocket-for-android-0.9.0-release.apk` |
| 大小 | **76,735,239 字节**（约 73.2 MiB） |
| SHA-256 | `8218f4a070a3dcb182dbbf7e52958a40bb81e3e73bac9a6084d35a9aa8f352b7` |
| 签名证书 SHA-256 | `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634` |
| versionCode / versionName | 12 / 0.9.0 |

同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 20 节、[docs/NETWORK_LEAK_AUDIT.md](../docs/NETWORK_LEAK_AUDIT.md) 与 `docs/ROADMAP.md`。
