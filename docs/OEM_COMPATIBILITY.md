# OEM 兼容性矩阵与验证清单

> 更新：2027-01-02 · 适用发布：v0.14.0
>
> 本页区分“已真机验证”和“基于公开 Android 行为/厂商说明的提示”。除 Xiaomi 13 Ultra 外的厂商**尚未在本项目真机回归**；矩阵不是“已支持”的承诺，也不保证 TikTok 解锁或 CarrierConfig 写入一定成功。提示来自设置页的 `OemCompatibility`（只读 Build 厂商/品牌与 Android API，无网络、无额外权限）。

## 1. 当前实测环境

| 项目 | 值 |
|---|---|
| 设备 | Xiaomi 13 Ultra（`Xiaomi 2304FPN6DC`） |
| 系统 | Android 17 / SDK 37 / HyperOS 4.0.2.0 |
| 应用版本 | v0.13.0 / v0.14.0 使用的同一测试机；v0.13.0 已安装验证，v0.14.0 构建与回归见验收文档 |
| 权限/后端 | 内嵌 shizuku-embed；ADB shell 身份（UID 2000）与通知配对/无线调试路径已实际使用 |
| VPN | Mihomo `mihomo v1.19.36` / libmihomo-android v0.3.23；TUN IPv4+IPv6 接管；VPN 前台通知 |

已在该机完成（详见 [ACCEPTANCE.md](ACCEPTANCE.md) 第 23、24 节及历史章节）：

- 安装/升级、VPN 启动/停止、TUN 地址与 IPv6 默认路由、停止后无 `tun0`/7890 残留；
- 内嵌特权服务启动、SIM 读取、SIM1 国家码/运营商运行时覆盖与还原；
- 目标国家同步：时区、自动时区、TikTok 应用语言（经特权 shell）、定位权限、gps+network 模拟 GPS、VPN 出口组选择；
- 整机系统语言实验（Android 17 CAP / `system-locale.dex`）及恢复；
- 中英日界面与“跟随系统”持久化；VPN 前台通知本地化（重建通知时）；
- 设备指纹只读卡片、TikTok 连接诊断、远程 provider 状态、TikTok 出口组选择；
- 诊断复制、OEM 兼容提示（v0.14.0）与一致性判定（v0.14.0）。

尚未在该机（或任何机）验证：

- 其他 OEM / 其他 Android 版本真机回归；
- 纯 IPv6 网络与 tcpdump 抓包证明 DNS 实际出口；
- 实体相机扫描二维码、TikTok “附近”推荐、Android 13 以下系统语言；
- CarrierConfig 在 Android 16/17 之外的版本与 OPPO/OnePlus 等 ROM 上的隐藏 API 形式；
- Boot 后无线调试/后端/VPN 自动恢复（仅代码/既有 best-effort，未做完整重启链路）。

## 2. 兼容性矩阵

| 厂商族（`OemCompatibility`） | 代表 ROM | 真机回归 | 无线调试/内嵌后端 | CarrierConfig 覆盖 | 后台/通知 |
|---|---|---|---|---|---|
| Xiaomi / Redmi / POCO（`xiaomi`） | MIUI / HyperOS | **已测**：Xiaomi 13 Ultra / Android 17 / HyperOS 4.0.2.0 | 通知配对、ADB shell 身份已使用 | 本机 SIM1（US / AT&T）已写入并回读；重启/换卡后仍建议重应用 | 需允许自启动/后台、关闭电池优化；前台通知可见时更稳 |
| OPPO / OnePlus / realme（`bbk`） | ColorOS / OxygenOS / Realme UI | **未实测** | 用通知配对或手动端口/配对码；必要时电脑 ADB 或 Root 启动 | 部分 ROM 对 shell 身份的隐藏 API / OEM SPN 同步有差异；失败看“同步结果”并先还原 | 后台/省电限制可能回收服务；允许自启动 |
| Samsung（`samsung`） | One UI | **未实测** | Android 11+ 无线调试或电脑 ADB；保持前台 | 隐藏 API 兼容性随 One UI/Android 版本变化 | “休眠应用/深度休眠”可能回收服务；排除本应用 |
| Google（`google`） | Pixel / AOSP | **未实测** | Android 11+ 无线调试或电脑 ADB；标准路径 | 按 AOSP `CarrierConfigLoader` 路径实现，未真机回归 | 主要受 Doze/电池优化影响；允许通知并排除电池优化 |
| HUAWEI / HONOR（`huawei`） | EMUI / HarmonyOS / MagicOS | **未实测** | 通知配对/手动配对可能受 ROM 限制；电脑 ADB 或 Root 启动 | EMUI/HarmonyOS 实现可能不同；无 GMS 不影响基础功能 | “应用启动管理”可能限制后台；允许自启动并保持通知 |
| vivo / iQOO（`vivo`） | OriginOS / Funtouch OS | **未实测** | 无线调试可能被省电策略断开；保持前台/电脑 ADB | CarrierConfig 与 SPN 行为未实测 | “后台高耗电/自启动”限制较严格；手动允许 |
| 其他厂商（`other`） | 未收录 ROM | **未实测** | 通用流程：Android 11+ 无线调试或电脑 ADB/Root 启动 | 应用目标国家后逐项查看“同步结果”；可一键还原 | 允许通知/自启动/不限制电池；前台通知可见更稳 |

> “无线调试配对”需要 Android 11（API 30）及以上；Android 11 以下只能用电脑 ADB，或已 root 的设备使用“Root 启动”。这是 Android 平台限制，不是 OEM 差异。

## 3. 应用内 OEM 自检

设置页 **“OEM 兼容性提示（只读）”** 卡片显示：

- 读取到的 `Build.MANUFACTURER` / `Build.BRAND` 与归属厂商族；
- “实测范围”“无线调试配对”“CarrierConfig 与运营商覆盖”“后台与通知”四条提示；
- Android 11 以下自动改为电脑 ADB 提示；
- 明确声明目前仅 Xiaomi 13 Ultra / Android 17 实测，其他 OEM 未实测。

实现：`region/OemCompatibility.kt`（纯规则，无 I/O、无网络、无权限；单元测试 `OemCompatibilityTest` 覆盖厂商识别、Android 11 边界、Xiaomi/BBK/Samsung/未知厂商提示）。设置页现有诊断信息/设备指纹卡片保持不变。

## 4. 新 OEM 真机回归清单

建议按下列顺序验收；每项记录设备型号、Android/ROM 版本、结果与截图/日志摘要（不要包含订阅 URL、API Key、节点地址）：

1. 安装 APK，首次启动能生成默认配置；授权通知权限；
2. 首页启动 VPN，首次系统 VPN 授权，启动后 `tun0`/7890 正常，停止后无残留；
3. “解锁”页：启动内嵌特权服务（通知配对/手动配对/电脑 ADB/Root 启动），确认 UID 2000 或 root；
4. 读取 SIM1/SIM2；执行“应用目标国家”，逐项核对“同步结果”；
5. 核对 SIM 国家码/运营商覆盖在系统设置中生效；执行“还原”后回读；
6. 核对系统时区、自动时区、TikTok 应用语言、定位权限、模拟 GPS（gps+network）；
7. 首页切换策略组并确认出口；点“验证出口国家”（经当前 VPN 出口，仅用户点击）；
8. 设置页检查设备指纹（Build 原值）、TikTok 连接诊断、Provider、OEM 兼容性提示；
9. 中英日界面切换与强停重启持久化；英文/日文 VPN 通知（停止后重新启动）；
10. 重启设备（以及换卡/系统更新后）重复第 2–5 步，记录哪些恢复是自动、哪些需要手动；
11. 可选：Android 11 以下/无 GMS/纯 IPv6 网络专项记录。

## 5. 已知限制与风险

- **CarrierConfig 覆盖是运行时/会话覆盖**，不是修改实体 SIM；重启、系统更新、换卡或系统重建 CarrierConfig 后可能需要重新应用。失败时以“同步结果”为准，不会把失败当成功。
- **OEM SPN/状态栏同步**、隐藏 API 调用受厂商 ROM 影响；OPPO/OnePlus、部分 Android 16/17 ROM 在 README 与历史验收中已列为风险点，但未在本项目真机确认。
- **后台**：VPN 用前台服务（`specialUse`），开机广播 best-effort；厂商省电/自启动策略可能阻止恢复。
- **语言**：应用内中英日界面是显示层翻译，不改系统 locale；系统弹窗/系统 UI 仍随系统。OEM 提示文字也走该显示层。
- **OEM 自检不探测隐藏 API**，只读 `Build` 与 SDK；因此它不会判断某个 ROM 当前是否真的允许 CarrierConfig 写入。
- 应用不内置节点/订阅/API Key，也不分发 TikTok；发布扫描无真实订阅 URL/API Key/token。

## 6. 关联文档

- [README](../README.md)：功能总览、发布校验、快速上手；
- [ACCEPTANCE.md](ACCEPTANCE.md)：第 7.16/24 节（v0.13.0）与本轮兼容性回归；
- [ROADMAP.md](ROADMAP.md)：P2 剩余项与 v0.9.1 网络隐私验证；
- 源码：`app/src/main/java/io/github/moonlitpages/vergepocket/region/OemCompatibility.kt`、`RegionConsistency.kt`、`SettingsScreen.kt`。
