# Clash Vergepocket for Android v0.7.0

P1 系统语言/地区自动化：解锁页目标国家卡片新增默认关闭的“同时切换系统语言/地区”开关；开启后，“应用目标国家”与重启后的自动恢复会把整机语言/地区一并切到目标值，并保存切换前的系统语言列表供一键恢复。中英日多语言 UI、远程 provider 健壮性、设备指纹实验与多 OEM 矩阵仍在路线图中。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增

### P1：系统语言/地区自动切换（默认关闭，整机生效）

- 解锁页目标国家卡片、**“应用目标国家”按钮下方**新增开关 **“同时切换系统语言/地区”**；说明明确标注实验属性、会改变整机与所有应用界面语言、默认关闭。开启/关闭立即持久化并即时刷新界面（修复 `MainViewModel` 只在启动时读一次设置导致开关与恢复按钮不刷新的问题；相关字段改由 `RegionViewModel` 持续收集）。
- 开启后点“应用目标国家”：
  - 经内嵌特权 shell（UID 2000）把整机系统语言/地区列表替换为 `TargetCountryProfile.locale`（如 US → `en-US`、JP → `ja-JP`、HK → `zh-HK`）；
  - 同步结果列出 **“系统语言/地区 → en-US（原值 zh-CN；可用‘恢复原系统语言’还原）”**；
  - 保存首次修改前的完整系统语言列表（`AppSettings.previousSystemLocales`，DataStore）；卡片显示 **“恢复原系统语言/地区（zh-CN）”** 按钮，一键恢复后清空保存值并给出报告；
  - 自检在开启时把“系统语言/地区”计入（共 8 项），关闭时保持 7 项；卡片新增“系统语言/地区”当前值→目标值行，未开启时显示“自动切换未开启/未启用自动切换”。
- 重启后自动恢复（v0.6.0 的完整同步）现在也包含系统语言/地区：检测到模拟 GPS 测试提供者丢失、特权服务可用并打开解锁页时，重设时区、系统语言（若开启）、TikTok 应用语言、权限、SIM 覆盖与 mock GPS；报告前缀仍为 **“已自动恢复目标国家系统同步”**，逐项含系统语言。用户先关闭开关则仅恢复其他信号，不改变整机语言。
- 恢复按钮只恢复系统语言，不动开关、时区、TikTok 应用语言、SIM 或 GPS；关闭开关也不会自动恢复语言，已保存的原语言可用按钮恢复。
- 实现：Android 16 的 `cmd locale` 只提供应用级子命令，没有 `set-system-locales`；仅写 `settings put system system_locales en-US` 不会即时改变运行时配置，重启后也会被 `persist.sys.locale` 覆盖。为此在 APK 内打包 2,704 字节 `assets/system-locale.dex`（源码 `tools/system-locale/VergePocketLocale.java`）：特权 shell 通过 `app_process`（`ANDROID_DATA=/data/local/tmp`、无需 root/重启）反射调用 `ActivityManager.getService()` → `getConfiguration()` → `Configuration.setLocales(LocaleList)` → `updatePersistentConfiguration(conf)`，并回读配置把 `before=` / `after=` 写入 `/data/local/tmp/vergepocket-locale.out`。`SystemLocaleSync` 校验结果；`SystemLocaleResult` 解析输出并支持错误/原因链。
- 边界：切换会以单一目标语言替换当前系统语言列表（原多语言列表完整保存用于恢复）；改变整机语言会影响所有应用；Linux/Android 版本与 OEM 差异未全量验证，Android 16 / HyperOS 3.0 已实测，其他版本失败时会给出原因并可在“设置 → 系统 → 语言和输入法”手动设置。系统语言属于整机设置，默认仍关闭以免静默影响用户。

## 修复

- 系统语言开关与“恢复原系统语言”按钮现在在 DataStore 变更后立即刷新（`RegionViewModel` 收集 `syncSystemLocale` / `previousSystemLocales`），不再需要重启应用。
- `syncSystemLocale()` 的失败信息进入同步结果，不会中断 SIM/时区/TikTok 语言/定位/GPS 后续步骤。

## 质量与验证

- 单测 **14 个套件 / 93 项，0 失败 / 0 错误 / 0 跳过**；新增 `SystemLocaleResultTest` 3 项（before/after 解析、错误与 cause 链、空/部分输出）。
- `:app:testDebugUnitTest :app:assembleRelease` 成功；versionCode **10** / versionName **0.7.0**；无新增权限/依赖；APK 内含 `assets/system-locale.dex`（SHA-256 `d99e1a70a5f0cfdbed7dad08b76060af06c3f4359f35595905750035e93dac48`）；内置 GeoIP/GeoSite 大小未变，仍为公开 MetaCubeX `meta-rules-dat` 数据。
- 真机（Xiaomi 13 Ultra / Android 16 / HyperOS 3.0）：
  - 打开“同时切换系统语言/地区”开关并点“应用目标国家”（目标 US）：系统实际配置从 `zh-rCN` 变为 `en-rUS`，`settings get system system_locales=en-US`；时区 `America/New_York`、自动时区 `0`、TikTok 应用语言 `[en-US]`；同步报告含“系统语言/地区 → en-US（原值 zh-CN…）”；自检 `6 / 8`；出现“恢复原系统语言/地区（zh-CN）”按钮。
  - 点恢复按钮：系统立即回到 `zh-CN`（配置 `zh-rCN`），TikTok 应用语言仍为 `[en-US]`，报告为“已恢复原系统语言/地区 → zh-CN（自动切换开关保持不变）”，恢复按钮消失。
  - 模拟重启（移除 `gps`/`network` 测试提供者、时区重置 `Asia/Shanghai`+自动时区开、清空 TikTok locale、重开应用并启动特权服务）：报告为“已自动恢复目标国家系统同步（目标 US · 美国）”，逐项含“系统语言/地区 → en-US（原值 zh-CN…）”；ADB 复核 `system_locales=en-US`、配置 `en-rUS`、时区 `America/New_York`、`auto_time_zone=0`、TikTok locale `[en-US]`、`dumpsys location` 有 `gps provider [mock]` 与 `network provider [mock]`；自检 `7 / 8`。
  - 真机验证期间曾重启设备并出现图案锁屏；用户解锁后，为完成自动化 UI 操作临时执行 `locksettings set-disabled true`，收尾已恢复 `false`（未清除图案/密码）。
- 未在该版本新增对 Android 13 以下系统语言自动切换的真机验证；未测试多语言系统列表（如同时启用中/英）恢复后的顺序细节，仅按 helper 返回的完整 `before` 列表回写。

## 校验值

| 项目 | 值 |
| --- | --- |
| APK 文件 | `clash-vergepocket-for-android-0.7.0-release.apk` |
| 大小 | **76,726,055 字节**（约 73.2 MiB） |
| SHA-256 | `bfdb997fb9d31500385b9b12df6c04d371accd7c53db4781a641b69a22fc1f40` |
| 签名证书 SHA-256 | `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634` |
| versionCode / versionName | 10 / 0.7.0 |

同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 18 节与 `docs/ROADMAP.md`。
