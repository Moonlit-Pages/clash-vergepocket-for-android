# Clash Vergepocket for Android v0.3.0

开箱即用升级：内置并自动部署 GeoIP/GeoSite，修复 TUN 的 TCP 转发，订阅导入时自动补齐 TikTok 规则；同时并入大配置对话与 JSON 输出加固。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 升级亮点

### 1. 内置 GeoIP / GeoSite，并自动部署
- APK 内置 MetaCubeX `meta-rules-dat`（GPL-3.0-only）的 `country.mmdb`、`geoip.dat`、`geosite.dat`。
- 首次启动 VPN 或升级内置数据版本后，应用自动把它们复制到私有内核目录；之后重复启动直接跳过。
- 含 `GEOIP`/`GEOSITE` 规则的订阅不再需要先联网下载 `country.mmdb` 才能启动 VPN。
- 内置数据来源、版本（`latest`，published 2027-01-01T03:01:44Z）与 SHA-256 见 `THIRD_PARTY_NOTICES.md`。

### 2. TUN 的 TCP 修复正式发布
- TUN 栈固定为 `gvisor`（0.2.1 公开版的 `system` 栈只能转发 DNS/UDP，TCP 会超时）。
- 真机（Xiaomi 13 Ultra，Android 16）验证：TUN 下 TCP 日志出现 `match GeoIP(cn) using DIRECT` 与经香港节点的代理转发。

### 3. 订阅自动补齐 TikTok 代理规则
- “订阅 URL 导入”或“更新订阅内容”得到的配置，若**完全没有 TikTok 域名规则**且存在 `PROXY` 或任一 `select` 策略组，会在保存前自动补充 20 条 TikTok/ByteDance 域名规则（插在第一条 `MATCH` 前），并在消息中提示新增条数与目标组。
- 订阅已有自己的 TikTok 规则，或没有可选策略组时不会改写；手动按钮仍然保留。

### 4. 对话配置与 JSON 输出加固
- 大配置（>80,000 字符）只发送精简摘要并返回局部补丁 `patch.ops`，在本机完整 YAML 上应用并校验；小配置保留完整 YAML 协议。
- 对话请求默认携带 `response_format: {"type":"json_object"}`；服务返回 HTTP 400/422 时自动回退一次为最小请求体，其他错误不重试。
- 系统提示明确：即使只是解释、拒绝或无法执行，也必须返回 JSON 对象。
- 修复：合并模式新增规则插入首个 `MATCH` 前；对话修改激活配置的 `mode` 时同步运行模式；对话历史按字符预算裁剪，避免历史中的完整 YAML 再次超出上下文。

### 5. 其他
- 修复 VPN 热重载后首页仍显示旧配置名（`reloadProxy` 成功后更新运行状态）。
- 版本：`versionCode 4`、`versionName 0.3.0`；minSdk 26、targetSdk 35、compileSdk 36；ABI：`arm64-v8a`、`armeabi-v7a`、`x86_64`（不支持 32 位 x86）。

## 安装与首次使用

1. 下载并安装 `clash-vergepocket-for-android-0.3.0-release.apk`（与旧版同签名，可覆盖升级；首次安装需允许“未知来源”）。
2. 准备并购买自己的代理订阅（本项目不提供）。在“配置”页点“订阅 URL 导入”，粘贴订阅地址；导入时会校验，通过后保存并按需自动补齐 TikTok 规则。把配置设为“当前”。
3. 回首页点“启动代理”，在系统弹窗允许 VPN。内置 GeoIP/GeoSite 会自动部署，无需另行准备。
4. 如需改变 TikTok 的地区识别：在“解锁”页完成 **步骤 1** 无线调试配对并“启动特权服务”，**步骤 2** 为活动 SIM 选择目标国家码/运营商并“保存生效”，**步骤 3** 确认 TikTok 规则存在并启动 VPN（需有海外出口）。
5. 自行安装正版 TikTok 并用可用账号登录。

## 仍需你手动完成（无法由本应用替代）

- 拥有可用的海外订阅/节点；应用不提供也不销售订阅。
- 无线调试配对、内嵌特权服务启动、SIM 覆盖是 Android 系统授权操作，部分 ROM/双卡场景可能不接受，应用不能也不应绕过。
- TikTok 账号登录、地区/设备风控、语言/时区/定位等不在本应用控制内；**TikTok 实际视频播放未完成端到端验证**，不保证所有账号/地区都能直接浏览。
- `rule-providers` 及配置顶层 `geox-url` 指向的远程文件仍按配置联网获取；网络不可达时仍可能影响启动或规则生效。应用不提供自定义 geodata 导入界面。

## 已知问题与限制

- “停止代理”后个别失败状态下，本机 `127.0.0.1:7890` 监听可能残留；本轮未修改停止清理逻辑，请勿视为已修复（VPN 停止后系统不再把流量发给 TUN）。
- 若对话服务以 400/422 拒绝 JSON 模式，回退后仍需模型自行遵守提示；返回非 JSON、被截断或被内容策略拒绝时应用会拦截并提示重试，不会修改配置。
- 大配置摘要只列出部分规则索引；未列出的规则不能按索引修改。
- 对话不能直接操作 SIM 覆盖、无线调试配对、内嵌特权服务或 TikTok 登录。
- 模型服务商、订阅 URL 与节点信息的数据边界见仓库 README 的“密钥与隐私”。
- 无应用内更新、无定时订阅刷新；后台/开机自启受 OEM 省电策略影响。

## 验证与校验

- 自动化测试：8 个套件 **60 项，0 失败、0 错误、0 跳过**；`BUILD SUCCESSFUL in 4m 51s`。
- 真机（Xiaomi 13 Ultra，Android 16 / HyperOS 3.0）：覆盖安装成功（versionCode 4）；VPN 启动，日志确认内置 GeoIP 匹配与 `gvisor` TUN 的 TCP 代理转发；真实 DeepSeek 在 JSON 模式下返回并被解析为“mode = rule；策略组数量 = 15 个；规则数量 = 1559 条。未做任何修改。”。
- 未在真机验证：订阅自动补齐 UI 全流程（由 3 项单测覆盖）、`7890` 残留修复、TikTok 实际视频播放。

| 项目 | 值 |
| --- | --- |
| APK 文件 | `clash-vergepocket-for-android-0.3.0-release.apk` |
| 大小 | 76,380,377 字节（约 72.8 MiB） |
| SHA-256 | `68743b919d9753487c8cb4255ee049a4898cadaa00b3d9603bf1e187a9f75d42` |
| 签名证书 SHA-256 | `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634` |
| versionCode / versionName | 4 / 0.3.0 |

同一 Release 还附带 `SHA256SUMS` 文件。详细验收记录见仓库 `docs/ACCEPTANCE.md` 第 12 节，版本历史见第 7 节；构建与许可说明见 `README.md` 与 `THIRD_PARTY_NOTICES.md`。
