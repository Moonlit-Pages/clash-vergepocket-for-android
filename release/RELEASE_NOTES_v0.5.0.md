# Clash Vergepocket for Android v0.5.0

P1 首批：一致性自检汇总与重新检查、首次设置引导卡、系统语言/TikTok 应用信息手动入口。**P1 其余项（自定义目标档案/城市时区、系统语言自动化、订阅/provider 健壮性、中英日多语言）与 P2 仍在路线图中。**

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr、JourneyApps 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增（P1 第一批）

### 1. 定位一致性自检汇总与重新检查
- 解锁页“目标国家”卡片在逐项当前值/目标值之下新增 **“自检：X / 7 项已对齐”**，统计：时区、TikTok 应用语言、定位权限、GPS 模拟、SIM 覆盖、VPN 出口节点名匹配、真实出口 IP 国家共 7 项；按已对齐/待处理显示不同颜色。
- 新增 **“重新检查”** 按钮：重新读取设备侧一致性快照（时区、locale、TikTok 权限、定位开关、mock GPS 状态）并刷新内核策略组/出口状态；不修改任何设置。
- 真机：卡片显示 `自检：2 / 7 项已对齐` 与“重新检查”按钮（因外部自动化暂未授予 TikTok trill 位置权限、服务未启动等，计数与逐项状态一致）。

### 2. 首次设置引导卡
- 首页在用户未关闭时显示 **“首次设置向导”** 卡片：4 步最小流程——① 导入订阅（扫码/相册/URL）② 首页启动代理并允许 VPN ③ 解锁页启动特权服务 → 选择目标国家 → 应用目标国家 ④ 安装并登录正版 TikTok（系统语言手动、不伪造 Build 指纹）。
- 卡片内“导入订阅”和“打开解锁”按钮直接跳到对应页；**“不再显示”** 将 `onboarding_done` 存入 DataStore，重启后仍隐藏。
- 真机验证：点击“导入订阅”进入配置页；“不再显示”后卡片消失；`am force-stop` 重启应用后仍不显示（持久化生效）。

### 3. 手动项快捷入口
- 解锁页目标国家卡片底部新增 **“系统语言设置”**（`Settings.ACTION_LOCALE_SETTINGS`，失败回退系统设置）与 **“TikTok 应用信息”**（`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`，取已安装的受支持 TikTok 包）按钮，并提示可在应用信息页强停/授予定位/清除缓存（清数据丢本地草稿/登录态需谨慎）。
- 真机验证：点击“系统语言设置”前台为 `com.android.settings/.Settings$LocalePickerActivity`；返回后点击“TikTok 应用信息”前台为 `com.android.settings/.SubSettings`（应用详情）。

### 4. 版本与说明
- versionCode 6→7，versionName 0.4.1→0.5.0；无新增权限、无新增依赖。
- 单测：**12 套件 83 项，0 失败**（沿用 v0.4.1 的 83 项，无变更）；构建：`:app:testDebugUnitTest :app:assembleRelease` 成功（2 分 1 秒）；APK **76,691,753 字节**，SHA-256 `f1d09bc490b5967e5b1c92f1bd400dd6c9a49771f2f8272aaa52226421550376`；签名证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`。

## 验证摘要与边界

- 真机（Xiaomi 13 Ultra，Android 16 / HyperOS 3.0；外部自动化仍活跃）已验证：首次引导显示/跳转/不再显示持久化；自检汇总与按钮存在；系统语言设置与 TikTok 应用信息入口可打开系统页面。
- **仍待**（P1 其余项与 P2）：自定义目标国家档案（多时区/城市/运营商）、系统语言自动设置与重启后系统覆盖恢复、TikTok 缓存清理引导（当前仅打开应用信息页手动操作）、订阅/远程 provider 健壮性增强、中英日多语言；一致性自检的“全部 7 项通过”真机场景未出现（受外部自动化/服务未启动影响，仅验证计数与逐项数据显示）；TikTok “附近”推荐、实体二维码相机解码仍待验证。
- 测试机外部自动化环境影响仍在：SIM 覆盖、目标国家、系统时区/语言、TikTok 包/权限与服务状态会被外部改写；本版结论取自上列实测时刻。详细记录见 `docs/ACCEPTANCE.md` 第 15 节。

## 校验值

| 项目 | 值 |
| --- | --- |
| APK 文件 | `clash-vergepocket-for-android-0.5.0-release.apk` |
| 大小 | **76,691,753 字节**（约 73.1 MiB） |
| SHA-256 | `f1d09bc490b5967e5b1c92f1bd400dd6c9a49771f2f8272aaa52226421550376` |
| 签名证书 SHA-256 | `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634` |
| versionCode / versionName | 7 / 0.5.0 |

同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 15 节、`docs/ROADMAP.md` 执行状态。
