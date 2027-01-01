# Clash Vergepocket for Android v0.5.1

P1 自定义目标国家档案：可在应用内保存并切换自己的目标国家参数（国家码、显示名、IANA 时区、TikTok 应用语言、参考城市、经纬度、运营商、节点别名）。其余 P1 项（系统语言自动化、订阅/provider 健壮性、中英日多语言）与 P2 仍在路线图中。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr、JourneyApps 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增

### 自定义目标国家档案
- 解锁页“目标国家”下拉末尾新增 **“CUSTOM · 自定义目标国家”**；选择后打开可滚动的“自定义目标国家档案”对话框，可填写：
  - 国家码（ISO 3166-1 alpha-2，两位字母，用于 SIM CarrierConfig 覆盖与节点名匹配）；
  - 显示名；
  - 时区（IANA，如 `Asia/Tokyo`，校验 `ZoneId` 合法）；
  - 参考城市；
  - TikTok 应用语言/地区（如 `ja-JP`，BCP-47 风格校验）；
  - 纬度（-90..90）、经度（-180..180）；
  - 默认运营商名（可空；为空时仅覆盖国家码）；
  - 节点名别名（逗号分隔；保存时把显示名与国家码自动加入别名）。
- 校验失败在对话框内提示（国家码格式、时区、语言标签、坐标范围/数字）；校验通过后保存为 JSON（`TargetCountryProfile`）到本机 DataStore key `custom_target_profile`，并把目标切换为 `CUSTOM`。**保存不会修改系统设置**；仍需点“应用目标国家（同步设备与 VPN 出口）”。
- 自定义档案参与全链路：SIM 国家码/运营商、系统时区、TikTok 应用语言、定位权限、`gps`+`network` 模拟 GPS 坐标、节点名/国旗匹配（`CountryExitPlanner` 使用自定义档案的别名与国旗，而非仅内置国别）；模拟 GPS 自动恢复（`mockGpsCountry=CUSTOM`）会读取当前自定义档案。
- 实现：`TargetCountryProfile` 加 `@Serializable`；`TargetCountryProfiles.validateCustom/encode/decodeCustom`、`CountryNodeMatcher.matches(node, profile)`、`CountryExitPlanner.plan(..., profile)`；`SettingsStore.customTargetProfile`；`RegionViewModel.selectTargetCountry("CUSTOM")/saveCustomProfile`；`MainViewModel.applyTargetCountryExit(profile)`；`RegionScreen.CustomTargetDialog`。
- 对话框打开后自动聚焦曾导致 IME 遮挡确认/取消按钮；将滚动内容最大高度缩至 230dp，使按钮在键盘弹出时仍在键盘上方可点击（字段可滚动）。

### 测试与验证
- 单测：**12 套件 86 项，0 失败/错误/跳过**（新增 3 项 `TargetCountryProfilesTest`：自定义档案规范化/别名、非法值拒绝、JSON 往返+节点/出口规划）。
- 构建：`:app:testDebugUnitTest :app:assembleRelease` 成功（多次增量构建 1 分 15–23 秒；首次 2 分 26 秒）；APK **76,708,277 字节**，SHA-256 `347158bae95f93beed9e3aa50f82dd5d6023c092eef49918aacc92ab4d317b6c`；versionCode **8** / versionName **0.5.1**；签名证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`。
- 真机（Xiaomi 13 Ultra / Android 16）：在解锁页下拉通过键盘导航选择自定义项 → 打开对话框（预填当前 US 档案）→ 点击“保存并设为目标” → 目标显示 `自定义 · 美国（US）`；`am force-stop` 重启应用后仍显示 `自定义 · 美国（US）`（DataStore JSON 持久化）。校验/匹配/规划由 3 项单测覆盖；应用自定义值修改系统（SIM/时区等）需下一步点“应用目标国家”，本轮未对自定义值修改后的系统同步逐项实测。
- 边界：自定义国家码仅校验两位字母，不验证是否真实 ISO 国家；SIM/运营商效果取决于设备/ROM；节点匹配仍基于名称/别名（不保证真实出口）；系统语言仍手动。TikTok “附近”推荐、实体相机扫码等 P0 遗留验证边界不变。

## 校验值

| 项目 | 值 |
| --- | --- |
| APK 文件 | `clash-vergepocket-for-android-0.5.1-release.apk` |
| 大小 | **76,708,277 字节**（约 73.2 MiB） |
| SHA-256 | `347158bae95f93beed9e3aa50f82dd5d6023c092eef49918aacc92ab4d317b6c` |
| 签名证书 SHA-256 | `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634` |
| versionCode / versionName | 8 / 0.5.1 |

同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 16 节与 `docs/ROADMAP.md`。
