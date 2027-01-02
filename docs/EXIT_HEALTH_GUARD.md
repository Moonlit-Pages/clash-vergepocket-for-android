# 出口健康守护（日本 / 美国）

> v0.15.0 · 适用于目标国家为 **JP 或 US** 的 TikTok 流量；同时支持内置国家档案和“自定义目标档案”（按档案的两位国家码判定）。默认开启，可在设置页 **“目标出口健康守护（日本 / 美国）”** 关闭。

## 1. 策略（用户确认）

当 TikTok 目标策略组的出口“线路不佳”时：

1. 先看当前选中的叶子节点是否属于目标国家，且在 1500 ms 内可用；是则保持不动。
2. 否则在 TikTok 目标策略组（含可切换的嵌套 select 子组）中寻找**同国**候选，依次探测，选择延迟最低的健康节点并切换。
3. 若没有健康同国节点（或切换失败），**只在 Mihomo 运行时规则中 REJECT TikTok 域名**，不把 TikTok 排除出 VPN，也不把其他流量切到别国；健康节点恢复后自动解除 REJECT。
4. 不改保存的 YAML；只改交给内核的运行时副本与当前策略组选择。

## 2. 参数与边界（实现）

| 项目 | 值 |
|---|---|
| 生效条件 | `settings.exitHealthGuardEnabled == true`；目标码为 `JP`/`US`（含自定义档案）；模式为 `rule`；VPN 运行中 |
| 检查周期 | 约 30 秒（VPN 启动后立即检查一次） |
| 健康阈值 | 核心 `testDelay` 成功且 `1..1500 ms`（`generate_204`，单次超时 3 秒） |
| 候选上限 | 当前同国叶子 + 规划器列出的同国叶子，去重后最多 5 个 |
| 可切换范围 | TikTok 目标 select 组 + 其直接嵌套 select 子组；url-test/fallback 等自动组不手动切换 |
| REJECT 范围 | `TikTokRules.DOMAIN_SUFFIXES` 对应的 `DOMAIN-SUFFIX,<domain>,REJECT`（运行时规则，位于规则列表顶部） |
| 运行位置 | `VergeVpnService` 的协程循环（与 VPN 同生命周期；App 进程被结束后由下次启动重新判断） |
| 默认值 | 开启（DataStore `exit_health_guard`） |

实现：
- 纯逻辑：`region/data/ExitHealthGuard.kt`（`resolveLeaf`、`candidateLeaves`、`decide`；无 I/O）与 `CountryExitPlanner.plans(...)`（列出全部同国候选与切换路径）。
- 运行时：`RuntimeConfigBuilder.forVpn(..., rejectTikTokDomains = ...)` 仅在 `VpnRuntime.exitGuardRejectTikTok` 为真时前置 TikTok REJECT 规则；`VergeVpnService` 的 `guardJob` 每 30 秒调用 `MihomoEngine.queryProxies/testDelay/changeProxy`，必要时热重载运行时配置。服务重载采用 pending 队列，避免守护切换与用户重载互相覆盖。
- 设置页：开关 + 状态（“守护中 · 当前出口 … · N ms” / “无健康同国出口，已暂停 TikTok（其他流量继续走 VPN）” / “等待 VPN 连接（仅规则模式 / 日本或美国目标生效）” / “已关闭”）。
- 配套：`OemCompatibility` 等既有功能不受影响；无新增权限。

## 3. 测试

- `ExitHealthGuardTest` 5 项：
  - `CountryExitPlanner.plans` 列出根组与嵌套 select 组的全部同国叶子及正确切换路径；
  - 当前节点同国且延迟 300 ms → 不切换、不 REJECT；
  - 当前节点 2000 ms 或当前为第三国节点 → 选择延迟最低健康同国节点（含嵌套组路径）；
  - 无健康同国节点（空/1700 ms/null）→ 只 REJECT TikTok，US 同理；
  - 嵌套 `now` 解析与环检测。
- `RuntimeTikTokRejectTest` 2 项：REJECT 规则只在运行时副本前置、原配置不变；守护不激活时不添加。
- 全部单测 **23 套件 / 128 项通过**（v0.15.0）。
- 真机（Xiaomi 13 Ultra / Android 17，v0.15.0）：目标为自定义 US 档案、规则模式、VPN 运行时，设置页状态显示 **“守护中 · 当前出口 🇺🇸美国01- Netflix丨OpenAI · 772 ms”**。本轮未能在真机强制制造“无健康同国节点”的状态；该分支由纯逻辑/运行时规则单测覆盖。

## 4. 真机与隐私验证（同轮）

- VPN 运行时：`ip -6 route get 2001:4860:4860::8888` → `dev tun0`；IPv4 `https://www.gstatic.com/generate_204` 返回 204，域名 `https://example.com` 解析并返回 200；IPv6 `https://[2606:4700:4700::1111]/` 连接失败（与运行时 `IP-CIDR6,::/0,REJECT` 一致）。
- DNS 防泄露默认策略：**保持默认关闭**，详见 [NETWORK_LEAK_AUDIT.md](NETWORK_LEAK_AUDIT.md) 的 v0.15.0 决策小节；无 root/tcpdump 抓包与纯 IPv6/其他 OEM 仍待后续。
- 未验证/边界：健康阈值是 `generate_204` 的启发式，不等于 TikTok 实际体验；每轮最多 5 个候选；切换自动组不可用；REJECT 仅域名规则（纯 IP 连接可能不命中）；服务循环依赖 App 进程；自定义档案按档案国家码映射内置 JP/US 档案进行节点匹配。
