# Clash Vergepocket for Android v0.16.0

本次为 **验证与测试增强版**：没有修改运行时功能代码；补上目标城市“应用目标国家”的整机时区/模拟 GPS 端到端证据，并新增一条可控的 **对话增强超时故障注入单测**。运行时行为与 v0.15.0 相同。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版变更

### 1. 城市选择 → 应用目标国家 → 整机时区/模拟 GPS 真机端到端

- 在 Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0 上，内嵌特权服务以 ADB shell 身份运行（UID 2000）时，对目标国家为 US 的档案执行：
  - **Los Angeles** 已选状态点击“应用目标国家（sync device with VPN exit）”：
    - `getprop persist.sys.timezone` = `America/Los_Angeles`；
    - `settings get global auto_time_zone` = `0`（应用目标国家会关闭自动时区，避免网络时间改回）；
    - `dumpsys location`：`gps provider [mock]` 与 `network provider [mock]` 的 last location 均为 `34.052200,-118.243700`（mock）；
    - TikTok 应用语言保持 `en-US`；系统语言保持 `en-US`（目标 US 默认值，未开启整机语言自动切换）；
  - 通过参考城市下拉切回 **New York** 并再次点击“应用目标国家”：
    - `persist.sys.timezone` = `America/New_York`；
    - `gps provider [mock]` 与 `network provider [mock]` 的 last location 均为 `40.712800,-74.006000`（mock）；
    - 自动时区仍为 `0`，TikTok 语言仍为 `en-US`。
- 结论：所选城市会进入目标档案并贯穿现有“应用目标国家”流程，整机时区与 gps/network mock 提供者坐标同步切换到所选城市；切回 New York 后两处均恢复。未改动运行时逻辑。
- 真机证据：`ui-v0160-*` / `v0160-loc-la.txt` / `v0160-loc-ny.txt` 等快照保存在主机临时目录（未提交），完整摘要见 `docs/ACCEPTANCE.md` 第 27 节。

### 2. 超时故障注入单测

- `OpenAiClientTest` 的 `MiniHttpServer` 支持延迟响应：新增 `/slow/chat/completions`（延迟 1200 ms）。
- 新增 `completeTextTimeoutMapsToReadableFailure`：用短超时客户端（readTimeout 200 ms、callTimeout 3 s、不重试）调用延迟端点，断言：
  - `completeText` 返回失败，错误信息包含“请求超时”（`OpenAiClient` 将 SocketTimeoutException 映射为可读失败）；
  - 错误信息不包含 API Key；
  - 在 1 秒内触发超时（不等待 1200 ms 响应）。
- 单测总数 **23 套件 / 129 项全部通过**。

## 真机与构建校验

- APK：`clash-vergepocket-for-android-0.16.0-release.apk`
- 大小：**76,909,871 字节**（与 v0.15.0 相同；无运行时变更）
- SHA-256：`a9fd7e3e63dec95a31c237f10a88e9908d012663e754d26489f978b2c46c6c08`
- versionCode / versionName：**19 / 0.16.0**；签名证书 SHA-256 不变（`1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`）
- 单测：**23 套件 / 129 项全部通过**；`:app:testDebugUnitTest :app:assembleRelease` 成功（3 分 12 秒）。
- 无新增权限/依赖；GeoData 不变（country.mmdb 7,671,268 / geoip.dat 16,876,236 / geosite.dat 4,410,457 字节；system-locale.dex 2,704 字节）。
- 安装到 Xiaomi 13 Ultra 验证 versionCode 19/name 0.16.0；本轮未重新跑全套用户流程（运行时与 v0.15.0 相同）。
- 发布前扫描无真实订阅 URL/API Key/token/keystore 密码。

## 已知边界

- 城市应用验证只在 Xiaomi 13 Ultra / Android 17 上进行；其他 OEM、应用语言/系统语言同步、双 SIM 等多场景未在本轮重复验证。
- 超时故障注入为 JVM 单测（本地 HTTP 延迟 + readTimeout），不是真实模型服务的网络超时；测试约耗时 1.2 秒。
- 出口守护、DNS 默认关闭、隐私抓包/纯 IPv6/其他 OEM、RegionViewModel 完整拆分与 Compose/Robolectric UI 测试仍待后续（v0.17.0 计划处理 RegionViewModel 与 Compose/Robolectric）。
- v0.15.0 已公布的限制（REJECT 分支未真机强制、城市选择未再次应用等）在本版通过上述端到端验证覆盖城市部分；其余不变。

## 关联文档

- [RELEASE_NOTES_v0.15.0.md](RELEASE_NOTES_v0.15.0.md)、[ACCEPTANCE.md](../docs/ACCEPTANCE.md) 第 27 节、[ROADMAP.md](../docs/ROADMAP.md)、[EXIT_HEALTH_GUARD.md](../docs/EXIT_HEALTH_GUARD.md)、[NETWORK_LEAK_AUDIT.md](../docs/NETWORK_LEAK_AUDIT.md) 第 7 节。
