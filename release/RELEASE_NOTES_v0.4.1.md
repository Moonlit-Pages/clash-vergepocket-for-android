# Clash Vergepocket for Android v0.4.1

P0 稳定性与验证版本：修复停止后 7890 监听残留、模拟 GPS 重启自动恢复（服务可用时）、经代理验证真实出口 IP 国家、相册二维码导入与确认框、GitHub Actions CI/发布工作流；另在真机观察 TikTok 视频流。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr、JourneyApps 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版改动（P0）

### 1. 修复“停止代理”后 127.0.0.1:7890 监听残留
- 根因：`libmihomo v0.3.23` 的 `stopListener` / mihomo `listener.Cleanup()` 仅关闭 TUN listener；混合/HTTP 入站监听（`mixedListener`）只有在 `isRunning=true` 时经 `ReCreateMixed(0)` 才能关闭。`quickSetup` 失败还会把 `isRunning` 复位为 false 而监听已启动。
- 修复：`MihomoEngine.stopTun()` 依次调用 `startListener`（确保运行态）→ `updateConfig {"mixed-port":0}`（触发 `ReCreateMixed(0)` 关混合端口）→ `stopListener` → `Clash.stopTun()`；每次动作有 2.5 秒超时，失败不阻塞后续清理。
- **真机验证（Xiaomi 13 Ultra / Android 16）**：连续 10 次“停止代理 → 启动代理”，**10/10 次停止后 `ss -ltn` 无 7890，10/10 次重新启动后 VPN 连接且 7890 恢复监听**。

### 2. 模拟 GPS 重启后自动恢复
- `SettingsStore` 新增 `mockGpsCountry`（DataStore）；应用目标国家且模拟 GPS 成功时记住目标国家；点“移除模拟 GPS”清除期望。
- 解锁页打开且特权服务运行、或快照由未运行转为运行中时，若检测到系统测试提供者已丢失，只重新应用目标国家的 `gps` + `network` 模拟定位，不改时区/SIM/语言/权限。
- 卡片文案更新为“重启后在特权服务可用时打开解锁页会自动恢复”；仍保留“移除模拟 GPS（恢复真实 / 网络定位）”。
- **真机验证**：应用 US 目标（模拟 40.7128,-74.006 生效）→ 用 adb 移除 gps/network 测试提供者（计数 0）→ 切到首页再回解锁页 → 自动恢复为 2 个 mock 提供者，坐标为 40.712800,-74.006000，同步结果追加「已自动恢复模拟 GPS（目标 US · 纽约）」。

### 3. 验证真实出口 IP / 国家（经当前 VPN 出口，用户点击才触发）
- 新增 `core/ExitCountryProbe.kt`：通过本机 Mihomo mixed-port 代理，先请求 `https://www.cloudflare.com/cdn-cgi/trace`（解析 `ip`/`loc`），失败再请求 `https://ipinfo.io/json`（解析 `ip`/`country`/`country_name`）；解析器有 4 项单测。
- `MainViewModel.probeExitCountry()` 读取当前激活配置的 `mixed-port`（缺省 7890）；解锁页目标国家卡片新增“出口 IP”行（IP · 国家 · 来源）与“验证出口国家（经当前 VPN 出口）”按钮；与目标国家一致/不一致/未检测分别显示。VPN 停止时清空上次结果；不写日志、不上传订阅信息。
- **真机验证**：目标 US、出口节点 `Proxy → 🇺🇸美国01- Netflix丨OpenAI` 时点击按钮，约 12 秒后显示「23.247.137.197 · US · 来源 cloudflare」「与目标一致」。
- 边界：仅在点击按钮时访问上述公共 IP 查询服务；应用不自动探测；如节点名不匹配但菜单为 `url-test`/`fallback`，仍需手动选择。Cloudflare/ipinfo 可达性受网络影响，失败时回退/报错并保留其他同步结果。

### 4. 相册二维码识别与确认对话框
- 新增 `core/QrImageDecoder.kt`（ZXing 像素解码，支持反色，最多尝试 normal/inverted）与 3 项单测（生成 QR 像素解码、反色 QR、非 QR 返回 null）。
- 配置页在“扫码导入订阅（二维码）”下新增 **“从相册选择二维码图片”**（`ActivityResultContracts.GetContent("image/*")`，最长边缩放到 1600px 后解码）。
- 相机扫码与相册识别都改为先弹 **“从二维码导入订阅？”确认框**：仅显示来源主机（不显示完整含令牌 URL）、可选显示 QR 的 `name`；点“下载并导入”才调用现有 `importFromUrl`（下载→校验→自动补 TikTok 规则→保存→打开）。取消不导入。
- **真机验证（合成订阅，非真实订阅）**：用临时本地 HTTP 服务提供合成 Clash YAML；生成二维码 `http://127.0.0.1:18080/sub` 推入相册 → 点“从相册选择二维码图片” → 系统照片选择器选中 → 确认框显示「来源主机：127.0.0.1」→ 点“下载并导入” → 服务器收到 `GET /sub 200` → 新配置出现在列表「来自 127.0.0.1」并打开详情「校验：通过，0 条提示」。测试配置留在测试机，未上传。
- 相机扫码界面/权限/预览仍可用（v0.4.0 已验证）；**直接用相机对着实体二维码解码仍未在真机完成**。

### 5. CI / 发布工作流
- `.github/workflows/android.yml`：push(main)/PR 运行 `:app:testDebugUnitTest :app:assembleDebug`（JDK 21、SDK 36、Build-Tools 36.0.0、NDK 29、CMake 3.31.6、Gradle 8.14.3），上传测试报告。
- `.github/workflows/release.yml`：GitHub Release published 或手动 dispatch 时读取仓库 secrets `KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_PASSWORD`、`KEY_ALIAS`，构建签名 Release、生成 `SHA256SUMS` 并 `gh release upload`。**需在仓库配置上述 secrets；本轮未在本机运行 GitHub Actions**。

### 6. TikTok 真机观察（P0 验证项）
- 测试机 TikTok 包为 `com.ss.android.ugc.trill`（在支持列表内）。启动后进入 **For You 视频流**：可见视频画面、`Like video` / 评论 / 收藏 / 分享 / 原声控件，画面文字含 “Los Angeles”；3 秒间隔两次截图内容不同（1,548,411 vs 773,822 字节），`dumpsys media_session` 列出该包。
- **限制**：该版本底部仅有 `Following` / `For You` / `Home` / `Friends` / `Profile`，**没有 Nearby/附近标签**；未验证“目标国家附近推荐”，也未确认账号地区归属。只能说明视频流可加载并有画面变化，不能宣称附近推荐已验证；账号与登录态属于测试机现有数据，未记录到仓库。

## 验证摘要

- 单测：**12 个套件 83 项，0 失败/错误/跳过**（新增 `ExitCountryProbeTest` 4、`QrImageDecoderTest` 3）。
- 构建：`:app:testDebugUnitTest :app:assembleRelease` 成功（最终增量 1 分 11 秒；首次全量构建 2 分 10 秒）；APK **76,685,265 字节**，SHA-256 `e85cdadb0c17e19f9098ff48770eff53237b35abe58842582e1fe36704f8284c`；versionCode **6** / versionName **0.4.1**；签名证书 SHA-256 仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；minSdk 26 / targetSdk 35 / compileSdk 36。
- 无新增权限；沿用 v0.4.0 的 `CAMERA`（可选）与 TikTok `<queries>`；geodata 仍为 MetaCubeX `meta-rules-dat` 公开数据（GPL-3.0-only），未改。
- 真机（Xiaomi 13 Ultra，Android 16 / HyperOS 3.0）已验证：7890 启停 10/10、出口 IP 校验 US 一致、模拟 GPS 自动恢复、相册二维码合成订阅导入、TikTok For You 视频流加载。**仍待**：实体二维码相机解码、目标国家“附近”推荐、跨 OEM `cmd location` 兼容、正式配置 GitHub secrets 后运行 release workflow。
- 测试机外部自动化仍活跃（期间曾改目标国家为 US/TW、SIM 覆盖、系统语言/TikTok 包、启动/停止 VPN 与服务）；本版结论取自上列实测时刻。收尾状态见仓库 `docs/ACCEPTANCE.md` 第 14 节。

## 校验值

| 项目 | 值 |
| --- | --- |
| APK 文件 | `clash-vergepocket-for-android-0.4.1-release.apk` |
| 大小 | **76,685,265 字节**（约 73.1 MiB） |
| SHA-256 | `e85cdadb0c17e19f9098ff48770eff53237b35abe58842582e1fe36704f8284c` |
| 签名证书 SHA-256 | `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634` |
| versionCode / versionName | 6 / 0.4.1 |

同一 Release 附带 `SHA256SUMS`。详细验收见 `docs/ACCEPTANCE.md` 第 14 节，路线图更新见 `docs/ROADMAP.md`。
