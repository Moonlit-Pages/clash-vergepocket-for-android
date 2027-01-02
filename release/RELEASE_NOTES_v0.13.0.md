# Clash Vergepocket for Android v0.13.0

P1 收尾：**中英日多语言界面**。设置页新增“界面语言”（跟随系统 / 简体中文 / English / 日本語），选择后即时生效并持久化；界面文字通过显示层词典翻译，不改配置、网络、订阅或 AI 请求内容。同时覆盖底部导航、Snackbar、Toast、无障碍描述、诊断信息复制与 VPN 前台通知。默认“跟随系统”，在不支持的系统语言下回退简体中文。

> 非官方项目，与 Clash Verge Rev、MetaCubeX、RikkaApps/Shizuku、lmh-codes/Nrfr 没有隶属、赞助或背书关系。本项目不提供任何节点、订阅、代理服务或 TikTok 内容。请仅用于合法合规用途，并遵守所在地区法律、网络服务商与平台条款。

## 本版新增

### P1：中英日多语言界面

- `data/SettingsStore.kt`：新增 `uiLanguage`（DataStore `ui_language`，默认 `system`）与 `setUiLanguage`。
- 设置页顶部新增 **“界面语言”** 下拉：跟随系统、简体中文、English、日本語；切换即时生效，只改变本应用界面文字，不改 Android 系统语言、TikTok 应用语言、时区或配置。
- `ui/LocalizedText.kt`：新增与 Material3 `Text` 兼容的本地化 `Text` 组合函数；所有界面 `Text` 改用它（`AnnotatedString` 重载保持原样）。
  - 用户内容（聊天消息/模型输出、配置名、代理与策略组名、规则文本、草稿摘要等）传 `localize=false`，保持原文。
  - `SectionLabel` 先翻译、后应用原有大写样式，避免含拉丁字母的标题（如 `OpenAI 兼容对话接口`）失配。
- `ui/i18n/UiTranslator.kt`：显示层翻译器：
  - `system` 按系统语言映射到 `zh/en/ja`；`en*`→English、`ja*`→日本語，其余回退中文。
  - 静态整句 O(1) 词典查找；含 `<0>`/`<1>` 插值的模板以整串正则匹配并保留参数；嵌套捕获值递归翻译。
  - 拼接在运行值前的冒号结尾标签可单独翻译（如 `当前节点延迟：` + 值）。
  - 多行诊断按整段或逐行匹配；未知字符串原样返回。
- `ui/i18n/UiTranslations.kt`：**1112 条**中译英/日词条（每语言各 1112 条；约 305 KB 源码）。覆盖主源码（界面、校验错误、区域同步报告、通知文本等）所有含中文的完整字符串模板。机器翻译初稿由构建期翻译端点生成（只发送界面字符串，不含个人订阅/密钥/用户数据），高频术语与导航人工校正（Home、Profiles、Settings、Proxy、Rules、Global、Direct、DeepSeek 等）。
- `MainActivity.kt`：通过 `CompositionLocalProvider` 提供当前语言；本地化 Snackbar 消息、Toast 与底部导航的无障碍描述。
- `SettingsScreen.kt`：语言下拉；复制诊断信息时按当前语言输出（显示与剪贴板一致）；其余界面 `contentDescription` 已接入翻译。
- `VergeVpnService.kt`：VPN 前台通知的渠道名、说明、连接文本与“停止”动作按已保存的应用语言显示（每次构建通知时读取；切换语言后若通知已存在，需等通知重建，例如重连/重载）。
- `UiTranslatorTest`（5 项）：系统/显式语言解析、静态术语、动态模板与嵌套标签、多行与原文保留、词典键集合与占位符一致性。

### 发布范围说明

- 语言设置在本应用内渲染，不改 Android `system_locales`，也不设置本应用的 Android 应用级语言；系统 VPN 授权弹窗、系统通知栏界面及系统自己生成的文字仍跟随系统语言。
- 机器翻译是初稿，长句和日文措辞可能不够自然；未做完整人工/母语审校。关键导航、主题术语、部分错误/说明已校正。
- 不改变已有功能：设备指纹、区域解锁、代理、VPN、诊断、订阅、对话增强等逻辑均保持原行为；GeoIP/GeoSite 仍为公开 MetaCubeX 数据且大小不变；无新增权限/依赖。

## 真机验证（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 覆盖安装 versionCode 16 成功；升级前保存的日本語在升级后仍生效（设置页显示日文）。设置页标题与分区标题、首页、底部导航均显示日文；`SectionLabel` 修复后 `OPENAI 互換の会話インターフェース` 等人文标题不再残留中文。
- 切换 English 后：设置页 `Interface language / English`、`OPENAI COMPATIBLE CONVERSATIONAL INTERFACE`，底部导航 `Home / Profiles / Strategy / Unlock / Settings`，首页 `Proxy connected / Stop proxy` 等显示英文；强停并重启应用后 English 仍保持。
- 切回 `Follow system`（系统 zh-CN）后界面恢复中文（设置、首页、导航）；未修改 Android 系统语言。
- 英文界面下以 VPN 重新启动代理，`dumpsys notification --noredact` 证实前台通知：
  - `android.text = Connected · Imported configuration`
  - 渠道名称 `VPN status`
  - 动作 `Stop`
- 测试后已停止代理并强停应用：`tun0`/7890/app pid 清零；恢复 `locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai、自动时区开、TikTok 应用语言清空、mock GPS 提供者 0；应用界面语言恢复为“跟随系统”。仓库 clean。

## 尚未真机覆盖 / 已知边界

- “跟随系统”在系统为 English/日本語时的切换只由 `UiTranslatorTest` 的解析断言覆盖；本轮真机只在 zh-CN 系统下验证了“跟随系统=中文”，以及显式 English/日本語。未重新执行整机语言实验。
- 英文/日文界面已真机查看设置页、首页、底部导航与通知；解锁页、策略页、配置详情/编辑器、对话等页面主要通过统一 `Text` 包装层与词典/单测覆盖，未逐页逐句人工复核。
- 语言切换后，已运行的 VPN 前台通知不会立即重绘，要等到下一次通知构建（重连/重载等）；本轮通过停止再启动 VPN 验证英文通知。
- 复制诊断信息、无障碍 `contentDescription` 已接入翻译，未在真机上逐一验证；未用 TalkBack 测试。
- Android 系统授权弹窗、系统通知栏、系统设置等由 Android 控制，不随本应用界面语言切换；应用未设置 Android 应用级 locale，日期/数字格式仍按系统。
- 机器翻译初稿可能有生硬或用词不一致；关键按钮/导航已抽样检查，未做专业本地化审校。
- 既有未验证项不变：v0.9.1 DNS 抓包/纯 IPv6/其他 OEM、TikTok “附近”、实体相机二维码、Android 13 以下系统语言、多 OEM 兼容矩阵、架构拆分、可选定时刷新/到期提醒。日本线路出口健康守护仍未实现。

## 发布校验

- APK：`clash-vergepocket-for-android-0.13.0-release.apk`
- 大小：**76,864,715 字节**（约 73.3 MiB；比 v0.12.0 增加约 105 KB，主要来自 1112×2 词典）
- SHA-256：`22f7e11bb9ba99da993adc8bc4497abe9ac193848d5a20786895cff7e7cd3f06`
- 签名证书 SHA-256：`1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`
- versionCode / versionName：**16 / 0.13.0**
- 单测：**18 套件 / 109 项全部通过**（0 失败/错误/跳过）
- minSdk 26 / compileSdk 36 / targetSdk 35；未新增运行时权限；GeoIP/GeoSite 数据大小不变。
- 同一 Release 附带 `SHA256SUMS`。详见 `docs/ACCEPTANCE.md` 第 24 节与 `docs/ROADMAP.md`。
