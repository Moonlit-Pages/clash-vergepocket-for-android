# 验收与验证记录

本文件区分三类结论（0.2.x 的 Shizuku/Nrfr 集成增量验证见第 8 节）：

1. **已在本环境验证**：通过命令/测试实际执行并有结果。
2. **已实现但仅通过编译**：代码完整、能打进 APK，但缺少运行时证据。
3. **未实现/不在范围**：见 README 的已知限制。

## 1. 验证环境

- 0.1.0 基线验证：Windows 11（x64）、Eclipse Temurin JDK 17.0.21.1、Android SDK Platform 35、Build-Tools 35.0.0、Gradle 8.14.3、AGP 8.12.2、Kotlin 2.2.10。
- 0.2.0 增量验证：JDK 21.0.13.1、Android SDK Platform 36、Build-Tools 36.0.0、NDK 29.0.13113456、CMake 3.31.6、Gradle 8.14.3、AGP 8.11.1、Kotlin 2.2.10、ANDROID_HOME 环境变量。
- 无连接的真机。曾尝试用 Android Emulator 37.4.5 + API 35 `default;x86_64` 系统镜像做运行时验证：
  - 主机报告 WHPX 可用，模拟器日志也显示 `Windows Hypervisor Platform accelerator is operational`。
  - 但 QEMU 进程启动后 CPU 时间不再增长，`adb devices` 持续显示 `emulator-5554 offline`；调整路径/渲染参数重启后进程直接退出。
  - **因此本环境没有完成设备或模拟器上的运行时验证**；不能把“编译通过”当成“真机可用”。

## 2. 自动化测试（已实际执行）

```bash
# 在 ASCII 路径且 Gradle 用户目录可写时
./gradlew :app:testDebugUnitTest --console=plain

# 本机因工作区路径含中文，使用临时盘符 V: 映射与 V:\.gradle-home：
V:\vergepocket\gradlew.bat -p V:\vergepocket :app:testDebugUnitTest --console=plain
```

结果：0.1.0 基线为 **42 项测试，0 失败**；0.2.0 增加 `TikTokRulesTest` 6 项后共 **48 项测试，0 失败，BUILD SUCCESSFUL**；v0.3.0 当前为 **60 项测试，0 失败、0 错误、0 跳过，BUILD SUCCESSFUL**（各套件数量见第 12 节）。

| 测试类 | 数量 | 主要断言 |
| --- | --- | --- |
| `ConfigValidatorTest` | 12 | 合法示例零错误；未闭合引号/重复键/顶层列表报语法错误；端口与模式/布尔/日志类型错误；代理缺少 server/password；重名节点；未知成员；策略组循环；规则格式与目标；缺失 section 只警告；缺少 MATCH 警告 |
| `ConfigEditingTest` | 5 | 节点增/改/重命名/删；删除被引用节点导致校验失败；策略组与规则增删改/移动后引用校验；未知顶层字段往返保留；运行时副本移除 `tun`/控制端口/secret 并补 DNS、强制 IPv6=false，原配置不被改写 |
| `ConfigMergerTest` | 6 | 按名称合并与保留手动项；不重复追加规则；替换删除缺失项；摘要计数；相同配置摘要为空；手动改动与 AI 草稿合并及顶层覆盖语义 |
| `AiProtocolTest` | 6 | JSON 与代码围栏解析；YAML 为 null；拒绝非 JSON/非字符串 YAML/空答案；系统提示包含 JSON 协议与当前配置；历史压缩并把提案编码给模型、过滤错误消息 |
| `OpenAiClientTest` | 7 | 对本地假 HTTP 服务验证 `/v1/chat/completions` 请求路径、Bearer 头、模型/流式/消息体；完整 `/chat/completions` 不重复追加；HTTP 401 错误脱敏与长度限制；`/models` 解析排序；HTTPS/本机 HTTP 策略；拒绝公网明文/带凭据/带查询的 URL；空 key/model/messages 在联网前失败 |
| `ConfigRepositoryTest` | 6 | 首次生成有效默认配置且幂等；创建/读取/写入/重命名/删除；历史备份裁剪为最近 10 份；对话记录裁剪为最近 60 条；`sourceUrl` 仅本地元数据且写入时保留；非法名称/超大 YAML 被拒绝 |
| `TikTokRulesTest`（0.2 新增） | 6 | 优先 PROXY 组/否则 select 组；在首个 MATCH 前插入全部 TikTok 规则并保留已有规则；重复调用幂等；无 MATCH 时追加；识别已有第三方规则；状态/错误标签映射 |

注：上表为 0.2.0 基线统计。v0.3.0 在 `AiProtocolTest`、`ConfigMergerTest`、`OpenAiClientTest` 增补断言并新增 `ConfigPatchTest`、`TikTokRulesTest` 自动补齐用例，当前 8 个套件共 60 项，逐项见第 12 节。

**没有自动覆盖的部分**：Android Keystore 真机加解密往返、DataStore 实际读写、Compose 组合与交互、SAF 文件选择、OkHttp 对真实服务商的 TLS/响应、Mihomo AAR 的 JNI 加载、VpnService/TUN、通知、开机广播。它们在单元测试中要么被桩替代，要么属于平台层。

## 3. APK 构建与静态检查（已实际执行）

```bash
./gradlew :app:assembleDebug :app:assembleRelease --console=plain
$ANDROID_SDK/build-tools/36.0.0/aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk
$ANDROID_SDK/build-tools/36.0.0/apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
```

已确认：

- 0.1.0：`compileSdk=35`、`targetSdk=35`、`minSdk=26`；0.2.0 及以后：`compileSdk=36`、`targetSdk=35`、`minSdk=26`。0.1.0/0.2.0 的 application label 为 `VergePocket`；0.2.1 起为 `Clash Vergepocket for Android`。
- 0.1.0 权限：`INTERNET`、`ACCESS_NETWORK_STATE`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`POST_NOTIFICATIONS`、`RECEIVE_BOOT_COMPLETED`。
- 0.2.0 合并内嵌库后新增：`CHANGE_WIFI_STATE`、`NEARBY_WIFI_DEVICES`（neverForLocation）、`ACCESS_FINE_LOCATION`（仅 maxSdkVersion=32）、`WRITE_SECURE_SETTINGS`，以及自有的 `<applicationId>.shizuku.permission.MANAGER`（signature）。**不是“无额外权限”**；详见第 8 节与 SECURITY.md。仍没有外部存储、联系人、读取全部包等权限。
- `VpnService` 声明 `BIND_VPN_SERVICE`、`exported=false`、`foregroundServiceType=specialUse`，带 `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` 说明；`BootReceiver` 只监听 `BOOT_COMPLETED` 与 `MY_PACKAGE_REPLACED`。
- APK 原生库：`arm64-v8a` / `armeabi-v7a` / `x86_64` 的 `libclash.so`、`libmihomo-jni.so`；没有 32 位 x86 的 `libclash.so`。0.2 起另有 `libshizuku.so`、`libadb.so`、`librish.so`，在 `arm64-v8a`、`armeabi-v7a`、`x86_64` **以及 `x86`** 上打包（宿主没有 `x86` 的 Mihomo 内核，因此 `x86` 设备仍不能运行代理内核）。
- AAR SHA-256 与上游 release 公布的校验值一致。
- Debug APK 使用 Android Debug 证书；Release APK 使用本地生成的 RSA-4096 自签名证书（未入库）。签名校验结果与校验值见第 7 节。

## 4. 三项配置能力的验收标准与证据

### A. 手动配置 Clash

**可验证的验收标准**

- **AC-M1 新增**：在配置详情添加节点（名称/类型/服务器/端口/附加字段）、添加策略组（含该节点）、添加引用该策略组的规则，保存后校验通过；YAML 中可见相应 `proxies`、`proxy-groups`、`rules`。
- **AC-M2 修改**：编辑已有节点/策略组/规则后，目标条目被替换且 ID 稳定；节点的未知附加字段保留；规则可用上移/下移调整顺序。
- **AC-M3 删除**：未被引用的节点可删除；仍被策略组/规则引用的节点或策略组删除时校验失败并提示，文件不被破坏。
- **AC-M4 持久化**：关闭并重新打开应用后，配置内容与历史备份仍在本地；当前配置切换、重命名、删除行为正确。
- **AC-M5 运行时**：将配置设为当前并启动 VPN 后，代理节点/策略组/规则由内核实际使用；`rule`/`global`/`direct` 可切换；`select` 组可切换成员。

**证据**

- 已由 `ConfigEditingTest`、`ConfigValidatorTest`、`ConfigRepositoryTest` 覆盖 AC-M1 至 AC-M4 的领域逻辑及文件层。
- AC-M5 的代码路径存在于 `MihomoEngine`/`VergeVpnService` 且通过编译，**未在本环境设备上验证**。

**手动验收步骤（待设备执行）**

1. 新建空白配置；添加节点（例如 `ss`、`aes-256-gcm`、非空密码）；添加 `select` 组并勾选该节点与 `DIRECT`；添加 `DOMAIN-SUFFIX,example.com,PROXY` 与 `MATCH,PROXY`；确认页面无错误且提示“校验通过”。
2. 重新进入编辑，修改节点服务器为另一个值；再次打开确认已保存；用 YAML 源码确认附加字段未丢。
3. 删除该节点（仍被策略组引用）应被拒绝；删除规则后再删除节点应成功。
4. 切到当前配置，启动 VPN 并授权，确认通知和首页状态；在策略页切换 `PROXY` 成员；验证模式切换提示。

### B. 对话式配置

**可验证的验收标准**

- **AC-C1 配置与密钥**：设置中可填 Base URL/模型/API key；保存后 key 不再回显；重启应用后仍显示“已保存”；清除后状态消失；Keystore 不可用时保存失败并报错（无明文回退）。
- **AC-C2 请求格式**：对 `{Base URL}/chat/completions` 发起 POST，带 Bearer key、`model`、`messages`、`stream:false`；`/models` 测试不发送对话内容。
- **AC-C3 生成/修改与校验**：模型返回的 JSON 能解析为 `reply`+`yaml`；YAML 通过安全解析与应用层字段校验；无效草稿显示错误且不能应用；有效草稿显示差异摘要；合并/替换两种模式语义符合第 3.5 节。
- **AC-C4 手动/对话合并**：在未被并发修改且选择合并时，草稿未提及的手动节点/策略组/规则保留；新规则被追加且不重复；顶层字段按草稿覆盖；替换模式删除草稿中没有的项。
- **AC-C5 安全应用**：生成后配置被手动修改（hash 不一致）时应用被阻止；应用/替换前均再次校验；只有用户点击应用才写入；写入后当前配置历史备份生成；VPN 正在运行时触发热重载。
- **AC-C6 隐私**：请求失败提示不含 API key；代码不记录请求头/请求体；应用日志/源码/测试中没有真实 key；API key 不在 YAML、对话 JSON 或备份中。

**证据**

- 已由 `OpenAiClientTest`、`AiProtocolTest`、`ConfigMergerTest` 覆盖 AC-C2、AC-C3 的协议/合并逻辑以及 AC-C6 的错误脱敏与 URL 策略；`SecretStore` 代码审查确认无明文回退。
- **未验证**：真实 OpenAI 兼容服务商的响应（本环境未提供 key，未产生付费调用）；设备上的 Android Keystore 加解密；实际 UI 中应用草稿后的热重载。

**手动验收步骤（待设备执行）**

1. 在“设置”填 Base URL `https://api.openai.com/v1`（或本地兼容服务）与模型；保存一个测试 key；杀掉应用重开，确认状态为“已加密保存”且输入框为空。
2. 在对话页发送“添加名为 Tokyo、成员为 DIRECT 和 REJECT 的 select 组”；确认返回草稿且“校验通过”；点击合并并应用；在配置详情中确认组存在，原节点/规则仍在。
3. 发送一个会导致 YAML 无效的请求（或临时用模拟服务返回坏 YAML）；确认错误信息可见且不能应用；点击“让模型修复”验证会再次请求。
4. 生成草稿后先在编辑器手动改配置，再回到对话点应用；确认提示“配置已变化/已过期”而非覆盖。
5. 用替换模式删除一个节点，确认需要二次确认并实际删除；检查历史备份与 VPN 热重载。

### C. 导入 YAML 与订阅

**可验证的验收标准**

- **AC-I1 合法文件**：通过系统文件选择器选择合法 YAML 后出现新配置；应用 ID 正确；不覆盖当前配置；内容可编辑。
- **AC-I2 语法错误**：未闭合引号等语法错误显示带行/列的提示；不创建新配置。
- **AC-I3 字段缺失/错误**：缺少节点 server/password、未知策略组成员、规则目标不存在等错误被列出并阻止导入；仅有警告（如缺少某 section、缺少 MATCH）时允许导入并提示警告数。
- **AC-I4 订阅**：公网 HTTP 被拒绝（必须 HTTPS），本机/私网 HTTP 允许；下载失败/校验失败不覆盖现有配置；更新成功后刷新元数据与界面；错误提示不回显 URL/令牌。
- **AC-I5 持久化**：导入/订阅配置在重启后仍存在，source/sourceUrl 本地保存。

**证据**

- 已由 `ConfigValidatorTest` 覆盖 AC-I2、AC-I3 的分类；`ConfigRepositoryTest` 覆盖持久化/URL 元数据；URL 策略在 `MainViewModel` 与测试中体现。
- **未验证**：SAF 文件选择（`OpenDocument`）在设备上的实际行为；真实订阅服务器；设备上从 URL 导入后的配置切换与刷新。

**手动验收步骤（待设备执行）**

1. 准备一个合法 YAML 文件；在“配置 → 导入 YAML 文件”选择它；确认新配置出现且可打开。
2. 准备一个语法错误 YAML（如 `mixed-port: '7890`）；导入后确认“导入未完成”对话框包含行/列信息，配置列表未增加。
3. 准备一个代理缺少 `password` 的 YAML；确认错误指出 `proxies[0].password`，未保存。
4. 用仅含 `mixed-port: 7890` 的 YAML；确认可以导入并提示 3 条警告。
5. 用 `http://example.com/sub`（公网）测试订阅应被拒绝；用本机 HTTP 服务测试可导入；停止服务后测试更新失败不影响旧配置。

## 5. 密钥与隐私检查

**已执行**

- 仓库中不含真实 API key、私钥或订阅令牌；测试中的 key 为 `unit-test-key-*`，节点服务器/订阅域名均为 `example.com` 或本地回环。
- `keystore.properties`、`release.jks`、`local.properties` 在 `.gitignore` 中；发布前 `git status --ignored` 与 `git ls-files` 复核未纳入。
- 代码审查路径：`OpenAiClient` 无日志拦截器；错误信息调用 `redact`；`SecretStore` 仅保存 IV+密文；`AndroidManifest` 禁止备份并启用 `FLAG_SECURE`。
- `BuildConfig`/APK 不包含签名密码或 API key。

**未验证**

- 在真实 Android 版本/厂商 ROM 上 Keystore 的异常表现（例如用户删除锁屏凭据后的密钥失效）；当前处理是解密返回 null，要求重新输入，并在 UI 提示。
- 动态内存转储/root 设备上 key 仍处于进程内存的风险。

## 6. 已知未验证清单与最小下一步

- 在真机（建议 Android 8+ arm64）或可用的 x86_64 模拟器安装 Release APK：`adb install -r app-release.apk`，观察 `adb logcat` 是否崩溃；完成首页截图与上述手动清单。
- 验证 Mihomo AAR 加载：启动 VPN，查看通知/状态；`MihomoEngine` 已在启动时检查 bridge ABI。
- 用本地测试节点或真实订阅验证实际流量（如访问 `https://ifconfig.me` 对比出口 IP）；无真实节点时只验证空配置直连启动与停止。
- 用 Ollama/LM Studio 等本地服务做真实的 `/chat/completions` 兼容性测试，避免付费；再覆盖一个公网服务商。
- 在设备上验证 Keystore 保存→重启→读取往返；验证修改配置时热重载、模式切换与策略组切换。
- 验证 Android 13+ 通知权限、Android 14/15 的 `specialUse` 前台服务、开机广播是否被 OEM 限制。

## 7. Release 交付物校验值

### 7.1 v0.1.0（版本历史；仍可在旧 Release 下载）

- Release APK：`vergepocket-0.1.0-release.apk`；大小 155,926,871 字节。
- Release SHA-256：`35ad743494d9bfcbd544dbd68aae39b16345ad4faedf991428f9605d6693ca4e`。
- Release 签名校验：`apksigner verify --verbose --print-certs` 返回 `Verifies`；v2 scheme = true（v1/v3 未使用），单签名者。
- 签名证书 DN：`CN=VergePocket, OU=Android, O=Moonlit-Pages, L=Shanghai, C=CN`；证书 SHA-256：`1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`（证书 DN 沿用旧名，未重新签发）。
- Debug APK（非发布附件）：160,611,053 字节；SHA-256 `f60587e1b3fd64f0444caae83ed23b3b245018f3fe9b360a74a3b69ef8e487e1`。
- Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.1.0>。

### 7.2 v0.2.0（版本历史）

- Release APK：`vergepocket-0.2.0-release.apk`；大小 67,443,619 字节；versionCode 2、versionName `0.2.0`、applicationId `io.github.moonlitpages.vergepocket`。
- Release SHA-256：`6be2cbffe1ce21b822b6245f1f168d18a343669cd10d788b1d5ed0b87d32da8e`。
- `apksigner verify --verbose --print-certs`：`Verifies`；v2 scheme = true，v1/v3/v3.1/v4 = false，单签名者；证书 DN 与 0.1.0 相同，证书 SHA-256 仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`（RSA 4096 自签名）。
- `aapt2 dump badging`：`compileSdk=36`、`targetSdk=35`、`minSdk=26`；权限见第 3 节；原生库见第 3 节。
- Release 清单（`aapt2 dump xmltree`）：含 `VergeVpnService`、`BootReceiver`、自指向 `PrivilegedCarrierConfigInstrumentation`、`moe.shizuku.manager.MainActivity`、`ShizukuManagerProvider`、`ShizukuInitProvider`；**不含** debug 才有的 `androidx.compose.ui.tooling.PreviewActivity`。
- Debug APK（非发布附件）：81,325,067 字节；SHA-256 `81e48f5f2a4bbef507ad34aa8803a525ceb92fd026883039154a0e3b2c6e3838`。
- 校验文件：[release/SHA256SUMS](../release/SHA256SUMS)。Release APK 作为 GitHub Release 附件上传，不提交到 Git（避免仓库体积过大）。
- Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.2.0>。

### 7.3 v0.2.1（版本历史；更名版本）

- Release APK：`clash-vergepocket-for-android-0.2.1-release.apk`；大小 67,444,147 字节；versionCode 3、versionName `0.2.1`、applicationId `io.github.moonlitpages.vergepocket`；application label `Clash Vergepocket for Android`。
- Release SHA-256：`096b9a2e2514cafc50022d1b0b38b6edc8b0600a61312ceac86fad2c5a4f29d3`。
- `apksigner verify --verbose --print-certs`：`Verifies`；v2 scheme = true，v1/v3/v3.1/v4 = false，单签名者；证书 DN 仍为 `CN=VergePocket, OU=Android, O=Moonlit-Pages, L=Shanghai, C=CN`，证书 SHA-256 仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`（未重新签发，以保留升级路径）。
- `aapt2 dump badging`：`compileSdk=36`、`targetSdk=35`、`minSdk=26`、versionCode 3、versionName `0.2.1`、application label `Clash Vergepocket for Android`；权限与原生库同 7.2。
- Release 清单（`aapt2 dump xmltree`）：含 `VergeVpnService`、`BootReceiver`、自指向 `PrivilegedCarrierConfigInstrumentation`、`moe.shizuku.manager.MainActivity`、`ShizukuManagerProvider`、`ShizukuInitProvider`；**不含** debug 的 `androidx.compose.ui.tooling.PreviewActivity`。
- Debug APK（非发布附件）：81,325,199 字节；SHA-256 `03805a40c34600eaabc57fa82637c611db8687f780a47b2d63be18d071cad644`。
- 构建一致性：Release 与 Debug APK 的 `assets/rish_shizuku.dex` 均为 59,720 字节的 release dex；同一 Gradle 调用同时构建两个变体时已固定先 Debug 后 Release（修复了共享资源被后运行变体覆盖的问题）。测试 48 项通过。
- 校验文件：[release/SHA256SUMS](../release/SHA256SUMS)。更名说明：应用显示名、关于页、VPN 通知/会话名、区域解锁提示与 AI 系统提示更新为新名称；`applicationId`、Kotlin 包名、内部类名、TUN 设备名与签名证书 DN 保持不变。本版本无功能性变更。
- Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.2.1>；仓库：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android>。

### 7.4 v0.3.0（版本历史；开箱即用升级）

- Release APK：`clash-vergepocket-for-android-0.3.0-release.apk`；大小 76,380,377 字节（约 72.8 MiB）；versionCode 4、versionName `0.3.0`、applicationId `io.github.moonlitpages.vergepocket`；application label `Clash Vergepocket for Android`。
- Release SHA-256：`68743b919d9753487c8cb4255ee049a4898cadaa00b3d9603bf1e187a9f75d42`（与 `release/SHA256SUMS` 一致）。
- `apksigner verify --print-certs`：`Verifies`；证书 DN 仍为 `CN=VergePocket, OU=Android, O=Moonlit-Pages, L=Shanghai, C=CN`，证书 SHA-256 仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`（与 0.2.1 相同的本地 RSA-4096 密钥，可直接覆盖升级）。
- `aapt2 dump badging`：`compileSdk=36`、`targetSdk=35`、`minSdk=26`、versionCode 4、versionName `0.3.0`、application label `Clash Vergepocket for Android`。
- APK 内置 geodata 校验（Python `zipfile` 读取实际 APK，2027-01-01）：`assets/geodata/country.mmdb` 7,671,268 字节，`assets/geodata/geoip.dat` 16,876,236 字节，`assets/geodata/geosite.dat` 4,410,457 字节；三者 SHA-256 与 MetaCubeX `meta-rules-dat`（`latest`，published 2027-01-01T03:01:44Z）一致；`assets/geodata/LICENSE.txt`（35,823 字节）与 `NOTICE.txt`（1,247 字节）同在包内。geodata 目录共 5 个文件。
- 与 0.2.1 的差异：Release 体积增加约 8.9 MB（内置 GPL-3.0 的 geodata）。
- 校验文件：[release/SHA256SUMS](../release/SHA256SUMS) 更新为 v0.3.0；发布说明见 [release/RELEASE_NOTES_v0.3.0.md](../release/RELEASE_NOTES_v0.3.0.md)。
- Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.3.0>。

### 7.5 v0.4.0（版本历史；目标国家定位一致性 + 二维码订阅导入）

- Release APK：`clash-vergepocket-for-android-0.4.0-release.apk`；大小 **76,669,777 字节**（约 73.1 MiB）；versionCode **5**、versionName **0.4.0**、applicationId `io.github.moonlitpages.vergepocket`；application label `Clash Vergepocket for Android`。
- Release SHA-256：`2ffc2bf5bb22416c960283d4c8d65d1851cb54e25e6d001e756844808538d27b`（与 `release/SHA256SUMS` 一致）。
- `apksigner verify --print-certs`：`Verifies`；证书 DN 仍为 `CN=VergePocket, OU=Android, O=Moonlit-Pages, L=Shanghai, C=CN`，证书 SHA-256 仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`（与 v0.2.1/v0.3.0 相同，可覆盖升级）。
- `aapt2 dump badging`：`compileSdk=36`、`targetSdk=35`、`minSdk=26`、versionCode 5、versionName `0.4.0`、application label `Clash Vergepocket for Android`；新增 `android.permission.CAMERA`，`uses-feature-not-required` 含 camera/autofocus/flash/front。
- 内置 geodata 未变：APK 内 `country.mmdb` 7,671,268、`geoip.dat` 16,876,236、`geosite.dat` 4,410,457 字节，SHA-256 与 MetaCubeX `meta-rules-dat`（`latest`，published 2027-01-01T03:01:44Z）一致（Python `zipfile` 校验通过）。
- 校验文件：[release/SHA256SUMS](../release/SHA256SUMS) 更新为 v0.4.0；发布说明见 [release/RELEASE_NOTES_v0.4.0.md](../release/RELEASE_NOTES_v0.4.0.md)；目标国家逐维度改动清单 [TARGET_COUNTRY.md](TARGET_COUNTRY.md)；后续计划 [ROADMAP.md](ROADMAP.md)。
- Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.4.0>。

### 7.6 v0.4.1（版本历史；P0 稳定性与验证）

- Release APK：`clash-vergepocket-for-android-0.4.1-release.apk`；大小 **76,685,265 字节**（约 73.1 MiB）；versionCode **6**、versionName **0.4.1**、applicationId `io.github.moonlitpages.vergepocket`。
- Release SHA-256：`e85cdadb0c17e19f9098ff48770eff53237b35abe58842582e1fe36704f8284c`（与 `release/SHA256SUMS` 一致）。
- `apksigner verify --print-certs`：`Verifies`；证书 SHA-256 仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`（与 v0.2.1/v0.3.0/v0.4.0 相同，可覆盖升级）。
- `aapt2 dump badging`：`compileSdk=36`、`targetSdk=35`、`minSdk=26`、versionCode 6、versionName `0.4.1`；沿用 `CAMERA` 权限、`uses-feature camera required=false` 与 TikTok `<queries>`；本版无新增运行时权限。
- 校验文件：[release/SHA256SUMS](../release/SHA256SUMS) 更新为 v0.4.1；发布说明见 [release/RELEASE_NOTES_v0.4.1.md](../release/RELEASE_NOTES_v0.4.1.md)；验收见第 14 节。
- Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.4.1>。

### 7.7 v0.5.0（版本历史；P1 首批：自检汇总、首次引导、手动入口）

- Release APK：`clash-vergepocket-for-android-0.5.0-release.apk`；大小 **76,691,753 字节**（约 73.1 MiB）；versionCode **7**、versionName **0.5.0**。
- Release SHA-256：`f1d09bc490b5967e5b1c92f1bd400dd6c9a49771f2f8272aaa52226421550376`（与 `release/SHA256SUMS` 一致）。
- `apksigner`：签名有效，证书 SHA-256 仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2`：versionCode 7 / versionName 0.5.0 / compileSdk 36 / targetSdk 35 / minSdk 26；无新增权限/依赖。
- 单测 83 项通过（未新增测试，沿用 v0.4.1）；构建 `:app:testDebugUnitTest :app:assembleRelease` 成功（2 分 1 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.5.0.md](../release/RELEASE_NOTES_v0.5.0.md)；验收见第 15 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.5.0>。

### 7.8 v0.5.1（版本历史；P1 自定义目标国家档案）

- Release APK：`clash-vergepocket-for-android-0.5.1-release.apk`；大小 **76,708,277 字节**（约 73.2 MiB）；versionCode **8**、versionName **0.5.1**。
- Release SHA-256：`347158bae95f93beed9e3aa50f82dd5d6023c092eef49918aacc92ab4d317b6c`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 8 / versionName 0.5.1 / compileSdk 36 / targetSdk 35 / minSdk 26；无新增权限/依赖。
- 单测 **86 项（12 套件）**全部通过（新增 3 项自定义档案测试）；`:app:testDebugUnitTest :app:assembleRelease` 成功（首次 2 分 26 秒；后续增量 1 分 15–23 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.5.1.md](../release/RELEASE_NOTES_v0.5.1.md)；验收见第 16 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.5.1>。

### 7.9 v0.6.0（版本历史；P1/P2 增量：订阅重试、重启完整恢复、订阅流量/到期、只读诊断）

- Release APK：`clash-vergepocket-for-android-0.6.0-release.apk`；大小 **76,713,561 字节**（约 73.2 MiB）；versionCode **9**、versionName **0.6.0**。
- Release SHA-256：`359a024a931f4676f9daab17be4e4bae4d4010c8824cf66bdb790365f61193a1`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 9 / versionName 0.6.0 / compileSdk 36 / targetSdk 35 / minSdk 26；无新增权限/依赖。
- 单测 **90 项（13 套件）**全部通过（新增 `SubscriptionInfoTest` 3 项与 `ConfigRepositoryTest` 1 项）；`:app:testDebugUnitTest :app:assembleRelease` 成功（最终增量 1 分 17–21 秒；首次 2 分 17 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.6.0.md](../release/RELEASE_NOTES_v0.6.0.md)；验收见第 17 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.6.0>。

### 7.10 v0.7.0（版本历史；P1 系统语言/地区自动切换与恢复）

- Release APK：`clash-vergepocket-for-android-0.7.0-release.apk`；大小 **76,726,055 字节**（约 73.2 MiB）；versionCode **10**、versionName **0.7.0**。
- Release SHA-256：`bfdb997fb9d31500385b9b12df6c04d371accd7c53db4781a641b69a22fc1f40`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 10 / versionName 0.7.0 / compileSdk 36 / targetSdk 35 / minSdk 26；无新增权限/依赖；APK 含 `assets/system-locale.dex`（2,704 字节，SHA-256 `d99e1a70a5f0cfdbed7dad08b76060af06c3f4359f35595905750035e93dac48`）。
- 单测 **14 套件 / 93 项**全部通过（新增 `SystemLocaleResultTest` 3 项）；`:app:testDebugUnitTest :app:assembleRelease` 成功（首次 2 分 23 秒；修复设置刷新后增量 2 分 33 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.7.0.md](../release/RELEASE_NOTES_v0.7.0.md)；验收见第 18 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.7.0>。

### 7.11 v0.8.0（版本历史；对话非英语提示词增强+英译两步发送、普通文本回复兜底）

- Release APK：`clash-vergepocket-for-android-0.8.0-release.apk`；大小 **76,732,611 字节**（约 73.2 MiB）；versionCode **11**、versionName **0.8.0**。
- Release SHA-256：`402668a957661e1b69022490c8d58314309576e8dde3740632f6bb67298256b6`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 11 / versionName 0.8.0 / compileSdk 36 / targetSdk 35 / minSdk 26；无新增权限/依赖。
- 单测 **15 套件 / 97 项**全部通过（新增 `ChatPromptEnhancerTest` 3 项、`OpenAiClientTest.completeTextOmitsJsonModeAndReturnsPlainContent` 1 项；更新 `AiProtocolTest`）；`:app:testDebugUnitTest :app:assembleRelease` 成功（3 分 7 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.8.0.md](../release/RELEASE_NOTES_v0.8.0.md)；验收见第 19 节；漏洞/泄露审计见 [NETWORK_LEAK_AUDIT.md](NETWORK_LEAK_AUDIT.md)；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.8.0>。

### 7.12 v0.9.0（版本历史；IPv6 防旁路 + 可选 DNS 防泄露）

- Release APK：`clash-vergepocket-for-android-0.9.0-release.apk`；大小 **76,735,239 字节**（约 73.2 MiB）；versionCode **12**、versionName **0.9.0**。
- Release SHA-256：`8218f4a070a3dcb182dbbf7e52958a40bb81e3e73bac9a6084d35a9aa8f352b7`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 12 / versionName 0.9.0 / compileSdk 36 / targetSdk 35 / minSdk 26；无新增权限/依赖。
- 单测 **15 套件 / 98 项**全部通过（`ConfigEditingTest` 新增 DNS 防泄露测试并扩展 IPv6 REJECT 断言）；`:app:testDebugUnitTest :app:assembleRelease` 成功（首次 1 分 42 秒；最终增量 1 分 23 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.9.0.md](../release/RELEASE_NOTES_v0.9.0.md)；验收见第 20 节；审计更新见 [NETWORK_LEAK_AUDIT.md](NETWORK_LEAK_AUDIT.md)；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.9.0>。

### 7.13 v0.10.0（版本历史；P2 TikTok 连接诊断与当前节点延迟）

- Release APK：`clash-vergepocket-for-android-0.10.0-release.apk`；大小 **76,747,763 字节**（约 73.2 MiB）；versionCode **13**、versionName **0.10.0**。
- Release SHA-256：`da3ea81ae1e117caaafbca51e31e9bc27b5543a9e432a33f969b2d70f4dc8779`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 13 / versionName 0.10.0 / compileSdk 36 / targetSdk 35 / minSdk 26；无新增权限/依赖。
- 单测 **16 套件 / 101 项**全部通过（新增 `TikTokConnectionDiagnosticsTest` 3 项）；`:app:testDebugUnitTest :app:assembleRelease` 成功（最终增量 1 分 32 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.10.0.md](../release/RELEASE_NOTES_v0.10.0.md)；验收见第 21 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.10.0>。

### 7.14 v0.11.0（版本历史；P1 远程 Provider 状态/刷新、可自定义 TikTok 出口组与嵌套组说明）

- Release APK：`clash-vergepocket-for-android-0.11.0-release.apk`；大小 **76,758,151 字节**（约 73.2 MiB）；versionCode **14**、versionName **0.11.0**。
- Release SHA-256：`a0f3cbf5b770d344129432533489d3a79d6b89442e718600dc03e9af16567246`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 14 / versionName 0.11.0 / compileSdk 36 / targetSdk 35 / minSdk 26；无新增权限/依赖。
- 单测 **16 套件 / 102 项**全部通过（`TikTokRulesTest` 新增 1 项自定义出口组测试）；`:app:testDebugUnitTest :app:assembleRelease` 成功（3 分 47 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.11.0.md](../release/RELEASE_NOTES_v0.11.0.md)；验收见第 22 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.11.0>。

### 7.15 v0.12.0（版本历史；P2 设备指纹只读卡片与实验边界）

- Release APK：`clash-vergepocket-for-android-0.12.0-release.apk`；大小 **76,759,667 字节**（约 73.2 MiB）；versionCode **15**、versionName **0.12.0**。
- Release SHA-256：`919bd5a8003407f416498cb594c701293ff32db2ae2c0486b9d9049f1af06106`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 15 / versionName 0.12.0 / compileSdk 36 / targetSdk 35；未新增权限/依赖。
- 单测 **17 套件 / 104 项**全部通过（新增 `DeviceFingerprintReportTest` 2 项）；`:app:testDebugUnitTest :app:assembleRelease` 成功（最终增量 2 分 16 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.12.0.md](../release/RELEASE_NOTES_v0.12.0.md)；验收见第 23 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.12.0>。

### 7.16 v0.13.0（版本历史；P1 中英日多语言界面）

- Release APK：`clash-vergepocket-for-android-0.13.0-release.apk`；大小 **76,864,715 字节**（约 73.3 MiB）；versionCode **16**、versionName **0.13.0**。
- Release SHA-256：`22f7e11bb9ba99da993adc8bc4497abe9ac193848d5a20786895cff7e7cd3f06`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 16 / versionName 0.13.0 / compileSdk 36 / targetSdk 35；未新增权限/依赖。
- 单测 **18 套件 / 109 项**全部通过（新增 `UiTranslatorTest` 5 项）；`:app:testDebugUnitTest :app:assembleRelease` 最终成功（2 分 50 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.13.0.md](../release/RELEASE_NOTES_v0.13.0.md)；验收见第 24 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.13.0>。

### 7.17 v0.14.0（版本历史；P2 OEM 兼容矩阵、设置页自检与一致性评估抽取）

- Release APK：`clash-vergepocket-for-android-0.14.0-release.apk`；大小 **76,881,455 字节**（约 73.3 MiB）；versionCode **17**、versionName **0.14.0**。
- Release SHA-256：`6026b4ae4f1ce8bb509da1c909dc81b89fd6786676bea260ead72413f6c0e5ed`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 17 / versionName 0.14.0 / compileSdk 36 / targetSdk 35；未新增权限/依赖。
- 单测 **20 套件 / 115 项**全部通过（新增 `OemCompatibilityTest` 3 项、`RegionConsistencyTest` 3 项）；`:app:testDebugUnitTest :app:assembleRelease` 成功（2 分 32 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.14.0.md](../release/RELEASE_NOTES_v0.14.0.md)；兼容矩阵：[OEM_COMPATIBILITY.md](OEM_COMPATIBILITY.md)；验收见第 25 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.14.0>。

### 7.18 v0.15.0（版本历史；城市选择、JP/US 出口守护、对话增强与隐私验证）

- Release APK：`clash-vergepocket-for-android-0.15.0-release.apk`；大小 **76,909,871 字节**（约 73.3 MiB）；versionCode **18**、versionName **0.15.0**。
- Release SHA-256：`d18d19eb86951ba85f41764c24a5e307522cd9b81df74ce00681418ff2ac8996`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 18 / versionName 0.15.0 / compileSdk 36 / targetSdk 35；未新增权限/依赖。
- 单测 **23 套件 / 128 项**全部通过（新增 `TargetCitiesTest` 4、`ExitHealthGuardTest` 5、`RuntimeTikTokRejectTest` 2；`OpenAiClientTest`/`UiTranslatorTest` 各增强）；最终构建 2 分 08 秒。
- 发布说明：[release/RELEASE_NOTES_v0.15.0.md](../release/RELEASE_NOTES_v0.15.0.md)；出口守护：[EXIT_HEALTH_GUARD.md](EXIT_HEALTH_GUARD.md)；隐私决策：[NETWORK_LEAK_AUDIT.md](NETWORK_LEAK_AUDIT.md) 第 7 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.15.0>。

### 7.19 v0.16.0（版本历史；城市应用端到端验证与超时故障注入测试）

- Release APK：`clash-vergepocket-for-android-0.16.0-release.apk`；大小 **76,909,871 字节**（与 v0.15.0 相同，运行时无改动）；versionCode **19**、versionName **0.16.0**。
- Release SHA-256：`a9fd7e3e63dec95a31c237f10a88e9908d012663e754d26489f978b2c46c6c08`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 19 / versionName 0.16.0；无新增权限/依赖。
- 单测 **23 套件 / 129 项**全部通过；`:app:testDebugUnitTest :app:assembleRelease` 成功（3 分 12 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.16.0.md](../release/RELEASE_NOTES_v0.16.0.md)；验收见第 27 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.16.0>。

### 7.20 v0.17.0（当前；RegionViewModel 注入/拆分与 Robolectric/Compose 测试）

- Release APK：`clash-vergepocket-for-android-0.17.0-release.apk`；大小 **76,912,971 字节**（比 v0.16.0 增加 3,100 字节）；versionCode **20**、versionName **0.17.0**。
- Release SHA-256：`d13ee19b27361389efbfa02d548605c68b489d114ee3abf616c6903c093a64e5`（与 `release/SHA256SUMS` 一致）。
- `apksigner` 证书仍为 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`；`aapt2` versionCode 20 / versionName 0.17.0；无新增运行时权限；测试/debug 配置新增 Robolectric 4.16.1 与 Compose `ui-test-junit4`/`ui-test-manifest`。
- 单测 **26 套件 / 141 项**全部通过（v0.16.0 为 23 套件 / 129 项；本版新增 `RegionTargetResolverTest` 5、`RegionSyncMessagesTest` 4、`RegionControlsUiTest` 3）；`:app:testDebugUnitTest :app:assembleRelease` 成功（5 分 08 秒）。
- 发布说明：[release/RELEASE_NOTES_v0.17.0.md](../release/RELEASE_NOTES_v0.17.0.md)；验收见第 28 节；Release 页面：<https://github.com/Moonlit-Pages/clash-vergepocket-for-android/releases/tag/v0.17.0>。

## 8. 0.2.x：Shizuku / Nrfr 集成增量验收（0.2.0 起）

### 8.1 本环境已实际执行

- **工具链**：JDK 21.0.13.1、SDK 36、Build-Tools 36、NDK 29.0.13113456、CMake 3.31.6 安装成功；host AGP 8.11.1 与 vendored `shizuku-embed` 的 composite build 对齐。构建时必须设置 `ANDROID_HOME`，否则 included build 会报“SDK location not found”。
- **内嵌库构建**：`third_party/shizuku-embed` 的 CMake/NDK 原生任务（`libshizuku.so`、`libadb.so`、`librish.so` 等）在三种 ABI 上编译成功；最终 APK 的 `lib/` 已确认包含 `libshizuku.so`、`libadb.so`、`librish.so` 及原 Mihomo 库。
- **编译**：`RegionViewModel`、`RegionScreen`、移植的 `region/carrier/*` 与 `TikTokRules` 通过 Kotlin 编译；修复过两个打包问题（`<instrumentation>` 必须是 `<manifest>` 子元素而非 `<application>` 子元素；排除 BouncyCastle/JSpecify 冲突的 `META-INF/versions/**/OSGI-INF/MANIFEST.MF`）。
- **单元测试**：48 项通过，包括新增的 6 项 TikTok 规则测试。
- **Debug 构建**：`:app:assembleDebug` 成功；合并后的 Manifest 中出现内嵌管理 Provider、`:shizuku` 服务/Activity/Receiver、自指向 instrumentation，以及 `libshizuku.so` 等原生库。
- **Debug 清单核对**：
  - `ShizukuManagerProvider`：`authorities="io.github.moonlitpages.vergepocket.shizuku"`、`exported=true`、`multiprocess=false`、`android:permission="android.permission.INTERACT_ACROSS_USERS_FULL"`、`process=":shizuku"`；
  - `ShizukuInitProvider`：`exported=false`；
  - `RequestPermissionActivity` 受 `INTERACT_ACROSS_USERS_FULL` 保护；`RecoveryJobService` 受 `BIND_JOB_SERVICE` 保护；
  - `PrivilegedCarrierConfigInstrumentation` 的 `targetPackage` 为应用自身。
- **Release 0.2.0**：`:app:assembleRelease` 成功；签名校验与指纹见第 7.2 节；Release 清单静态检查确认没有 debug 的 `PreviewActivity`，内嵌管理组件与 instrumentation 均在。
- **Release 0.2.1（更名版本）**：`:app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` 通过（48 项测试）；label 与用户可见文案已更新；修复 shell 变体覆盖共享 rish 资源的问题，Release 的 rish dex 为 59,720 字节。详见 7.3。

### 8.2 必须由真机完成（本环境未通过）

- 设备无连接，之前的模拟器尝试在 WHPX 下 QEMU 停滞/ADB offline，因此 0.2.1、0.2.0 和 0.1.0 都没有任何设备运行结果。
- 以下验收全部未实测：Android 11+ 通知配对或手动端口/配对码配对、后端启动（UID 2000/0）、宿主 Binder 注入、SIM1/SIM2 读取、国家码/运营商覆盖与还原、OEM 回退（代理 shell 身份/instrumentation）、重启后回写、VPN 热重载、TikTok 实际加载/播放，以及“只安装 Clash Vergepocket for Android 而无需 Shizuku/Nrfr 应用”的端到端验证。
- 验收条件以 `docs/SHIZUKU_NRFR_INTEGRATION.md` 第 7 节（AC-S/P/R/T/E/Q）为准；本文件不将编译/单测通过等同于设备可用。
- 最小设备验证下一步：准备 Android 11+ 真机、活动 SIM、已安装 TikTok 与可用海外节点；开启开发者选项→无线调试→使用配对码，在“解锁”页启动特权服务（期望 UID 2000），读取并覆盖 SIM 国家码/运营商名，再启动 VPN 并加载 TikTok。逐项记录结果；任何一步失败都按“未验证/失败”处理，不能用静态检查替代。

### 8.3 明确的已知限制（0.2）

- Android 11 以下、未 root 的设备无法仅靠在手机内运行 Clash Vergepocket for Android 完成无线调试配对；需要电脑 ADB 或 Root。Android 11+ 仍必须由用户手动开启无线调试并授权一次配对。
- 内嵌库打包了完整上游管理器 UI 与恢复组件，新增 `WRITE_SECURE_SETTINGS`、Wi-Fi/附近设备/旧版定位权限；本应用 UI 默认不启用 TCP、Watchdog、离线启动实验或 Root 启动，但备用“内嵌管理页”可手动开启（高权限/高耗电，不在本环境验证）。
- `shizuku-embed` 是较新的社区 fork（单个维护者、星标很少），本次固定提交并源码 vendored；不构成独立安全审计。其 `ShizukuService.attachApplication` 的管理器 UID 自动放行补丁使得宿主的 `transactRemote` 等标准客户端 API 可用；可能影响安全模型，已在 MODIFICATIONS.md 记录。
- CarrierConfig 覆盖不保证在 Android 16/17 或 OEM ROM 上成功；TikTok 是否可用还取决于 IP/账号/语言/定位/设备指纹与平台风控，不能由本集成保证。
- 设备上仍需要安装 TikTok 本身、有效的海外节点/订阅和活动 SIM（或符合 TikTok 无 SIM 策略的环境）；Clash Vergepocket for Android 不分发 TikTok，也不提供节点。

## 9. 2027-01-01 真机端到端实测（Xiaomi 13 Ultra）

### 9.1 环境与方法

- 设备：Xiaomi 13 Ultra（2304FPN6DC / ishtar），Android 16（API 36），HyperOS OS3.0，1080x2400；PC 通过 USB ADB 驱动。应用使用 `FLAG_SECURE`，界面状态以 `uiautomator dump`、`dumpsys`、`logcat` 和系统回读核对。
- 初始安装已发布的 v0.2.1 Release APK；`versionCode=3`、`versionName=0.2.1`、applicationId `io.github.moonlitpages.vergepocket`，冷启动无崩溃。
- 订阅配置由应用内“订阅 URL 导入/更新”下载到手机私有目录；测试过程中只在 PC 上临时保存订阅与测试配置，并添加 `geox-url.mmdb` 指向仅绑定回环地址的 `country.mmdb` 镜像，通过 `adb reverse` 让手机访问。测试结束已停止镜像并删除这些临时文件；本文不记录任何令牌、节点凭据或 API Key。

### 9.2 已通过或已确认

- **安装与冷启动**：v0.2.1 在真机安装成功并冷启动；后续测试构建覆盖安装后仍能冷启动，应用数据保留。
- **无线调试配对与内嵌特权服务**：通知配对首次等待超时，重试并在系统配对码弹窗仍打开时完成配对；内嵌服务显示 UID 2000（ADB shell）· 启动方式 adb，进程为 shell 身份的 `io.github.moonlitpages.vergepocket_shizuku_server` 与 `:shizuku`，未依赖官方 Shizuku。
- **SIM 读取与覆盖**：SIM1 识别为中国电信（subId 8）。保存 US / AT&T 后 `dumpsys carrier_config` 读到 `sim_country_iso_override_string = us`、`carrier_name_override_bool = true`、`carrier_name_string = AT&T`。点击“还原”后界面显示“SIM 1 · 中国电信 / 未覆盖 / subId 8 · 未覆盖”；系统在 `2027-01-01T16:17:19` 记录 `overrideConfig: subId=8, persistent=false, overrides=null`，当前 `mOverrideConfigs : null`。还原后下拉框/运营商输入仍保留上次选项，但状态标签和系统回读均为未覆盖。
- **订阅导入与配置模型**：订阅 URL 导入校验通过（0 条提示）；生成“导入的配置”，识别为订阅。解析结果：57 个节点、15 个 select 策略组、1559 条规则；`Proxy` 与 `Others` 均默认指向首个海外节点（香港01），最后一条为 `MATCH,Others`。
- **GeoIP 本地镜像验证**：原订阅不含 `geox-url`，冷启动 VPN 失败并显示 `rules[1557] [GEOIP,CN,DIRECT] error: can't download MMDB: context deadline exceeded`。将测试配置仅增加 `geox-url.mmdb` 指向本机回环镜像后，内核日志确认拉取 `country.mmdb` 成功，VPN 随即连接。
- **VPN 与海外出口**：VPN 已连接，`tun0=172.19.0.1/30`，本机混合端口 `127.0.0.1:7890` 监听；经混合端口与经 TUN（强制 IPv4）查询 `ipinfo.io/country`、`ifconfig.co/country` 均返回 **HK / Hong Kong**。策略页 `Proxy` 的“当前出口”显示“香港01”。
- **TUN 栈修复**：修复前 TUN 日志只有 `[DNS] hijack udp:...`，TCP 到 fake-IP 域名与公网 IP 均超时，无 `[TCP]` 转发记录；将 `MihomoEngine.startTun` 的 `stack` 从 `system` 改为 `gvisor` 后重新构建、覆盖安装并验证，TUN IPv4 出口恢复为 HK，日志出现 `[TCP] 172.19.0.1:... --> 34.117.59.81:443 match Match using Others[🇭🇰香港01]` 等真实转发记录。
- **TikTok 联网加载（仅加载，未到播放）**：真机实际安装的是 `com.zhiliaoapp.musically`（TikTok 48.4.2，入口 `SplashActivity`）；`com.ss.android.ugc.trill` 未安装。冷启动后通过香港出口加载了服务条款/隐私政策更新弹窗与登录页，`libclash` 记录了 TikTok 流量经 `Others[🇭🇰香港01]` 代理。点击“同意”条款弹窗后进入登录/注册页；该版本没有“跳过/游客”入口，返回键后落到要求 6 位验证码的身份验证页。未输入账号、未输入或重发验证码，随即强制停止 TikTok。

### 9.3 本轮代码修改与构建

- 修改：`app/src/main/java/io/github/moonlitpages/vergepocket/engine/MihomoEngine.kt` 的 `startTun`，将 `stack = "system"` 改为 `stack = "gvisor"` 并补充原因注释。仓库当前仅此一处代码修改（另有文档更新）。
- 构建：在 ASCII 路径和足够磁盘空间的 `D:` 临时副本上执行 `:app:assembleRelease` 成功（3 分 04 秒）；`app-release.apk` 大小 67,444,175 字节，SHA-256 `2fab32c68774a634a79fda3155bc7d85c1bf777e42e27968b47535a560e6b28c`；`apksigner` 使用与 v0.2.1 相同的发布签名证书（SHA-256 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`），versionCode 3 / versionName 0.2.1。
- 测试：`:app:testDebugUnitTest` 通过，7 个测试套件共 **48 项，0 失败、0 错误、0 跳过**。
- 测试构建已覆盖安装到测试机，并留存于被 `.gitignore` 忽略的 `dist/clash-vergepocket-for-android-0.2.1-gvisor-test.apk`。尚未提交、提升版本号或发布。

### 9.4 未通过、阻塞与未修复问题

- **TikTok 实际播放未验证**：账号登录/身份验证是当前阻塞点；没有登录、没有验证码输入，无法负责任地声称视频加载或播放成功。需要用户先在手机上完成登录，再复测内容流/播放。
- **GeoIP 数据依赖**：AAR 不内置 GeoIP，含 `GEOIP` 规则的真实订阅在默认 GitHub 源下载失败时无法启动；应用尚无内置的 MMDB 导入/镜像设置界面。本次仅用本地回环镜像完成验证，未修改应用增加该能力。
- **热重载后首页状态未刷新（未修复）**：在 VPN 运行中把一个配置设为当前时，观察到 VPN 句柄未重建、通知标题更新为新配置，但首页仍显示旧配置名；代码审查确认 `reloadProxy()` 成功路径只更新通知，没有设置 `VpnRuntime.phase`。该现象未在 gvisor 修复后重新做完整对照，也未在本轮修复。
- **停止后内核监听残留（未修复）**：在之前失败状态下的“停止代理”操作后，界面显示未连接但 `127.0.0.1:7890` 仍在监听，随后再次启动曾卡住并失败；本轮通过强停应用清除了旧进程。该清理路径未修改。
- **TikTok 其他区域风控**：即使解决登录，仍可能受账号、IP、语言、定位、设备指纹等影响；本次没有验证账号登录后的内容或播放。

### 9.5 收尾状态

- SIM1 已还原为“中国电信 / 未覆盖”，系统 CarrierConfig 覆盖为 `null`。
- 本轮测试结束后已强停 VergePocket：无 VPN 连接、无 `tun0`、`7890` 不再监听；本地镜像已停止，`adb reverse` 已移除。
- 已删除 PC 上的订阅 YAML、测试配置、`country.mmdb`、UI 快照/截图与手机端临时 XML/截图；没有把订阅令牌、节点凭据或 API Key 写入仓库或验收记录。
- 测试机当前安装的是带 `gvisor` 修复的测试构建（versionCode 仍为 3）；工作区仍有未提交的代码和文档修改。

### 9.6 最小下一步

1. 用户在手机上手动登录 TikTok（完成必要的身份验证）后，重新应用 SIM 覆盖、启动带本地 GeoIP 镜像的 VPN，再验证 TikTok 内容流与实际播放。
2. 评价是否提供 GeoIP 数据导入/内置或可配置镜像，避免真实订阅因默认下载源不可达而无法启动；同时检查 AAR 升级是否能在保持 gvisor 栈的前提下带来热重载/停止清理改进。
3. 修复 `reloadProxy()` 的首页状态更新与 `stopProxy()` 的内核/监听清理，并补真机回归后再考虑提升版本号和发布。

## 10. 2027-01-01 对话配置修复与解锁能力验证（Xiaomi 13 Ultra）

### 10.1 问题现象与根因

- 用户反馈“对话配置”无法发送提示词，报超出上下文。
- 代码根因：`MainViewModel.sendChat()` 在发送前直接拒绝 `opened.yaml.length > AiProtocol.MAX_CONTEXT_CONFIG_CHARS`（80,000）；真机当前订阅配置约 9.1 万字符（原始订阅 YAML 90,827 字符），因此在请求模型之前就被拦截。
- 仅提高阈值并不够：原协议把完整 YAML 放入 system prompt，要求模型返回完整 YAML，并会在历史消息中回放完整 YAML 草稿；大订阅会导致上下文或输出截断风险。还需要修正两个影响对话修改 VPN/解锁配置的问题：合并模式把新增规则追加到了 `MATCH` 之后（规则不可达），以及对话修改顶层 `mode` 未同步到运行模式。

### 10.2 本轮实现

- 小配置（YAML ≤ 80,000 字符）保留原有完整 YAML 对话协议，不改变既有行为。
- 大配置（>80,000 字符）不再拒绝发送：只发送配置摘要，并要求模型返回 `{"reply":"...","patch":{"ops":[...]}}`。摘要含原始长度/数量、除大列表外的顶层字段、节点名称与类型（不含地址和凭据）、策略组名称/类型/成员数与少量成员示例、首尾及 TikTok/解锁相关规则索引。
- 新增 `ConfigPatch`，在本地完整 YAML 上应用局部操作：`set`、`upsertGroup`、`setGroupMembers`、`deleteGroup`、`upsertProxy`、`deleteProxy`、`addRule`、`updateRule`、`removeRule`；每步校验并报告失败操作序号，结果再通过完整配置校验。大配置补丁草稿标记为精确修改，界面只显示“应用修改”，应用时直接保存本地合并后的完整结果，不会丢失更新/删除。
- `ConfigMerger.merge()` 的新增规则改为插入首条 `MATCH` 之前并跳过完全重复项；对话应用的激活配置若修改了顶层 `mode`，通过 `applyValidatedYaml` 先同步 `settingsStore.mode` 与 UI 状态，再按新值热重载。
- 请求上下文加入字符预算：小配置全量提示上限 120,000 字符，大配置摘要提示上限 48,000 字符（摘要本身上限 28,000 字符）；最多取最近 8 条非错误消息，按从新到旧预算裁剪并保持时间顺序，最新用户消息始终保留。大配置历史不再回放完整 YAML 提案。
- 系统提示与 UI 明确能力边界：对话只能操作 YAML 配置；不能直接设置 SIM 运营商覆盖、无线调试配对、内嵌特权服务启停或执行 TikTok 登录。

### 10.3 自动化测试与构建

- `:app:testDebugUnitTest`：8 个测试套件共 **56 项，0 失败、0 错误、0 跳过**。新增 `ConfigPatchTest` 5 项，`AiProtocolTest` 增加 3 项（补丁 JSON、摘要/凭据隔离与历史预算），`ConfigMergerTest` 更新断言以验证规则插入 `MATCH` 之前。
- `:app:assembleRelease` 成功（3 分 37 秒）；产出 `app-release.apk` 67,452,843 字节，SHA-256 `49431efff5559ca6b3d48161390347ca8c7e38433169a55aa6eed7cea0d05705`；versionCode 3 / versionName 0.2.1；`apksigner` 验证使用与 v0.2.1 相同的发布证书（证书 SHA-256 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`）。
- 已用 `adb install -r` 覆盖安装到测试机；测试产物保存在 `dist/clash-vergepocket-for-android-0.2.1-chat-test.apk`（`.gitignore` 忽略）。仍未提交、提升版本号或发布。

### 10.4 真机与真实 DeepSeek 验证

- 真实激活订阅（约 9.1 万字符）只读提问：通过应用对话页发送 “Explain the current mode, proxy group count, and rule count. Do not modify anything.”；未出现上下文报错，DeepSeek 正常回复 `mode=rule`、15 个策略组、1559 条规则，且明确未修改配置。此次未改动真实订阅。
- 为避免影响真实订阅，另通过本机回环 HTTP + `adb reverse` 导入可控的大型测试配置 `AI-Test`（88,174 字符，2 个测试节点、3 个策略组、1655 条规则，含 TikTok 规则与 `MATCH,Others`）；未将其设为当前配置，测试结束后已删除。
- **VPN 策略修改**：在 `AI-Test` 对话页发送新增名为 `AI_POLICY` 的 select 策略组（成员 DIRECT、REJECT）并将 `DOMAIN-SUFFIX,ai-policy.invalid,AI_POLICY` 加为首条规则的提示。DeepSeek 返回局部补丁；应用本地应用并校验通过，草稿摘要显示“策略组：新增 1”“规则：新增 1”；点击“应用修改”后显示“已应用对话补丁并保存”。
- **TikTok 解锁配置层**：继续发送把 tiktok.com 与 tiktokcdn 两条规则改用 Proxy（替代 GlobalTV）、保持规则数量/顺序及其他配置不变的提示。DeepSeek 使用摘要索引 1、2 返回两条 `updateRule`；本地校验通过，摘要显示规则新增 2/删除 2；应用后保存成功。之后只读追问时模型确认这两条规则现在指向 Proxy、`AI_POLICY` 成员为 DIRECT/REJECT。期间有一次只读追问模型未按 JSON 返回，应用按协议显示“模型响应不是约定的 JSON 对象”且没有修改；重发“只返回 JSON、patch 为 null”后成功。
- **解锁模块能力边界**：发送要求把 SIM1 国家码设为 US、运营商改为 ATT 并启动内嵌特权服务的提示；模型明确回答这些不属于 YAML，无法通过配置补丁完成，并指示到“解锁”页手动设置；未生成任何草稿、未修改配置。
- 结论：通过对话提示词可以（在大配置摘要+补丁模式下）修改 VPN 策略组、规则与顶层配置并保存，也可以配置 TikTok 解锁模块的配置层（域名规则与策略组映射）；不能通过对话直接修改 SIM 运营商覆盖、无线调试配对、内嵌特权服务或 TikTok 登录。这些操作仍须在“解锁”页或 TikTok 内完成。
- 模型格式限制：真实服务（`deepseek-flash`）多数请求返回合法 JSON，但一次只读追问返回非 JSON 被应用拦截，重试成功；不能把单次模型格式不合规视为配置已应用。

### 10.5 清理与剩余限制

- 已删除 `AI-Test` 配置；配置列表恢复为原有两条订阅，当前配置仍是真实订阅。
- 已强停 VergePocket：应用进程为空、无 VPN 连接、`7890` 不再监听；已停止临时配置 HTTP 服务并移除 `adb reverse`，删除 `C:\tools\adb-tmp\ai-chat` 与对话测试产生的 UI 临时快照；重新读取 SIM 后界面显示“中国电信 / 未覆盖”，系统活动覆盖为 null（最新写入 16:53:12 overrides=null）。
- 收尾备注：测试及收尾期间手机曾被外部操作切到 TikTok，并再次写入 SIM 覆盖（16:27、16:52 等）；上述为最后一次还原与核对的结果。若手机上其他自动化仍在运行，可能再次应用覆盖或启动 VPN；本轮对话代码不会执行这些原生解锁/启动操作。
- 大配置摘要只列出首尾及 TikTok/解锁相关规则，未列出的规则不能通过索引修改；如需修改需在提示中给出具体规则或先新增/替换为可定位规则。`upsertProxy`/`upsertGroup` 需要提供完整对象；模型必须遵守 JSON 协议。小配置仍沿用完整 YAML 协议。

## 11. 2027-01-01 对话 JSON 输出加固与中文输入说明

### 11.1 问题澄清

- 应用输入框原生支持中文/任意 Unicode，`OpenAiClient` 将消息内容原样序列化并发送，应用不翻译、不改写用户输入。测试中发送英文提示只是因为 `adb shell input text` 对中文注入不可靠；产品行为不受此测试限制影响。
- 第 10 节中“模型响应不是约定的 JSON 对象”来自一次只读追问：模型返回了普通文本，被 `AiProtocol.parseReply()` 正常拦截，没有修改配置。原系统提示虽然已要求“只返回 JSON”，但自然语言约束不能保证模型每次遵守，因此本轮补充 API 级 JSON 输出约束与兼容回退。

### 11.2 本轮实现

- `OpenAiClient.chat()` 的请求体默认追加 `"response_format":{"type":"json_object"}`；若服务返回 HTTP 400 或 422（例如不支持该可选字段），自动回退一次为原来的最小请求体（不含 `response_format`）；401/403/404/429/5xx 等状态不重试。
- `OpenAiException` 增加可选的 `httpStatus` 供上述回退判断使用，错误文本与脱敏行为保持不变。
- 两套系统提示（小配置完整 YAML 模式与大型配置摘要模式）都增加约束：即使只是解释、拒绝请求或表示无法执行，也必须返回约定的 JSON（json）对象，对应 `yaml`/`patch` 为 null；同时仍保留 JSON 格式示例，满足 DeepSeek JSON Output 对提示中包含 `json` 字样与格式样例的要求。
- 未增加任何“中文翻译成英文”的产品层；中文用户输入直接发送给模型。

### 11.3 自动化测试与构建

- `OpenAiClientTest` 更新/新增断言：普通 chat 请求包含 `"response_format":{"type":"json_object"}`；本地模拟服务对含该字段的请求返回 HTTP 400 时，客户端自动重试且第二次请求不含 `response_format`，共两次请求后成功；HTTP 401 只请求一次（不误触发回退）。
- 全部单测：8 个测试套件 **57 项，0 失败、0 错误、0 跳过**。
- `:app:testDebugUnitTest :app:assembleRelease` 同次构建成功（10 分 12 秒）；`app-release.apk` 67,454,439 字节，SHA-256 `19f801bc4a9fd9da6d487e38242704e72ccb727ab85dfcfd7cb0195ff92d17ab`；versionCode 3 / versionName 0.2.1；`apksigner` 验证仍使用 v0.2.1 同一发布证书（SHA-256 `1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`）。
- 已 `adb install -r` 覆盖安装成功；测试产物保存在 `dist/clash-vergepocket-for-android-0.2.1-chat-json-test.apk`（`.gitignore` 忽略）。

### 11.4 真机验证状态（被锁屏阻塞）

- 新 APK 安装成功并启动到应用，但设备随后被系统锁屏：`mWakefulness=Dozing` → 唤醒后界面提示“请用图案密码或指纹解锁”，`deviceLocked=1`；ADB 无法进入应用对话页，且未尝试绕过锁屏。
- 因此**本轮未能在真机上向真实 DeepSeek 发送请求**，不能声称 `response_format` 已在目标设备/模型上实测；当前证据是 57 项单测（请求体/回退/不误重试）与 DeepSeek 官方 JSON Output 文档（设置 `response_format={"type":"json_object"}`、提示含 `json` 字样与格式示例）。
- 本轮收尾复核：应用已强停，无 VPN、无 `7890` 监听；SIM1 活动覆盖为 null（最新写入 16:53:12 overrides=null）；临时测试服务/目录、UI 快照、Gradle 缓存与 `V:` 映射已清理。

### 11.5 下一步

1. 在手机上用图案/指纹解锁后，打开真实订阅的“对话配置”页，发送一次只读提示（例如要求列出当前模式和策略组名），确认真实 DeepSeek 返回 JSON 并被应用正常解析；若首次请求被服务拒绝，回退路径也应使对话成功。
2. 如需验证中文输入，可直接用系统输入法键入中文后发送；也可在连接物理键盘/输入法的情况下测试。ADB 自动化测试应预先将中文提示翻译为英文，仅作为输入手段，不改变产品。
3. 仍待在用户确认后提交、提升版本号与发布；当前改动未提交、未发布。

## 12. 2027-01-01 v0.3.0：开箱即用升级、发布与真机验证

### 12.1 本轮目标与实现

- **内置 GeoIP/GeoSite**：把 MetaCubeX `meta-rules-dat`（GPL-3.0）的 `country.mmdb`、`geoip.dat`、`geosite.dat` 放入 `app/src/main/assets/geodata/`，随 `LICENSE.txt`、`NOTICE.txt` 一起打包。`MihomoEngine.ensureBundledGeoData(context)` 在 `startSession` 与 `reloadSession` 前检查 `filesDir/mihomo` 下的三个文件：存在、均 ≥1 MB 且 `.geo-data-revision` 等于 `meta-rules-dat-2027-01-01` 时跳过；否则逐个从 assets 复制到临时文件后替换，全部成功才写标记。这样首次安装或升级后无需再联网下载 `country.mmdb` 即可使用 `GEOIP`/`GEOSITE` 规则。
- **订阅自动补齐 TikTok 规则**：`TikTokRules.prepareForSubscription(yaml)` 在解析后的配置没有任何 `tiktok.com`/`tiktokv.com` 规则、且存在 `PROXY` 或任一 `select` 策略组时，向 `targetGroup()` 补齐 20 条 TikTok/ByteDance 域名规则（插在第一条 `MATCH` 前）；候选 YAML 再次通过校验才返回。`MainViewModel` 仅在 `refreshSubscription` 与 `importTextInternal` 的订阅来源分支调用；消息中附注新增条数与目标组。已有 TikTok 规则（包括服务商自带）或没有可选策略组时不改写。手动“添加 TikTok 代理规则”按钮保留。
- **TUN 栈**：`MihomoEngine.startTun` 固定使用 `gvisor`（0.2.1 公开版为 `system`，真机 TCP 超时）。本版本首次把该修复纳入正式发布。
- **对话与 JSON 加固**（并入 0.3.0）：大配置（>80,000 字符）摘要 + `patch.ops` 局部补丁；小配置完整 YAML；JSON 请求 `response_format: {"type":"json_object"}`，HTTP 400/422 自动回退最小请求体，401 等不重试；两套系统提示在解释/拒绝时也要求返回 JSON；规则合并插入首个 `MATCH` 前；对话修改激活配置的 `mode` 时同步运行模式；对话历史按字符预算裁剪。
- **热重载状态**：`VergeVpnService.reloadProxy()` 成功后设置 `VpnRuntime.phase.value = VpnPhase.Running(active.name)`，首页不再显示旧配置名。
- **许可**：`THIRD_PARTY_NOTICES.md` 新增 MetaCubeX 条目（来源、版本、SHA-256、GPL-3.0、内置文件角色）；`assets/geodata/NOTICE.txt` 记录相同信息。
- **版本**：`app/build.gradle.kts` versionCode 3 → 4，versionName `0.2.1` → `0.3.0`。

### 12.2 自动化测试与构建

- `:app:testDebugUnitTest :app:assembleRelease`（2027-01-01，Windows 11，JDK 21，Gradle 8.14.3，AGP 8.11.1）**BUILD SUCCESSFUL in 4m 51s**。
- 测试结果：8 个套件 **60 项，0 失败、0 错误、0 跳过**。逐套件：
  - `AiProtocolTest` 9；`ConfigEditingTest` 5；`ConfigMergerTest` 6；`ConfigPatchTest` 5；`ConfigRepositoryTest` 6；`ConfigValidatorTest` 12；`OpenAiClientTest` 8；`TikTokRulesTest` 9。
  - 本轮新增 3 项 `TikTokRulesTest`：自动补齐且在首个 `MATCH` 前、幂等；已有 provider TikTok 规则时不改写；无 `PROXY`/`select` 组时不补齐。
- 构建产物：`app/build/outputs/apk/release/app-release.apk`，76,380,377 字节，SHA-256 `68743b919d9753487c8cb4255ee049a4898cadaa00b3d9603bf1e187a9f75d42`；已复制到 `dist/clash-vergepocket-for-android-0.3.0-release.apk`（`dist/` 被 `.gitignore` 忽略）并上传 Release。
- APK 校验：`apksigner` 与 `aapt2` 结果见 7.4；Python 读取 APK 内 geodata 三个文件，字节数与 SHA-256 均与上游一致；`assets/geodata/LICENSE.txt`、`NOTICE.txt` 存在。
- 构建说明：首次尝试在 `:shizuku-embed:embedded` 解析依赖时因 `dl.google.com` TLS 握手被远端中断而失败（`Could not resolve androidx.lifecycle:lifecycle-viewmodel-savedstate:2.9.0 … Remote host terminated the handshake`），为网络问题；随后重试成功（4 分 51 秒）。另：尝试用 `-D` 传 Gradle 重试参数时被命令行误解析为任务名，未使用。

### 12.3 真机验证（Xiaomi 13 Ultra，Android 16 / HyperOS 3.0）

- 设备状态：本轮开始时曾处于锁屏（第 11 节记录的 `deviceLocked=1`），随后设备已解锁；安装 v0.3.0 时 `deviceLocked=0`、`mWakefulness=Awake`、前台为桌面。未尝试绕过任何锁屏。
- 安装：`adb install -r app-release.apk` 成功（覆盖 v0.2.1 的 JSON 加固测试包）；`dumpsys package` 显示 `versionCode=4`、`versionName=0.3.0`。启动 `MainActivity` 后前台为应用。
- VPN 与内置 geodata：应用首页显示“代理已连接，当前配置：导入的配置”。`dumpsys connectivity` 含 `VPN CONNECTED … InterfaceName: tun0`。在应用进程（pid 18922）日志中看到：
  - `libclash: [TCP] 172.19.0.1:41532 --> 124.251.34.42:443 match GeoIP(cn) using DIRECT`（以及同类多条）——内置 GeoIP 数据已加载，GeoIP 规则能正常匹配；当时读取的 logcat 中未见 0.2.1 时代 `can't download MMDB: context deadline exceeded` 类错误。
  - `libclash: [TCP] 172.19.0.1:39856 --> 142.251.150.120:443 match Match using Others[🇭🇰香港01 官网:conyss.uk]`（及同类多条）——`gvisor` TUN 下 TCP 经代理节点转发正常，出口策略为香港节点。
  - 首页流量计数有上下行（如 896 B/s、4.8 KB/s），与 TUN 已在转发一致。
- 真实 DeepSeek 对话（补做第 11 节被锁屏阻塞项）：在真实订阅（约 9 万字符的大配置）的“对话配置”页，通过 ADB 输入英文只读提示 “Read only: list current mode, proxy-group count and rule count. Do not modify.”（中文输入仅受 `adb shell input text` 限制，应用本身不翻译）并点击“发送”。约十余秒后应用显示模型回复：“当前配置只读信息：mode = rule；策略组数量 = 15 个；规则数量 = 1559 条。未做任何修改。”。这证明：
  - 真实 DeepSeek 服务接受了 `response_format: {"type":"json_object"}` 请求字段；
  - 返回的 JSON 被 `AiProtocol` 正常解析并展示，没有触发非 JSON 拦截；
  - 大配置摘要只读提问路径正常，且未产生配置修改（回复为只读信息，输入框清空）。
- 未在本轮真机验证的项：订阅自动补齐 TikTok 规则的真机 UI 全流程（由上述 3 项单元测试与导入代码路径覆盖）；`.geo-data-revision` 标记在跨版本升级后的重复启动幂等性（代码审阅）；“停止代理”后的 `7890` 监听残留（已知问题，本轮未修改，见 12.4）；TikTok 实际视频播放。
- 测试期间手机上仍有外部自动化活动（曾自行启动应用/VPN、操作其它应用）；以上为 17:38–17:41（Asia/Shanghai）观察到的应用进程与日志结果。

### 12.4 本轮未修复 / 已知限制

- **停止代理后 7890 监听残留**：个别失败状态下 `127.0.0.1:7890` 监听可能残留。已调研 `libmihomo-android` 的 `stopTun()`（`isRunning` 时会调用 `handleStopListener()`）与 `stopListener` 动作，但本轮未改 `stopProxy` 清理逻辑；请勿视为已修复。VPN 停止后系统不再把流量送入 TUN，残留的是本地混合端口监听。
- `rule-providers` 或顶层 `geox-url` 指向的远程文件仍按配置联网获取，网络不可达时仍可能影响启动/规则生效；应用不提供自定义 geodata 导入界面。
- TikTok 实际视频播放仍未验证；CarrierConfig 覆盖与账号/地区/设备风控不保证成功。新用户仍需自行安装并登录 TikTok、完成无线调试配对/特权服务授权与 SIM 覆盖、自备可用海外订阅。
- JSON 回退（服务返回 400/422 后去掉 `response_format`）时仍需模型自行遵守提示；非 JSON、截断或内容策略拒绝会被拦截并提示重试。
- 本轮仅构建 Release（`:app:testDebugUnitTest :app:assembleRelease`），未重新打包完整 Debug APK。

### 12.5 收尾

- Release 流程见 7.4：APK 与 `SHA256SUMS`、`RELEASE_NOTES_v0.3.0.md` 随 GitHub Release v0.3.0 发布。
- 设备与应用：验证结束后强停 VergePocket（并核对无 VPN、无 `7890` 监听），清理本轮产生的 UI 快照与临时目录；Gradle daemon、`D:\dsh-gradle-home` 与 `V:` 映射在发布收尾时清理。若手机上的外部自动化仍在运行，可能再次启动应用/VPN 或改写 SIM 覆盖，应以设备当时状态为准。

## 13. 2027-01-01 v0.4.0：目标国家定位一致性、二维码订阅导入与日本一致性测试

### 13.1 本轮实现（按维度）

- **目标国家档案**（`region/data/TargetCountryProfiles.kt`）：覆盖 `CountryPresets` 全部 28 国；每国含时区、代表城市与经纬度、TikTok 应用语言/地区标签、默认运营商（来自 `PresetCarriers`；PT/NZ/AR/ZA 无预设仅覆盖国家码）、节点别名；`CountryNodeMatcher` 用国旗 emoji（由代码计算）与中英文国家/城市别名匹配节点名，ASCII 别名要求字母边界（`US` 不匹配 `Russia`，但匹配 `US01`/`US-01`）；`CountryExitPlanner` 仅在 `Selector` 组中选叶节点，允许一层嵌套 `Selector` 子组，不能强制 `url-test`/`fallback`。
- **定位一致性读取**（`region/LocationConsistency.kt`）：`TIKTOK_PACKAGES` 为 `com.zhiliaoapp.musically`、`com.ss.android.ugc.trill`、`com.zhiliaoapp.musically.go`（不含抖音）；读取系统时区/自动时区、系统 locale、TikTok 应用 locale（Android 13+ `LocaleManager.getApplicationLocales`）、TikTok 精确/大致位置权限、系统定位开关、Build 型号/指纹。
- **设置存储**（`data/SettingsStore.kt`）：`AppSettings.targetCountry`（DataStore key `target_country`），仅本地保存。
- **解锁页目标国家卡片**（`ui/screens/RegionScreen.kt` + `region/RegionViewModel.kt`）：28 国下拉；显示目标档案与每个维度“当前值→目标值”与状态；`应用目标国家（同步设备与 VPN 出口）` 依次执行：
  1. `syncSims`：对所有活动 SIM 调 `CarrierConfigManager.setCarrierConfig(subId, country, defaultCarrier)` 并回读；
  2. `syncTimezone`：`settings put global auto_time_zone 0` + `cmd alarm set-timezone <IANA>`；
  3. `syncTiktokApps`：Android 13+ `cmd locale set-app-locales <pkg> --locales <locale>`；`pm grant` 精确/大致位置 + appops `fine_location`/`coarse_location` allow；
  4. `syncLocationAndGps`：`cmd location set-location-enabled true`；`appops set <uid> android:mock_location allow`；注册 `gps` + `network` 测试提供者并 `set-test-provider-location` 到档案坐标（gps 精度 30、network 精度 50）；
  5. `MainViewModel.applyTargetCountryExit`：查询内核 `queryProxies()`，以 `TikTokRules.targetGroup(config)` 为根组，由 `CountryExitPlanner` 选出匹配节点，逐条 `MihomoEngine.changeProxy` 并刷新策略状态。
- **模拟 GPS 管理**：`detectMockGps` 通过特权 shell `dumpsys location` 检查 `gps provider [mock]`；卡片可“移除模拟 GPS（恢复真实 / 网络定位）”；重启后测试提供者失效需重新应用（界面有提示）。
- **目标国家出口匹配**：VPN 未连接时提示先启动后再应用；没有匹配的可选节点或目标组非 `select` 时提示手动选择；节点名匹配只作启发式，**应用不查询出口 IP 国家**。
- **扫码导入订阅**（`core/SubscriptionQr.kt`、`ui/screens/ProfilesScreen.kt`、`gradle/libs.versions.toml`、`app/build.gradle.kts`、`AndroidManifest.xml`）：配置页“添加配置”新增“扫码导入订阅（二维码）”，使用 `com.journeyapps:zxing-android-embedded:4.3.0`（传递依赖 `com.google.zxing:core:3.4.1`，Apache-2.0）；相机权限按需请求。`SubscriptionQr.parse` 支持纯 `http(s)` URL（可带周围文字）、`clash://` / `clashmeta://` / `mihomo://install-config?url=…`（可选 `name`，支持百分号编码），拒绝非订阅内容；结果交给现有 `importFromUrl`（HTTPS/本地地址校验、下载上限、校验、TikTok 自动规则、保存）。CAMERA 权限加入 Manifest，`android.hardware.camera` 等声明 `required=false`。
- **包可见性**：Manifest 新增仅针对 3 个 TikTok 包的 `<queries>`（Android 11+ 必需；不申请 `QUERY_ALL_PACKAGES`）。
- **Shell 执行修复**（`region/carrier/PrivilegedShell.kt`）：不调用 `Process.exitValue()`；用 `ShizukuRemoteProcess.waitForTimeout`（远端自行捕获）等待完成，shell 内 `__PRIV_SHELL_EXIT__:` 标记退出码，规避 Shizuku 远程 `waitFor(timeout)` 误抛 `process hasn't exited`；外层 `jp/sh` 转入 `syncTarget` 的每步错误提示。
- **版本**：versionCode 4→5，versionName 0.3.0→0.4.0。
- **文档/声明**：`docs/TARGET_COUNTRY.md`（逐维度改动清单 + 28 国档案 + 切换说明 + 手动项）、`docs/ROADMAP.md`（后续迭代路线图）、README、本文件、`release/RELEASE_NOTES_v0.4.0.md`、`release/SHA256SUMS`、`THIRD_PARTY_NOTICES.md`（新增 ZXing 条目）。

### 13.2 自动化测试与构建

- `:app:testDebugUnitTest :app:assembleRelease` 成功（含 zxing 依赖首次解析，**3 分 24 秒**）。
- 10 个套件 **76 项，0 失败、0 错误、0 跳过**：`AiProtocolTest` 9、`ConfigEditingTest` 5、`ConfigMergerTest` 6、`ConfigPatchTest` 5、`ConfigRepositoryTest` 6、`ConfigValidatorTest` 12、`OpenAiClientTest` 8、`SubscriptionQrTest` 6、`TargetCountryProfilesTest` 10、`TikTokRulesTest` 9。
- `TargetCountryProfilesTest` 覆盖：28 国档案合法（IANA 时区、locale、经纬度）；US/HK/JP 关键值；无运营商预设（NZ）；国旗/名称/城市匹配；ASCII 别名边界（Russia/Belarus 不匹配 US）；候选节点过滤；`CountryExitPlanner` 直接叶节点、嵌套 `Selector`、优先当前子组、非 `select`/无匹配返回 null。
- `SubscriptionQrTest` 覆盖：纯 HTTPS URL、空白/引号、`clash://install-config` 解码与 `name`、`clashmeta://` 本地 HTTP、含 URL 的文字、拒绝空/非 URL/FTP/无 `url` 参数。
- 最终 APK：`app/build/outputs/apk/release/app-release.apk` → 76,669,777 字节，SHA-256 `2ffc2bf5bb22416c960283d4c8d65d1851cb54e25e6d001e756844808538d27b`；`dist/` 副本同名；versionCode 5 / versionName 0.4.0；`apksigner` 验签通过（证书 SHA-256 不变）；`aapt2` 确认 `CAMERA` 权限与 `uses-feature-not-required`；geodata 三文件 SHA-256 与 v0.3.0 相同。构建顺序上：先在无 QR 依赖下构建/验证目标国家（中间 APK 哈希不再发布），并入 `zxing` 后最终重建，以上为最终值。

### 13.3 真机验证（Xiaomi 13 Ultra，Android 16 / HyperOS 3.0）

设备状态与外部干扰：测试全程设备已解锁；外部自动化曾并发启动/切换 TikTok、把系统时区改为 Asia/Taipei、把 SIM 覆盖写成 JP/NTT docomo 或 US/AT&T、把目标国家选为 TW。下列为 2027-01-01 本轮实际执行并读取到的值（主要为 18:25–18:36 Asia/Shanghai，切换时区后设备本地时钟相应变化）。

**（1）一键同步：HK（约 18:25）**

- 操作：解锁页目标下拉选择 `HK · 中国香港` → 点“应用目标国家（同步设备与 VPN 出口）”。
- 同步结果（界面“同步结果”）：`目标：HK · 中国香港（Asia/Hong_Kong · zh-HK）`；`SIM SIM1 → HK · CMHK`；`时区 → Asia/Hong_Kong（已关闭自动时区…）`；`com.zhiliaoapp.musically 应用语言 → zh-HK`；`…定位权限 → 已授予（精确 + 大致位置）`；`系统定位总开关 → 开`；`模拟 GPS → 22.3193, 114.1694（香港；gps + network 测试提供者…）`；证书指纹保持真机。命令回读：
  - `persist.sys.timezone=Asia/Hong_Kong`、`auto_time_zone=0`、`time_zone=null`；`cmd locale get-app-locales com.zhiliaoapp.musically` → `[zh-HK]`；
  - `cmd location is-location-enabled=true`；`dumpsys location` 中 `provider [mock]` 计数 2；`gps provider [mock]` last location `22.319300,114.169400 mock`（hAcc 30.0），`network provider [mock]` 同坐标（hAcc 50.0）；
  - SIM1 `subId=8` 的 override：`sim_country_iso_override_string=hk, carrier_name_string=CMHK`；
  - 卡片状态：时区“已对齐”、定位权限“已授予”、GPS“模拟已启用”、SIM“已覆盖”、VPN 出口“节点名匹配（仍需验证）”，`Proxy → 🇭🇰香港01 官网:conyss.uk`（VPN 已连接）。
- 备注：该轮曾先触发“模拟 GPS 需特权服务”的陈旧显示，修复为快照变运行中时自动重查后，最终显示“模拟 GPS 已启用”。

**（2）目标国家切换：MO（约 18:26）**

- 操作：下拉由 HK 改为 `MO · 中国澳门`（同一 ENTER/DPAD 选择流程）→ 点应用。
- 结果：界面显示 `已对齐`（时区）、`已授予`、`模拟已启用`、`已覆盖`、`名称不匹配，可重试或手动选`（当时 `Proxy` 无可匹配澳门节点；符合预期）；命令回读：
  - `persist.sys.timezone=Asia/Macau`、`auto_time_zone=0`；`cmd locale get-app-locales …` → `[zh-MO]`；
  - `provider [mock]` 计数 2；SIM1 override `sim_country_iso_override_string=mo, carrier_name_string=CTM`；`当前：SIM1 MO · CTM`。
- 说明：该轮未单独打印 MO 的 last-location（先前 grep 坐标格式为 6 位小数导致无输出，不代表失败）；“模拟已启用”来自 mock provider 检测。MO 仅用于验证切换，之后切回 JP 复测。

**（3）日本一致性测试（约 18:35，最终发布候选包）**

- 操作：打开“解锁”页 → “目标国家”下拉（键盘 DPAD_DOWN ×16 + ENTER 选择索引 15 的 `JP · 日本`）→ 滚动点击“应用目标国家（同步设备与 VPN 出口）”。VPN 已连接（外部自动化曾改台湾节点；应用自动切到匹配节点）。
- 界面目标档案：`JP · 日本`；`时区 Asia/Tokyo · TikTok 应用语言 ja-JP · 参考坐标 东京（35.6762, 139.6503） · SIM 运营商 NTT docomo`。
- 同步报告（完整）：`目标：JP · 日本（Asia/Tokyo · ja-JP）`；`SIM SIM1 → JP · NTT docomo`；`时区 → Asia/Tokyo（已关闭自动时区，避免网络时间再次改回）`；`com.zhiliaoapp.musically 应用语言 → ja-JP`；`com.zhiliaoapp.musically 定位权限 → 已授予（精确 + 大致位置）`；`系统定位总开关 → 开`；`模拟 GPS → 35.6762, 139.6503（东京；gps + network 测试提供者；重启设备后需重新应用）`；设备指纹为真机 Build（unchanged）、系统语言可手动设为 ja-JP。
- 命令回读：
  - `persist.sys.timezone=Asia/Tokyo`、`auto_time_zone=0`、`cmd locale get-app-locales …` → `[ja-JP]`；
  - `cmd location is-location-enabled=true`、`provider [mock]` 计数 2；`gps provider [mock]` last location `35.676200,139.650300 mock`（hAcc 30.0）；`network provider [mock]` `35.676200,139.650300 mock`（hAcc 50.0）；
  - SIM1 override：`sim_country_iso_override_string=jp, carrier_name_string=NTT docomo`；界面 `当前：SIM1 JP · NTT docomo`；
  - 卡片：时区“已对齐”、定位权限“已授予”、GPS“模拟已启用”、SIM“已覆盖”、VPN 出口“节点名匹配（仍需验证）”，`当前：Proxy → 🇯🇵日本01-Netflix丨OpenAI`（从 TW 台湾节点切到日本节点）。
- **结论**：JP 目标国家各可自动同步维度（SIM、时区、TikTok 语言、定位权限、系统定位开关、gps+network 模拟坐标、VPN 出口节点名匹配）均成功；`Build` 硬件指纹未改、系统语言未自动改（手动项）。**实际出口 IP 是否为日本、TikTok 是否展示日本/附近视频仍未由本应用验证**（应用不探测出口 IP；TikTok 播放仍未端到端验证）。

**（4）二维码订阅导入（配置页）**

- 安装最终 APK 后进入“配置”页，`添加配置` 卡片显示：`新建空白配置`、`导入 YAML 文件`、`订阅 URL 导入`、**`扫码导入订阅（二维码）`**（bounds [340,797][740,850]）及说明文案。
- 点击按钮后前台变为 `io.github.moonlitpages.vergepocket/com.journeyapps.barcodescanner.CaptureActivity`，`dumpsys package` 中 `android.permission.CAMERA: granted=true`，界面可见扫码提示 `扫描订阅二维码`，相机预览已启动（logcat 有 Camera-JNI 输出；截图约 1.19 MB 未提交，避免包含现场画面）。
- **未完成项**：真实摄像头对准一张订阅二维码并解码（需要现场呈现真实二维码；未使用真实订阅做展示）。相册图片识别也未实现（路线图 P0）。解析逻辑由 6 项单测覆盖（纯 URL、clash:// 等）。扫码内容不写日志、不进入发布文件。

**（5）本轮发现并修复的问题（最终包均已复测）**

1. **TikTok 检测为空**：首次目标卡片显示“未检测到 TikTok”，实际已安装 `com.zhiliaoapp.musically`；根因是 Android 11+ 包可见性未声明。添加 `<queries>` 后检测到“跟随系统”并可授权/设语言（JP 测试验证 ja-JP 成功）。
2. **Shizuku shell 误报失败**：首轮应用 HK 时 SIM 已改但时区/语言/权限/GPS 报 `process hasn't exited`；根因 `ShizukuRemoteProcess.waitFor(timeout)` 内部探测 `exitValue()` 跨 Binder 异常类型不匹配，及 overridden `exitValue()`。先改为 shell 标记退出码，仍因 `waitFor(timeout)` 误报，最终改用 `waitForTimeout` 后全部步骤成功（HK 18:25 与 JP 18:35 复测）。最终报告不再包含该错误。
3. **模拟 GPS 状态未刷新**：快照由未运行转运行后卡片仍显示“需特权服务”；修复为 `applySnapshot` 在 running 转换时触发 `refreshConsistency`，并让 `detectMockGps` 用 `runBestEffort` 把 grep 无匹配当成 false。
4. **MO 节点无匹配**：软件正确提示“名称不匹配，可重试或手动选”，未擅自切换；JP 测试中从 TW 节点成功切到 JP 节点。

### 13.4 未验证 / 已知限制

- **TikTok 实际视频播放、“附近”推荐**：仍未端到端验证（登录账号、风控、IP 归属、TikTok 版本等不可控）；参见 ROADMAP P0。
- **出口 IP 真实国家**：节点名匹配 ≠ 实际出口；应用不查询出口 IP；JP 节点从 UI 显示已选中，但真实出口国家需用户自查（路线图 P0 计划可选探测）。
- **扫码**：真实相机解码订阅二维码、相册导入未在真机完成；仅解析器单测 + 扫码入口/权限/相机预览验证。
- **系统语言/地区与硬件指纹**：不自动改系统语言、不伪造 Build；需手动（见 TARGET_COUNTRY.md 第 5 节）。
- **模拟 GPS**：重启后失效；部分 ROM 可能不支持 `cmd location providers`（会显示失败原因并给手动坐标）。
- **停止代理 7890 残留**：未在本轮修复；与 v0.3.0 相同。
- **多时区国家**：每国仅一个默认时区/城市；无自定义坐标输入（路线图 P1）。
- **发布体积**：v0.4.0 76,669,777 字节（zxing 及相机资源约 +0.3 MB）；APK 仍只支持 arm64-v8a/armeabi-v7a/x86_64 的 libclash.so，x86 32 位不可用内核。
- 设备上的外部自动化可能改写 SIM/时区/目标国家或启动应用；发布验收以本文件记录的观察时刻为准。

### 13.5 收尾

- 发布：`main` 提交、tag `v0.4.0`、GitHub Release（APK + `SHA256SUMS` + `RELEASE_NOTES_v0.4.0.md`）；发布前检查 diff/敏感模式，确认仓库与 APK 不含真实订阅 URL、API Key、签名密钥。
- 验证后实际收尾（2027-01-01 约 19:40）：通过 shell 移除 `gps`/`network` 模拟提供者（`provider [mock]` 计数回到 0）、`appops set 2000 android:mock_location default`；恢复 `persist.sys.timezone=Asia/Shanghai`、`auto_time_zone=1`；强停 VergePocket 后 `appPid` 为空、`VPN CONNECTED` 无、`7890` 无监听；Gradle daemon 已停、`V:` 映射已移除，保留 `D:\dsh-gradle-home` 依赖缓存以便复现。清理了 39 个临时 UI 快照/扫码截图（扫码截图含相机现场画面，故只作为临时文件，未提交发布）。
- 清空 TikTok 应用语言覆盖未能在收尾时执行：外部自动化在此时已卸载 `com.zhiliaoapp.musically`（`pm` 报 `Unknown package … for userId 0`，此时用 `cmd locale` 也为同一提示）；同时 SIM1 覆盖被外部自动化再次改写为 `us`。本轮应用验证阶段数据（JP `ja-JP` 等）取自卸载前的实测输出；发布物本身不含任何手机状态。设备最终状态以收尾时再次核对为准，外部自动化仍可能继续改变 SIM/应用。

## 14. 2027-01-01 v0.4.1：P0 稳定性与验证

### 14.1 变更

- **7890 监听残留修复**（`engine/MihomoEngine.kt`）：阅读 `libmihomo-android v0.3.23` 与 mihomo v1.19.36 源码确认：`stopListener` → `handleStopListener` → `listener.Cleanup()` 只关闭 TUN listener；mihomo 的混合端口 `mixedListener` 只在 `isRunning=true` 的 `updateListeners()` 中通过 `ReCreateMixed(0)` 关闭。最终 `stopTun()`：`actionBlocking("startListener")`（2.5s）→ `actionBlocking("updateConfig", "{\"mixed-port\":0}")`（2.5s）→ `actionBlocking("stopListener")`（2.5s）→ `Clash.stopTun()`；每步独立 `runCatching`。`actionBlocking` 增加超时参数。停止后下次 `startSession` 重新写配置并 quickSetup 恢复 mixed-port。
- **模拟 GPS 重启自动恢复**：`SettingsStore.mockGpsCountry`（DataStore key `mock_gps_country`）；`applyTargetCountry` 成功后以实际 `detectMockGps()` 结果写入国家码；`removeMockGps` 清空；`RegionViewModel.maybeRestoreMockGps()` 在解锁页 ON_RESUME 或快照由未运行→运行、且提供者丢失时，只执行 `syncLocationAndGps(profile, snapshot)`（不改时区/SIM/TikTok 语言/权限），并用 `mockRestoreChecked` 防止同次进入重复尝试；失败/服务不可用可在下次重试；结果追加“已自动恢复模拟 GPS（目标 XX · 城市）”。
- **真实出口 IP 校验**：`core/ExitCountryProbe.kt`（经 localhost mixed-port 的 OkHttp 代理请求 `https://www.cloudflare.com/cdn-cgi/trace` → `https://ipinfo.io/json`，解析 IP/国家，`source` 字段）；`MainViewModel.probeExitCountry()`（读取当前配置 `mixed-port`，`ExitProbeState` 写入 `UiState`，VPN 停止清空结果）；`RegionScreen` 增加“出口 IP”行与“验证出口国家（经当前 VPN 出口）”按钮；仅点击触发，不写日志、不带订阅信息；4 项单测覆盖解析。
- **相册二维码与确认框**：`core/QrImageDecoder.kt`（ZXing 3.4.1 `RGBLuminanceSource` + `HybridBinarizer` + `MultiFormatReader`，TRY_HARDER，支持反色；3 项单测）；`ProfilesScreen` 新增“从相册选择二维码图片”（`GetContent("image/*")`，最长边 1600px 后读像素解码，IO 线程）与 `qrDraft` 确认对话框（仅显示来源主机、可选 QR name；按钮“取消/下载并导入”）；相机扫码与相册共用 `handleQrText`→`SubscriptionQr.parse`；点确认后调用原 `importFromUrl`。
- **CI/发布工作流**：`.github/workflows/android.yml`（push main/PR：checkout、Temurin 21、setup-android、SDK 36/Build-Tools 36.0.0/NDK 29.0.13113456/CMake 3.31.6、Gradle 8.14.3、`:app:testDebugUnitTest :app:assembleDebug`、上传测试报告）；`.github/workflows/release.yml`（release published 或 workflow_dispatch：读取 `KEYSTORE_BASE64`/`KEYSTORE_PASSWORD`/`KEY_PASSWORD`/`KEY_ALIAS`，写 `release.jks`/`keystore.properties`，`:app:testDebugUnitTest :app:assembleRelease`，重命名 APK、生成 SHA256SUMS、`gh release upload`）。本机未实际运行 Actions（需推送后验证；release 需配置 secrets（缺失时 warning 并跳过））。
- **版本**：versionCode 5→6，versionName 0.4.0→0.4.1。
- 文档/发布说明与校验值：`README.md`、本文件 7.6/14、`docs/ROADMAP.md`、`release/RELEASE_NOTES_v0.4.1.md`、`release/SHA256SUMS`。

### 14.2 自动化测试与构建

- 单测：**12 个套件 83 项，0 失败、0 错误、0 跳过**。新增：`ExitCountryProbeTest` 4（Cloudflare trace 解析、缺国家拒绝、ipinfo JSON 解析、无效响应拒绝）、`QrImageDecoderTest` 3（生成的 QR 像素解码、反色 QR 解码、空白/非法像素返回 null）；其余为 v0.4.0 既有 76 项。
- 构建：首次 `:app:testDebugUnitTest :app:assembleRelease` 成功（2 分 10 秒）；随后 7890 二次修复后增量重建成功（1 分 11 秒）；最终 APK 76,685,265 字节、SHA-256 `e85cdadb0c17e19f9098ff48770eff53237b35abe58842582e1fe36704f8284c`、versionCode 6/0.4.1；`apksigner` 证书与旧版相同。geodata 文件未改。
- 说明：第一次 7890 修复候选（APK 76,685,133 字节，仅 `stopListener`）在真机 10 次循环中停止后端口仍为 1 → 定位 `Cleanup()` 不关闭 mixedListener，改为 `updateConfig mixed-port=0` 后重建复测通过；该中间哈希不发布。

### 14.3 真机验证（Xiaomi 13 Ultra，Android 16 / HyperOS 3.0；测试机外部自动化仍活跃）

**（1）7890 监听残留（最终包）**

- 初始：VPN 已连接、7890 监听计数 1。
- 循环 10 次：点首页“停止代理” → 等 2.5 秒 → 检查 `dumpsys connectivity` 与 `ss -ltn`；再点“启动代理” → 等 4.5 秒检查。
- 结果：**10/10 次停止后 VPN=False、7890 计数 0；10/10 次启动后 VPN=True、7890 计数 ≥1**（每轮均 `start(vpn=True, port=1)`）。
- 依据：mihomo v1.19.36 `listener/listener.go` 中 `ReCreateMixed` 在地址不同（port 0 得到 `127.0.0.1:0`）时先 `mixedListener.Close()`、`mixedUDPLister.Close()` 再因 `portIsZero` 返回；`updateConfig {"mixed-port":0}` 经 `patchGeneral` 末尾 `updateListeners()` 触发。

**（2）真实出口 IP 校验**

- 状态：VPN 已连接；目标国家为 US（外部自动化已设置），`Proxy → 🇺🇸美国01- Netflix丨OpenAI`；点击“验证出口国家（经当前 VPN 出口）”。
- 约 12 秒后界面：“出口 IP 与目标一致；当前：23.247.137.197 · US · 来源 cloudflare”；消息提示出口 IP/国家。**出口实际位于美国**（Cloudflare 返回 US）。该 IP 为 VPN 出口公共地址，非订阅/账号信息；未写入仓库数据文件。

**（3）模拟 GPS 自动恢复**

- 前提：特权服务运行（启动后进程 `vergepocket_shizuku_server`，步骤 1 显示“运行中”、ADB 授权可用）；点击“应用目标国家”记录 US 目标。
- 同步结果：US 目标报告完整成功：`SIM SIM1 → US · AT&T`、`时区 → America/New_York（已关闭自动时区…）`、`com.ss.android.ugc.trill 应用语言 → en-US`、定位权限已授予、系统定位开、模拟 GPS 40.7128, -74.006（纽约；gps + network 测试提供者；重启后在特权服务可用时打开解锁页会自动恢复）；`gps provider [mock]` last location `40.712800,-74.006000 mock`（hAcc 30），`network provider [mock]` 同名坐标（hAcc 50）。
- 模拟重启丢失：adb `cmd location providers remove-test-provider gps/network` → “provider [mock]”计数 0。
- 切到首页再回解锁页（不重开应用进程）：约 9 秒后 `provider [mock]` 计数 **2**，`network provider [mock]` last location `40.712800,-74.006000 mock`；同步结果文本追加 **“已自动恢复模拟 GPS（目标 US · 纽约）”** 与 GPS 步骤。仅 GPS 恢复，未执行时区/SIM/语言步骤。

**（4）相册二维码导入（合成订阅，不涉及真实订阅）**

- 准备：本地临时 HTTP 服务 `127.0.0.1:18080` 提供合成 Clash YAML（`Synthetic-Node` ss 占位 + `PROXY` select + `MATCH,PROXY`）；`qrcode` 生成 `http://127.0.0.1:18080/sub` 二维码 PNG，adb push 到 `/sdcard/Pictures/vp_p0_qr.png` 并广播媒体扫描；`adb reverse tcp:18080 tcp:18080`。
- 配置页按钮“从相册选择二维码图片”打开系统照片选择器（`com.android.photopicker`）；选首张照片后返回应用，弹出确认框：
  `从二维码导入订阅？` / `将下载并校验订阅；来源主机：127.0.0.1` / `地址可能包含访问令牌，只保存在本机，不写入日志或发布文件。`
  点“下载并导入”：
  - 本地服务器日志 `127.0.0.1 - - [...] "GET /sub HTTP/1.1" 200 -`；
  - 配置列表新增「导入的配置 / 来自 127.0.0.1」；打开详情显示 `订阅`、`校验：通过，0 条提示`；
  - 原“当前”配置未被切换（仍为原 57 节点配置）。
- 备注：新配置名显示为“导入的配置”（应用清理空名默认），来源主机 127.0.0.1；测试配置保留在测试机；测试用二维码与本地 HTTP 服务已停止/删除设备图片（服务进程已 kill、adb reverse 已移除）。
- 纯解码由 3 项单测覆盖；**实体二维码用相机对准镜头解码仍未在真机完成**（相机入口/权限/预览在 v0.4.0 已检查）。

**（5）TikTok 视频流观察**

- 测试机 TikTok 包 `com.ss.android.ugc.trill`（支持列表内）。启动（monkey）后前台为 `com.ss.android.ugc.trill/com.ss.android.ugc.aweme.splash.SplashActivity`；等待 8 秒，UI 出现视频流控件：`aliceeee profile`、`Like video. 1,307 likes`、`Read or add comments. 25 comments`、`Share video. 10 shares`、`Sound: 原声 - aliceeee by aliceeee`、`Los Angeles Los Angeles`、底部 `Following / For You / Home / Friends / Profile`。
- 3 秒间隔两次截屏文件不同（1,548,411 vs 773,822 字节）；`dumpsys media_session` 存在 `uid=10281 packages=com.ss.android.ugc.trill`；可确认视频流已加载且画面在变化。
- **边界**：该客户端没有 Nearby/附近标签；不能证明“目标国家附近推荐”，也未确认账号地区/登录态；账号名与画面内容属于测试机现有 TikTok 数据，不写入仓库。P0 的“附近推荐”仍待验证；For You 视频流可打开已记录。

**（6）本轮发现/过程**

- 第一次 7890 候选只调用 stopListener → 10 次循环停止后端口仍为 1（0/10）；确认根因后改为 updateConfig mixed-port=0，最终包 10/10 通过。
- 测试机外部自动化反复干预：把目标切到 US/TW、修改系统时区/语言/SIM、启动/停止 VPN 与服务、替换 TikTok 包（由 musically 变 trill）；本轮在读取结果时如实记录实际状态；最终发布只依赖上述实测输出。
- 相册选择器为 Android 14+ `com.android.photopicker`；旧系统会走系统文档/图库选择器，未在本轮覆盖。

### 14.4 未验证 / 已知限制

- TikTok For You 视频流已见画面变化，但 **Nearby/附近推荐**（客户端无该标签）与账号地区归属仍未验证；TikTok 服务端风控不可控。
- 直接相机扫描实体二维码解码仍待验证；相册二维码路径已真机通过。
- 模拟 GPS 重启恢复仅在“特权服务可用且打开解锁页/服务转运行”时触发，不改其他维度；真实设备重启（无线调试/特权服务需要重新启动）未单独跑完整重启流程——用清空系统测试提供者模拟丢失验证了恢复逻辑。
- 出口 IP 校验依赖 Cloudflare trace 或 ipinfo（不可达时失败/回退）；仅在点击时联网；未做可配置查询端点/多源。
- GitHub Actions 工作流已写入但本机未运行；release workflow 需要仓库 secrets（`KEYSTORE_BASE64` 等）才能签名；若 secrets 缺失会给出 warning 并跳过签名构建/上传。
- 其余同 v0.4.0：系统语言/地区与硬件 Build 指纹手动/保持真机；多时区国家单一时区/城市；VT/NRf 覆盖受 OEM 限制；CI 构建的 Debug APK 未在本机打包。

### 14.5 收尾

- 发布后：强停应用/VPN 并核对无 7890；移除测试模拟 GPS、恢复系统时区/自动时区、停止 TikTok；清理 `adb reverse`/推送的二维码图片与本地临时 HTTP 服务；清理 `.tmp` 快照；停 Gradle daemon、移除 `V:` 映射；保留 `dist/` 发布 APK 与 `D:\dsh-gradle-home` 缓存。测试配置“来自 127.0.0.1”是否保留以设备为准（未影响发布物）。
- 后续：P1（v0.5.x）自检面板/Onboarding/自定义档案/系统语言与重启/多语言；P2（v0.6+）诊断/订阅增强/可选设备指纹实验/OEM 矩阵，见 `docs/ROADMAP.md`。

## 15. 2027-01-01 v0.5.0：P1 首批（自检汇总、首次引导、手动入口）

### 15.1 变更

- **一致性自检汇总与重新检查**（`RegionScreen.kt`）：目标国家卡片现有 7 个布尔对齐项（时区、TikTok 应用语言、定位权限、模拟 GPS、SIM 覆盖、VPN 出口节点名匹配、真实出口 IP 国家）汇总为“自检：X / 7 项已对齐”（7/7 用 primary 色、否则 tertiary 色），旁边“重新检查”按钮调用 `vm.refreshConsistency()` + `mainVm.refreshGroups()`，只读刷新不改设置。卡片新增 `onRecheck` 参数。
- **首次设置引导**（`SettingsStore.kt`、`MainViewModel.kt`、`HomeScreen.kt`）：`onboardingDone`（DataStore key `onboarding_done`）默认 false；首页在未关闭时显示“首次设置向导”卡片：4 步说明、按钮“导入订阅”（→ profiles）、“打开解锁”（→ region）、“不再显示”（`MainViewModel.dismissOnboarding()` 写 DataStore）。重启应用后仍隐藏。
- **手动项快捷入口**（`RegionScreen.kt`）：目标国家卡片底部新增“系统语言设置”（`Settings.ACTION_LOCALE_SETTINGS`，失败回退 `ACTION_SETTINGS`）与“TikTok 应用信息”（`ACTION_APPLICATION_DETAILS_SETTINGS` + `package:` URI，取 `consistency.tiktokApps.first()`），并提示可强停/授予定位/清除缓存（清数据会丢本地草稿/登录态）；`openAppDetails` 包裹 `runCatching`。
- **版本**：versionCode 6→7、versionName 0.4.1→0.5.0；无新增权限/依赖；README、ACC 7.7/15、`release/RELEASE_NOTES_v0.5.0.md`、`release/SHA256SUMS` 更新。

### 15.2 自动化测试与构建

- 单测 12 套件 **83 项，0 失败/错误/跳过**（沿用 v0.4.1 的 83 项；本批无新纯逻辑测试）。
- 构建 `:app:testDebugUnitTest :app:assembleRelease` 成功（2 分 1 秒）；APK 76,691,753 字节，SHA-256 `f1d09bc490b5967e5b1c92f1bd400dd6c9a49771f2f8272aaa52226421550376`；`apksigner` 证书仍为 `1BF32F0E…`；`aapt2` versionCode 7 / versionName 0.5.0。最终 APK 在 `dist/clash-vergepocket-for-android-0.5.0-release.apk`。

### 15.3 真机验证（Xiaomi 13 Ultra，Android 16 / HyperOS 3.0；最终包 versionCode 7）

- **首次引导**：首页可见“首次设置向导”“按 4 步完成最小配置…”“导入订阅”“打开解锁”“不再显示”；点“导入订阅”后前台出现配置页 header（配置/添加配置）；回首页点“不再显示”后卡片消失；`am force-stop io.github.moonlitpages.vergepocket` 再启动，卡片仍不显示（持久化生效）。
- **自检汇总**：解锁页目标国家卡片显示 `自检：2 / 7 项已对齐` 与“重新检查”按钮；当时外部自动化未授予 `com.ss.android.ugc.trill` 位置权限（卡片显示“无精确、无大致”）、模拟 GPS 未启用/服务未运行等，计数与逐项状态一致（没有虚报全部对齐）。
- **手动入口**：点“系统语言设置”后 `mCurrentFocus` 为 `com.android.settings/.Settings$LocalePickerActivity`；返回后点“TikTok 应用信息”，`mCurrentFocus` 为 `com.android.settings/.SubSettings`（应用详情页）。
- 说明：本轮仅验证首次引导显示/跳转/持久隐藏、自检计数/按钮、两个手动入口；未验证“7/7 全对齐”呈现（受外部自动化与服务状态影响）。`重新检查` 按钮存在并已绑定刷新逻辑，未单独取证其点击结果。
- 外部自动化仍持续改动测试机（目标国家、SIM、时区/语言、TikTok 包与权限、服务/VPN 状态）；本批结论取自上列实测时刻。

### 15.4 未完成 / 后续

- P1 其余项：自定义目标国家档案（多时区/城市/运营商/别名）、系统语言/地区自动化与重启后系统覆盖恢复、TikTok 缓存清理引导（现仅打开应用信息页 + 提示）、远程 provider/订阅健壮性、中英日多语言；P2（诊断、订阅增强、可选设备指纹实验、OEM 矩阵等）待后续版本，见 `docs/ROADMAP.md`。
- 实物相机二维码解码、TikTok “附近”推荐（无 Nearby 标签）、GitHub Actions CI 完整构建结果（正在运行；release workflow dispatch 已成功验证无 secrets 路径）仍按前文边界处理。

### 15.5 收尾

- 发布 v0.5.0 后：强停应用/VPN、移除模拟 GPS（若活动）、恢复系统时区/自动时区与语言（若为本轮测试改动）、清理 adb reverse/推送二维码图/本地 HTTP 服务、清理 `.tmp` 快照；停 Gradle daemon、移除 `V:`，保留 `D:\dsh-gradle-home` 缓存；测试机上“来自 127.0.0.1”的合成配置按设备现状保留/删除。
- 发布与校验：提交、tag `v0.5.0`、GitHub Release（APK + SHA256SUMS + `RELEASE_NOTES_v0.5.0.md`）；发布前扫描无真实订阅/密钥信息。

## 16. 2027-01-01 v0.5.1：P1 自定义目标国家档案

### 16.1 变更

- `TargetCountryProfile` 加 `@Serializable`；`TargetCountryProfiles` 新增 `CUSTOM_KEY="CUSTOM"`、`encode/decodeCustom/validateCustom`：规范化两位大写国家码、`ZoneId` 验证时区、BCP-47 风格语言标签验证、有限经纬度范围校验；空白名称/城市回退国家码；空运营商回退 null；把显示名与国家码加入 `nodeAliases` 并去重。新增 `CountryNodeMatcher.matches(node, profile)`（自定义档案按自身别名/国旗匹配）；`CountryExitPlanner.plan(..., profile)` 重载；原 countryCode 版本保留。
- `SettingsStore`：新增 `customTargetProfile`（DataStore key `custom_target_profile`，存 JSON）与 `setCustomTargetProfile()`。
- `RegionViewModel`：设置收集改为 `(targetCountry, customTargetProfile)` 映射，`CUSTOM` 时解码 JSON 为当前目标档案；`selectTargetCountry("CUSTOM")`、`saveCustomProfile(raw)`（校验失败 post 提示；成功保存 JSON 并设目标 `CUSTOM`）；应用目标后 `mockGpsCountry` 在自定义目标时存 `CUSTOM`（自动恢复时解码当前自定义档案）；`maybeRestoreMockGps` 支持自定义。
- `MainViewModel.applyTargetCountryExit(profile: TargetCountryProfile)` 改用档案做节点匹配/出口规划（自定义国家码不再因 `forCode` 缺失而失败）；`RegionScreen` 对应回调改为传档案。
- `RegionScreen.CustomTargetDialog`：`AlertDialog` + `verticalScroll` 字段（国家码、名称、时区、城市、语言、纬度、经度、运营商、别名）+ `heightIn(max=230.dp)`；打开时 `LaunchedEffect` 延迟 `clearFocus` 并尝试 `InputMethodManager.hideSoftInputFromWindow`；输入数字校验、`validateCustom` 校验，失败在对话框内提示，成功 `saveCustomProfile` 并关闭。
- `RegionScreen` 下拉末尾新增 `CUSTOM · 自定义目标国家`；选择自定义打开对话框；当前为自定义时下拉显示 `自定义 · 名称（CODE）`；`exitMatches` 使用自定义档案 matcher。
- 版本 versionCode 7→8、versionName 0.5.0→0.5.1；README、ACC 7.8/16、ROADMAP、`release/RELEASE_NOTES_v0.5.1.md`、`release/SHA256SUMS` 更新。

### 16.2 自动化测试与构建

- 单测 12 套件 **86 项，0 失败/错误/跳过**；`TargetCountryProfilesTest` 新增 3 项：
  - `customProfileValidationNormalizesAndAddsAliases`：代码/名称/时区/城市/语言 trim、大写、空运营商为 null、别名包含自定义别名+显示名+国家码；
  - `customProfileRejectsInvalidValues`：代码 1 位或含数字、无效时区、非法 locale、纬度 91、经度 -181、NaN 均返回 null；
  - `customProfileRoundTripsThroughJsonAndMatchesNodes`：`encode`→`decodeCustom` 相等、非法 JSON 为 null、国旗/`XK01` 匹配、自定义档案驱动 `CountryExitPlanner` 出口计划。
- 构建最终成功；APK **76,708,277 字节**、SHA-256 `347158bae95f93beed9e3aa50f82dd5d6023c092eef49918aacc92ab4d317b6c`；`apksigner` 证书与旧版一致；`aapt2` versionCode 8 / versionName 0.5.1。中间候选哈希（d97e…/ef49…/4619…）不发布；最终为 347158…。
- 构建说明：首次 v0.5.1 构建 2 分 26 秒成功；随后为修复对话框键盘遮挡多次增量重建（1 分 15–23 秒）。

### 16.3 真机验证（Xiaomi 13 Ultra / Android 16 / HyperOS 3.0）

- 安装最终 versionCode 8 成功；应用数据保留自定义档案（之前保存的 US 自定义）。进入解锁页顶部，打开目标国家下拉（键盘导航 29 次+ENTER 选择 `CUSTOM`），弹出“自定义目标国家档案”，字段预填 US 档案（US / 美国 / America/New_York / 纽约 / en-US / 40.7128 / -74.006 / 别名列表）。
- **键盘遮挡问题**：初始 430dp 高度时，AlertDialog 自动聚焦首字段弹出 IME，按钮 y≈1526–1579 被键盘覆盖；`input tap` 落在键盘上，甚至将代码字段误改为“多U”触发校验失败（错误文本在滚动区底部不可见）。尝试 `clearFocus`/`InputMethodManager.hide` 后 `mInputShown` 仍为 true；最终将滚动区 `heightIn(max=230.dp)`，对话框变短，按钮位于 y≈1164–1217（键盘上方）。在 `mInputShown=true` 时点击保存成功：对话框关闭，目标行显示 `自定义 · 美国（US）`；`am force-stop` 重启后仍显示 `自定义 · 美国（US）`（JSON 持久化）。
- **未在本轮逐项实测**：自定义国家码/经纬度/时区等非内置值点击“应用目标国家”后的系统同步（SIM CarrierConfig、时区、TikTok 语言、模拟 GPS 坐标、出口节点匹配）——逻辑由 `validateCustom`/matcher/planner 单测与共用同步代码覆盖，但真机仅验证了自定义档案的创建/保存/持久化与预填 US 档案。实体相机扫码与“附近”推荐边界同前。
- 测试机外部自动化仍活跃：本轮曾重置目标为 US 等；结果取自上述实测时刻。

### 16.4 未验证 / 已知限制

- 自定义国家码不验证真实 ISO 归属；SIM CarrierConfig/OEM 支持差异仍存；自定义节点别名仍只是名称匹配，不证明真实出口；自定义档案不会自动修改系统，需再点“应用目标国家”；系统语言仍手动；i18n/系统语言自动化/provider 健壮性与 P2 待做。
- 对话框自动弹出 IME 仍存在（`mInputShown` 在打开后为 true），但按钮已移到键盘上方可点；用户滚动字段列表填写其余字段即可。

### 16.5 收尾

- 发布 v0.5.1：提交、tag `v0.5.1`、GitHub Release（APK+SHA256SUMS+notes）；CI 触发（Android CI 与 release workflow）。
- 验证后：强停应用/VPN、移除模拟 GPS 提供者、恢复系统时区/自动时区、清理临时快照/adb reverse/本地测试文件；停 Gradle daemon、移除 `V:`；保留 `D:\dsh-gradle-home` 缓存与 `dist/` APK。

## 17. 2027-01-01 v0.6.0：P1 订阅重试/重启完整恢复与 P2 订阅摘要/只读诊断

### 17.1 变更

- `RegionViewModel.maybeRestoreMockGps()`：检测到 `mockGpsCountry` 已保存、特权服务运行且 `gps`/`network` 测试提供者丢失时，改为调用 `runTargetSync(profile)` 重新应用完整目标国家系统同步（SIM 覆盖、时区、TikTok 应用语言、定位权限与模拟 GPS）；结果前缀为“已自动恢复目标国家系统同步（目标 CODE · 名称）”。修复两处缺陷：① 外层与 `runTargetSync()` 各自调用 `OperationState.begin()` 导致自冲突（现已移除外层占用）；② `ensureBridge()` 失败时仅重置标记却不再触发，现在 `applySnapshot()` 在服务运行且桥接就绪时（`ensureBridge()==null`）对未检查状态发起恢复，失败在后续轮询重试。`mockRestoreInFlight` 防并发；`runTargetSync()` 报告忙碌时保持未检查以重试。移除模拟 GPS 后（`mockGpsCountry=""`）不恢复；服务未运行需用户先启动。
- `MainViewModel.downloadSubscription()`：对 HTTP 429、5xx 与 IOException 重试一次；4xx（除 429）立即失败；错误仅带状态码/固定中文提示，不包含 URL/token；超过约 1 MB 上限仍立即失败。`SubscriptionDownload(yaml, info)` 返回订阅头解析结果。
- `core/SubscriptionInfo.kt`：`@Serializable SubscriptionUserInfo(upload, download, total, expire, updatedAt)` 与 `SubscriptionInfoFormat.parse/summary/bytes`；解析 `subscription-userinfo`（`upload/download/total/expire`，bytes/epoch 秒），`total/expire` 为 0 或无效时归一化为 null，全无有效字段返回 null。
- `ProfileMeta.subscription` 加入模型；`ConfigRepository.create(..., subscription)`、`writeYaml(..., subscription)` 保存/刷新流量与到期数字（未传时保留旧值）；`MainViewModel` 在订阅导入与“更新订阅内容”时传入响应头解析值；`ProfilesScreen.ProfileCard` 在非空时显示已用/总量/剩余/到期摘要。仅保存数字，不含 URL/token；无定时刷新。
- `SettingsScreen` 新增“诊断信息（只读）”卡与“复制诊断信息”（`LocalClipboardManager`）：版本、内核、Android/Build、目标国家、模拟 GPS 期望、首次设置向导状态、当前配置名称/来源、订阅流量/到期；不含订阅 URL、API Key、节点地址与登录信息。
- `RegionScreen` 模拟 GPS 说明更新为重启后重新应用完整目标国家系统同步。
- 版本 versionCode 8→9、versionName 0.5.1→0.6.0；README、ACC 7.8/7.9/17、ROADMAP、`release/RELEASE_NOTES_v0.6.0.md`、`release/SHA256SUMS` 更新。

### 17.2 自动化测试与构建

- 单测 **13 套件 90 项，0 失败/错误/跳过**；新增：
  - `SubscriptionInfoTest` 3 项：有效头的数值解析与摘要格式、空/全无效/零值返回 null、无字段对象摘要回退“未提供或未更新”；
  - `ConfigRepositoryTest.subscriptionUsageIsPersistedAndKeptOnLaterWrites`：带订阅信息创建 → 重新加载一致 → 普通 `writeYaml` 保留旧值 → 订阅刷新写入新值。
- 最终 `:app:testDebugUnitTest :app:assembleRelease` **BUILD SUCCESSFUL**（最终增量 1 分 17 秒；早期失败过一次 `SubscriptionInfoTest` 的零值归一化，修复后通过）。最终 APK **76,713,561 字节**、SHA-256 `359a024a931f4676f9daab17be4e4bae4d4010c8824cf66bdb790365f61193a1`；`apksigner` 证书不变；`aapt2` versionCode 9 / versionName 0.6.0。中间候选哈希（b213…/ae5a…）不发布；最终为 359a…。
- 未新增 OkHttp MockWebServer 重试测试（仓库测试依赖未增）；下载重试由代码路径与编译保证，未做在线故障注入。

### 17.3 真机验证（Xiaomi 13 Ultra / Android 16 / HyperOS 3.0）

- 安装最终 versionCode 9 成功。**诊断信息卡**：设置页文本显示 `Clash Vergepocket for Android 0.6.0`、内核 `mihomo v1.19.36 · libmihomo-android v0.3.23`、Android 16（SDK 36）· Xiaomi 2304FPN6DC、Build `Xiaomi/ishtar/ishtar:16/BP2A.250605.031.A3/OS3.0.308.0.WMACNXM:user/release-keys`、目标国家 `自定义`、模拟 GPS 期望 `US`、首次设置向导已关闭 `true`、当前配置 `导入的配置（对话）`、订阅流量/到期 `未提供或未更新`；有“复制诊断信息”按钮与“不含订阅 URL、API Key、节点地址与登录信息”说明。外部自动化曾改变目标国家/服务状态，上述取自实测时刻。
- **重启后完整恢复**：adb 移除 `gps`/`network` 测试提供者（计数 0）；设 `Asia/Shanghai`、`auto_time_zone=1`；`cmd locale set-app-locales com.ss.android.ugc.trill --locales ''`（[]）。覆盖安装 v0.6.0 并启动、进入解锁页；内嵌特权服务起初“未运行”，点“启动特权服务（使用无线调试）”后显示运行中、UID 2000 · adb。随后同步结果显示：
  - **已自动恢复目标国家系统同步（目标 US · 美国）**
  - `目标：US · 美国（America/New_York · en-US）`
  - `SIM SIM1 → US · AT&T`
  - `时区 → America/New_York（已关闭自动时区，避免网络时间再次改回）`
  - `com.ss.android.ugc.trill 应用语言 → en-US`
  - `com.ss.android.ugc.trill 定位权限 → 已授予（精确 + 大致位置）`
  - `系统定位总开关 → 开`
  - `模拟 GPS → 40.7128, -74.006（纽约；gps + network 测试提供者；重启后在特权服务可用时打开解锁页会自动恢复）`
- **ADB 复核**：`persist.sys.timezone=America/New_York`、`settings get global auto_time_zone=0`、`cmd locale get-app-locales com.ss.android.ugc.trill` 为 `Locales … for user 0 are [en-US]`、`dumpsys location` 含 `gps provider [mock]` 与 `network provider [mock]`（此前计数 0）。解锁页自检显示 5/7 项已对齐；TikTok 语言行在恢复完成后短时仍显示“待同步（应用级）”，但系统实际 locale 已为 en-US，属界面刷新/读取时点差异。
- 真机调试中先看到同步结果“自动恢复目标国家系统同步失败 … 另一个区域配置操作正在进行，请稍候重试”，定位为 `maybeRestoreMockGps()` 外层与 `runTargetSync()` 重复 `OperationState.begin()`；移除外层占用并重建后复测成功。另修复了桥接失败后不重试的缺陷（服务“未运行”时不会恢复，需用户启动服务）。
- 本轮未在真机导入带 `subscription-userinfo` 的在线订阅，流量/到期卡片的真实显示未实机复测；订阅重试未做真机断网/429 注入。

### 17.4 未验证 / 已知限制

- 自动恢复以 `mockGpsCountry` 非空且测试提供者丢失为触发条件，需要用户打开解锁页并让特权服务运行；不会开机自动启动服务。系统语言/地区自动化、重启后系统语言恢复未做；现有系统语言入口仍手动。
- 订阅流量/到期仅来自响应头且只存数字；无定时刷新、无到期提醒、无二维码分享/导出提示；真实订阅头存在格式差异（本项目按常见 `upload=…; download=…; total=…; expire=…` 解析，未知键忽略）。
- 诊断卡为只读快照，不含 TikTok 命中规则、当前策略组/节点延迟、连接历史，也无开关/上传；默认不伪造硬件指纹。
- 中英日多语言、可选设备指纹实验、多 OEM 矩阵、`RegionViewModel` 拆分仍待做；TikTok“附近”推荐、实体相机二维码解码、自定义非内置值逐项真机同步等既有边界仍保留。

### 17.5 收尾

- 发布 v0.6.0：提交、tag `v0.6.0`、GitHub Release（APK + SHA256SUMS + `RELEASE_NOTES_v0.6.0.md`）；发布前扫描无真实订阅 URL/API Key/token；CI 与 release workflow 需核对。
- 验证后：强停应用/VPN、移除模拟 GPS 提供者、恢复系统时区 `Asia/Shanghai`/自动时区开、清空 TikTok 应用 locale；清理 `.tmp` 快照与 `V:`；停 Gradle daemon；保留 `D:\dsh-gradle-home` 缓存与 `dist/` APK。

## 18. 2027-01-02 v0.7.0：P1 系统语言/地区自动切换、一键恢复与重启恢复

### 18.1 变更

- `AppSettings` 新增 `syncSystemLocale: Boolean = false`（DataStore `sync_system_locale`，默认关闭以免静默改变整机语言）与 `previousSystemLocales: String = ""`（`previous_system_locales`，首次实际切换前由 helper 返回的完整 before 列表；恢复后清空）；`SettingsStore` 新增 `setSyncSystemLocale(enabled)`、`setPreviousSystemLocales(tags)`（空串时 `remove`）。
- `RegionUiState` 新增 `syncSystemLocale`、`previousSystemLocales`；`RegionViewModel` 的设置收集改为 `RegionSettingsView(targetCountry, customTargetProfile, syncSystemLocale, previousSystemLocales)` 并 `distinctUntilChanged()`，修复 MainViewModel 只在启动时读一次设置导致开关/恢复按钮不即时刷新的问题。
- `RegionViewModel`：新增 `setSyncSystemLocale(enabled)`（写入 DataStore 并提示整机影响/去留）；新增 `restoreSystemLocale()`（需服务运行且桥接就绪；调用 `SystemLocaleSync.apply(previous)`，成功后清空 `previousSystemLocales`，报告“已恢复原系统语言/地区 → zh-CN（自动切换开关保持不变）”；失败保留保存值）；`runTargetSync()` 在 `syncTimezone()` 之后调用 `syncSystemLocale(profile)`，开启时调用 helper，实际改变且尚无保存值时保存 `before`，报告“系统语言/地区 → en-US（原值 zh-CN；可用‘恢复原系统语言’还原）”；关闭时报告“未启用自动切换（当前 zh-CN…）”；异常被捕获为“系统语言/地区切换失败：…”，不中断后续步骤。`maybeRestoreMockGps()` 调用的完整 `runTargetSync()` 因而自动包含系统语言。
- 新增 `region/SystemLocaleSync.kt`：从 `assets/system-locale.dex` 读取字节并 Base64 编码，特权 shell（`PrivilegedShell.run`）执行 `mkdir -p /data/local/tmp/dalvik-cache; printf '%s' '<b64>' | base64 -d > /data/local/tmp/vergepocket-system-locale.dex`，再 `ANDROID_DATA=/data/local/tmp app_process -Djava.class.path=<dex> /system/bin VergePocketLocale '<tags>'`，最后 `cat /data/local/tmp/vergepocket-locale.out`；严格校验 tags 字符集，结果必须 `after` 等于目标。新增纯 Kotlin `region/SystemLocaleResult.kt` 解析 `before=`/`after=`/`error=`/`cause=`。
- 新增 `tools/system-locale/VergePocketLocale.java`（编译产物 `app/src/main/assets/system-locale.dex`）：反射 `ActivityManager.getService()` → `getConfiguration()` → `Configuration.setLocales(LocaleList.forLanguageTags(tags))` → `updatePersistentConfiguration(conf)`（等价 AOSP `LocaleManager.setSystemLocales` 的实现）；从 `getConfiguration()` 回读 before/after 写入 `/data/local/tmp/vergepocket-locale.out`；异常捕获后写 `error=`/`cause=` 链并正常退出。
- `RegionScreen`：在“应用目标国家”按钮下新增“同时切换系统语言/地区”开关（`Switch`，`checked = region.syncSystemLocale`，`onCheckedChange = vm.setSyncSystemLocale`，`enabled = !syncingTarget`）与说明；当 `region.previousSystemLocales` 非空时显示“恢复原系统语言/地区（<tags>）”按钮；新增“系统语言/地区”当前/目标行；开启开关时自检加入该项（共 8 项），关闭时不计入（共 7 项）；同步/说明/手动提示文案更新。
- 版本 versionCode 9→10、versionName 0.6.0→0.7.0；README、ACC 7.9/7.10/18、ROADMAP、TARGET_COUNTRY、`release/RELEASE_NOTES_v0.7.0.md`、`release/SHA256SUMS` 更新。

### 18.2 自动化测试与构建

- 单测 **14 套件 93 项，0 失败 / 0 错误 / 0 跳过**；新增 `SystemLocaleResultTest` 3 项：before/after 成功解析（含 `applied("en-US")` 与 `applied("ja-JP")` 区分）；error+cause 链解析；空/部分输出不 ok。
- 最终 `:app:testDebugUnitTest :app:assembleRelease` **BUILD SUCCESSFUL**（首次 2 分 23 秒；修复设置即时刷新后增量 2 分 33 秒）。最终 APK **76,726,055 字节**、SHA-256 `bfdb997fb9d31500385b9b12df6c04d371accd7c53db4781a641b69a22fc1f40`；`apksigner` 证书不变；`aapt2` versionCode 10 / versionName 0.7.0。
- APK 内 `assets/system-locale.dex` 2,704 字节（SHA-256 `d99e1a70a5f0cfdbed7dad08b76060af06c3f4359f35595905750035e93dac48`）与源码编译产物一致；`assets/geodata/country.mmdb` 7,671,268、`geoip.dat` 16,876,236、`geosite.dat` 4,410,457 字节未变（公开 MetaCubeX 数据）。

### 18.3 真机验证（Xiaomi 13 Ultra / Android 16 / HyperOS 3.0）

- **系统命令调研**：重启后系统语言实验：`cmd locale help` 在 Android 16 仅提供 `set-app-locales`/`get-app-locales`/`set-app-localeconfig`/`get-app-localeconfig`，无 `set-system-locales`（执行返回 `Unknown command`）；`settings put system system_locales en-US` 后 `cmd activity get-config` 仍为 `zh-rCN`，重启后 `system_locales` 又回到 `zh-CN`（被 `persist.sys.locale=zh-CN` 覆盖）；adb shell `setprop persist.sys.locale en-US` 报 `Failed to set property`（shell 无权限）。
- **helper 方案验证**：shell UID 2000 具有 `android.permission.CHANGE_CONFIGURATION`（`dumpsys package com.android.shell` 确认）。直接 `app_process` 运行临时 dex 时遇到：不带 `ANDROID_DATA` 会 `Error changing dalvik-cache ownership : Permission denied`；`-Xint` 在 Android 16 报 `-Xusejit:true and -Xint cannot be specified together`；最终 `ANDROID_DATA=/data/local/tmp app_process -Djava.class.path=...`（无 `-Xint`）成功。最终 helper 实测 `before=zh-CN` → `after=en-US`，`settings get system system_locales=en-US`、`cmd activity get-config` 立即 `en-rUS`；再切回 `before=en-US` → `after=zh-CN`，配置 `zh-rCN`，无需重启。
- **App 内验证**：安装 v0.7.0（versionCode 10）成功。设备重启后停在图案锁屏（提示“手机重启后，第一次需要输入密码”），`adb install` 曾报 `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`；用户解锁后安装成功。由于锁屏再次出现，为完成自动化 UI 操作临时 `locksettings set-disabled true`，收尾恢复 `false`（未清除图案/密码）。
  - 初始开关默认关闭；打开后界面立即勾选、提示“已开启系统语言/地区自动切换…”。首版发现开关虽已写入 DataStore、提示已出现，但界面仍显示未勾选、恢复按钮不出现（`MainViewModel.settings` 启动后不再收集）；随后改为 `RegionViewModel` 持续收集并重建，最终版确认开关即时刷新、自检分母由 7 变 8。
  - 点“应用目标国家”（目标 US，开关开启）：报告出现 **“系统语言/地区 → en-US（原值 zh-CN；可用‘恢复原系统语言’还原）”**；系统 `system_locales=en-US`、配置 `en-rUS`、时区 `America/New_York`、`auto_time_zone=0`、TikTok locale `[en-US]`；自检 `6 / 8`；卡片出现“恢复原系统语言/地区（zh-CN）”。
  - 点恢复按钮：系统立即回 `zh-CN`（配置 `zh-rCN`），TikTok locale 仍 `[en-US]`，报告“已恢复原系统语言/地区 → zh-CN（自动切换开关保持不变）”，恢复按钮消失；之后再次打开开关（测试时曾关闭后再开启/最终收尾关闭）即时刷新正常。
  - **模拟重启后自动恢复**：adb 移除 `gps`/`network` 测试提供者、时区设回 `Asia/Shanghai` + `auto_time_zone=1`、清空 TikTok locale、关闭开关后重新开启（保留已保存原值的行为另测），`am force-stop` 应用并重开、进解锁页（此时服务未运行）；点“启动特权服务（使用无线调试）”后出现报告 **“已自动恢复目标国家系统同步（目标 US · 美国）”**，逐项含 **“系统语言/地区 → en-US（原值 zh-CN；可用‘恢复原系统语言’还原）”**、时区、SIM、TikTok 语言/权限、定位总开关与 GPS。ADB 复核 `system_locales=en-US`、配置 `en-rUS`、时区 `America/New_York`、`auto_time_zone=0`、TikTok locale `[en-US]`；`dumpsys location` 含 `gps provider [mock]` 与 `network provider [mock]`；自检 `7 / 8`。
  - 验证后收尾：点恢复按钮回到 `zh-CN` 并清空保存值，关闭开关（显示未勾选与提示），强停应用、移除 mock 提供者、时区恢复 `Asia/Shanghai`+`auto_time_zone=1`、清空 TikTok locale；`locksettings set-disabled false`、`svc power stayon false`、`screen_off_timeout` 设 60000；`/data/local/tmp` 下 helper 测试文件清理。

### 18.4 未验证 / 已知限制

- 系统语言切换在 Android 16 / HyperOS 3.0 真机验证；Android 13 以下或其它 OEM 的 `ActivityManager.updatePersistentConfiguration`、`app_process`、dalvik-cache 可写性未验证；失败时应用给出原因，可手动在系统设置改语言。helper 需要特权服务运行且 shell 可写 `/data/local/tmp`；不自动启动服务。
- 切换把系统 LocaleList 替换为单一 `profile.locale`；原多语言列表的 `before` 会完整保存/回写，但“多语言列表顺序细节”未在本轮构造实测。
- 关闭开关不会自动恢复系统语言；用户需点“恢复原系统语言/地区”或手动改回。若用户先关闭开关再重启自动恢复，其他信号仍按 mockGpsCountry 恢复，但系统语言保持关闭状态不动。
- 中英日多语言 UI（当前界面仍为简体中文文案，切换系统语言后本应用界面仍是中文）、远程 provider 可达性/嵌套策略组、设备指纹实验、多 OEM 矩阵仍待做；既有 TikTok 附近推荐、实体相机二维码、自定义非内置值逐项系统同步边界仍保留。
- 设置页诊断卡仍不展示系统语言自动切换开关/原值（只显示目标国家与 mock GPS 期望等 v0.6.0 字段）。

### 18.5 收尾

- 发布 v0.7.0：提交、tag `v0.7.0`、GitHub Release（APK + SHA256SUMS + `RELEASE_NOTES_v0.7.0.md`）；发布前扫描无真实订阅 URL/API Key/token；CI 与 release workflow 需核对。
- 收尾后：测试机恢复原语言/时区/TikTok locale 与锁屏（`locksettings set-disabled false`）、强停应用/VPN、移除模拟 GPS；清理 `.tmp` 快照与 `V:`；停 Gradle daemon；保留 `D:\dsh-gradle-home` 缓存与 `dist/` APK；仓库 clean。

## 19. 2027-01-02 v0.8.0：对话非英语提示词增强/英译与普通文本回复兜底

### 19.1 变更

- 新增 `core/ChatPromptEnhancer.kt`：`needsEnglish(input)` 判断输入是否含非 ASCII 字母（中文/日文/韩文/俄文/带音标拉丁等）；`SYSTEM_PROMPT` 指示模型把用户请求改写为清晰、自包含的英文提示词，保留全部要求/数量/名称/域名/策略组/节点/顺序/限制，保留 YAML 键/专有名称，不臆造内容，优先 ASCII 标点便于复制/ADB 输入，无 Markdown 围栏/前言，只输出改写提示词本身；`buildMessages(input)` 生成 system+user 两条 `ApiMessage`；`normalize(raw)` 去掉包裹代码围栏/语言标签与常见 “English prompt:” 前缀。
- `OpenAiClient.kt`：抽取私有 `requestContent(...)`；新增 `completeText(baseUrl, model, apiKey, messages)`，与 `chat()` 使用同一 `/chat/completions` 端点与鉴权/限长/错误脱敏，但**不发送 `response_format`**、不做 JSON 模式的 400/422 回退；`chat()` 原 JSON 模式与 400/422 回退保持不变。
- `ui/UiState.kt` `OpenedProfile` 新增 `chatEnhancing: Boolean = false`、`enhancedPrompt: String? = null`。
- `ui/MainViewModel.kt`：`sendChat()` 在 `chatEnhancing` 时也拒绝并发；`clearChat()` 同样等待增强结束；新增 `enhanceChatPrompt(rawText)`（校验 API key/Base URL/模型名；只更新 `chatEnhancing`/`enhancedPrompt`，不加入消息、不持久化；调用 `completeText` + `ChatPromptEnhancer.normalize`，空白结果或异常通过 `post` 报错，成功把结果写入 `enhancedPrompt`）；新增 `consumeEnhancedPrompt()` 清空已交给输入框的结果。
- `ui/screens/ChatScreen.kt`：`lastEnhanced` 记住当前由增强得到的英文文本；`LaunchedEffect(opened.enhancedPrompt)` 把结果放入 `draft` 并消费；输入/发送/清空在 `chatBusy || chatEnhancing` 时禁用；点击发送时若 `needsEnglish(text)` 且 `text != lastEnhanced`，调用 `enhanceChatPrompt(text)` 而不调 `sendChat`；增强后再次点发送才真正 `sendChat(text)`。纯英文或已增强文本直接发送；`onValueChange` 会清除 `lastEnhanced`；发送按钮图标 content-description 在“增强并翻译为英文”/“发送”间切换；输入区下方显示三步说明与“直接发送原文”按钮（增强前可见，可绕过增强直接发送）；增强中显示进度文案/圆环。
- `core/AiProtocol.kt` `parseReply()`：先用原 `parseJsonObject`；若模型返回普通文本（无 JSON 对象），将 `stripOuterFence` 后的文本作为 `AiReply(reply, yaml=null, patch=null)` 返回；空白/过长仍报错；原本非法 JSON 字段类型（`yaml` 非字符串等）仍走原异常路径。修复用户反馈“中文输入报错”中的普通文本回复被 JSON 协议拦掉的脆弱点（中文输入本身仍可原样发送；v0.8.0 起非英语草稿默认先增强/英译）。
- 版本 versionCode 10→11、versionName 0.7.0→0.8.0；README、ACC 7.10/7.11/19、ROADMAP、新增 `docs/NETWORK_LEAK_AUDIT.md`、`release/RELEASE_NOTES_v0.8.0.md`、`release/SHA256SUMS` 更新。

### 19.2 自动化测试与构建

- 单测 **15 套件 97 项，0 失败/错误/跳过**；新增/更新：
  - `ChatPromptEnhancerTest` 3 项：中文/混合/日文/韩文/带音标拉丁触发、纯英文/数字/普通标点不触发；系统提示词含 ASCII/ADB/Never invent 规则且 user 原文 trimmed；normalize 去代码围栏语言标签与 `English prompt:` 前缀；
  - `OpenAiClientTest.completeTextOmitsJsonModeAndReturnsPlainContent`：本地 Mock HTTP `/plain/chat/completions` 校验 `completeText` 返回纯文本、Authorization/URL 正确、请求体含 system/user 与模型名且**不含 `response_format`**；
  - `AiProtocolTest.acceptsPlainTextFallbackAndRejectsNonStringYaml`：普通文本/代码围栏文本返回 reply 且 yaml/patch 为 null；非法 `yaml` 字段仍报错。
- 最终 `:app:testDebugUnitTest :app:assembleRelease` **BUILD SUCCESSFUL**（3 分 7 秒）。最终 APK **76,732,611 字节**、SHA-256 `402668a957661e1b69022490c8d58314309576e8dde3740632f6bb67298256b6`；`apksigner` 证书不变；`aapt2` versionCode 11 / versionName 0.8.0。未新增依赖/权限。
- 第一次仅 `:app:testDebugUnitTest` 已通过（2 分 38 秒，97 项）；随后完整构建。Release 构建包含 97 项测试结果。

### 19.3 真机验证（Xiaomi 13 Ultra / Android 16 / HyperOS 3.0）

- 安装最终 versionCode 11 成功（`adb install -r`）。测试机当时图案锁屏，临时 `locksettings set-disabled true` 并滑动解锁；收尾恢复 `false`（未改图案）。
- 打开当前配置“导入的配置”的对话页。因 `adb shell input text '给当前配置…'` 在 Android 16 会抛 `NullPointerException: Attempt to get length of null array`（无法注入中文），临时安装 17,374 字节的 ADBKeyboard（`com.android.adbkeyboard`）并设为默认输入法，再广播 `ADB_INPUT_TEXT` 输入中文 `给当前配置新增一个名为Tokyo的select策略组`；`uiautomator dump` 确认 EditText 文本为该中文，输入区显示“发送前会先增强并转为英文，填入输入框；确认后再次点发送。会调用设置中的模型服务。”与“直接发送原文”按钮。
- 第一次点发送（content-desc=`增强并翻译为英文`）：约 15 秒后输入框变为 **`Add a new select policy group named Tokyo to the current configuration.`**；`uiautomator dump` 中 `Tokyo` 只出现于 EditText，消息列表未新增该英文气泡（未发送）；图标/可访问性变为 `发送`，`直接发送原文` 按钮隐藏（已增强）。证实“先增强/英译、再由用户手动发送”。
- 第二次点发送（content-desc=`发送`）：消息列表出现英文用户气泡 `Add a new select policy group named Tokyo to the current configuration.`；约 25 秒后收到成功助手回复（未自动应用配置）：**“已新增名为 Tokyo 的 select 策略组，成员包含 6 个日本节点及 Proxy（可用作兜底）…”**。本轮未见新的错误；对话页原有的“请求失败：模型返回了空内容（可能被截断或拒绝）”是历史消息，保留未动。
- 测试后：恢复 Sogou 输入法（`ime set com.sohu.inputmethod.sogou.xiaomi/.SogouIME`）、卸载 ADBKeyboard；强停应用；`locksettings set-disabled false`、`svc power stayon false`、关闭通知栏；系统语言 `zh-CN`、时区 `Asia/Shanghai`、自动时区 `1`、TikTok locale `[]`、mock providers 0、app pid 空、7890 无监听。测试在测试机当前配置对话里留下了 1 个英文用户消息与对应 Tokyo 草稿回复（未应用 YAML）。

### 19.4 本轮泄露检查结论（详见 NETWORK_LEAK_AUDIT.md）

- **DNS**：默认 TUN 仅劫持 Android VPN DNS `1.1.1.1`/`1.0.0.1` 的 53 端口；Mihomo 上游 `nameserver` 默认明文 `223.5.5.5`/`119.29.29.29`，运行时不设 `respect-rules`（默认 false）/代理后缀/DoH，且应用进程被排除在 VPN 外，上游 DNS 直连底层网络。**存在 DNS 泄露的默认路径**；用户配置自行指定代理/加密 DNS 时可能避免。应用自身 OkHttp 流量（AI/订阅/探测）也被排除在 VPN 外。
- **WebRTC**：`app/build.gradle.kts` 依赖与 `app/src/main/java` 中无 WebView/WebRTC/STUN/ICE；**本应用自身无 WebRTC 泄露路径**。第三方应用 IPv4 UDP 进 TUN；无按应用排除（只排除本应用）。
- **IPv6 旁路**：`VergeVpnService.kt` 仅有 IPv4 地址 `172.19.0.1/30`、`0.0.0.0/0` 路由与 IPv4 DNS；`root["ipv6"]=false`/`dns.ipv6=false` 只影响 Mihomo，不接管 Android IPv6 路由。测试机底层 `rmnet_data1` 存在全局 IPv6 地址（240e:…）；IPv6 下的 DNS/WebRTC/QUIC 可能绕过 VPN。审计时试运行 `ip -6 route` 但 `am start-foreground-service` 因服务 `exported=false` 权限被拒，未取得 VPN 运行时路由/抓包。
- 建议优先级（见 ROADMAP）：v0.9.0 网络隐私加固（IPv6 全捕获/封堵、DNS 走代理/防泄露、泄露自检与双栈真机抓包），再做 P1 剩余/中英日 UI/provider 与 P2 指纹/OEM 矩阵。

### 19.5 未验证 / 限制

- 只真机验证了成功路径（中文→英文增强、手动二次发送、成功回复）；增强失败/超时/空结果、直接发送原文、网络/API key 缺失、切换配置时的结果隔离未逐项真机故障注入；`completeText` 的本地 Mock HTTP 测试验证协议层。
- 增强模型可能保留用户指定中文专有名词（按规则有意保留）；`lastEnhanced` 阻止对同一结果重复增强，用户编辑后会重新判断。非 ASCII 检测仅看非 ASCII 字母（纯 emoji/标点的中文输入不触发）。
- DNS/WebRTC 为源码级审计；IPv6 旁路、真实 DNS 目的地址、TikTok/浏览器 WebRTC 行为需在启用 VPN 的双栈网络下抓包或查 `ip -6 route` 才能成为实测结论；本轮未改 VPN/DNS 行为。
- 既有未验证边界：TikTok “附近”推荐、实体相机二维码解码、自定义非内置值逐项真机同步、Android 13 以下系统语言切换；中英日 UI 仍待做。

### 19.6 收尾

- 发布 v0.8.0：提交、tag `v0.8.0`、GitHub Release（APK + SHA256SUMS + `RELEASE_NOTES_v0.8.0.md`）；发布前扫描无真实订阅 URL/API Key/token；CI 与 release workflow 需核对。
- 收尾：测试机恢复输入法/锁屏/系统状态、强停应用；清理 `.tmp` 快照与 `V:`；停 Gradle daemon；保留 `D:\dsh-gradle-home` 缓存与 `dist/` APK；仓库 clean。

## 20. 2027-01-02 v0.9.0：IPv6 防旁路与可选 DNS 防泄露

### 20.1 变更

- `core/ClashConfig.kt` `RuntimeConfigBuilder`：
  - `forVpn(config, mode, dnsLeakGuard: Boolean = false)` 签名扩展；默认运行时规则最前插入 `IP-CIDR6,::/0,REJECT,no-resolve`（保存的 YAML 不改；如果已存在则不重复）。新增 `addRulesAtTop`/`targetProxyGroup` 私有辅助；`targetProxyGroup` 选择顺序与 `TikTokRules.targetGroup` 一致：`PROXY`、首个 `select`、首个策略组。
  - 当 `dnsLeakGuard=true` 且存在目标策略组时：`dns.nameserver = ["https://1.1.1.1/dns-query","https://1.0.0.1/dns-query"]`；`dns.respect-rules = true`；`dns.proxy-server-nameserver` 取现有 `default-nameserver`（空则默认 `223.5.5.5`/`119.29.29.29`）；运行时移除 `fallback`/`fallback-filter`/`nameserver-policy`/`direct-nameserver`/`direct-nameserver-follow-policy`；规则最前加入 `IP-CIDR,1.1.1.1/32,<group>,no-resolve` 与 `IP-CIDR,1.0.0.1/32,<group>,no-resolve`（位于 IPv6 REJECT 之后）。只改运行时副本。
- `vpn/VergeVpnService.kt`：`Builder` 增加 `.addAddress("fd00:1:2:3::1", 64)` 与 `.addRoute("::", 0)`；两处 `RuntimeConfigBuilder.forVpn(...)` 传入 `settings.dnsLeakGuard`（启动与热重载）。
- `engine/MihomoEngine.kt`：`startTun` 的 `address` 参数改为 `172.19.0.1/30,fd00:1:2:3::1/64`（libmihomo v0.3.23 支持 CIDR 列表；`ipv6:false`/`dns.ipv6:false` 保持 IPv4 优先；TUN 将 IPv6 交给规则层 REJECT）。
- `data/SettingsStore.kt`：`AppSettings.dnsLeakGuard: Boolean = false`（DataStore `dns_leak_guard`，默认关闭）；`setDnsLeakGuard`。
- `ui/MainViewModel.kt`：`setDnsLeakGuard(enabled)` 写入 DataStore、更新 `_ui.settings`、`reloadIfRunning()` 触发热重载并提示。
- `ui/screens/SettingsScreen.kt`：新增“网络隐私”卡片与“DNS 防泄露（实验：DoH 走目标策略组）”Switch；诊断字符串新增“DNS 防泄露：已开启（DoH 经目标策略组）/关闭”与“VPN 路由：IPv4 + IPv6 接管（IPv6 流量 REJECT）”；说明文字标明覆盖运行时 DNS 字段但不改保存的 YAML、proxy 域名仍由 default-nameserver 引导。
- `ui/screens/HomeScreen.kt`：首页“Android 上的不同做法”说明改为“VPN 出口以 IPv4 为主（内核 ipv6:false）；Android TUN 同时接管 IPv6 并用运行时规则 REJECT…”。
- 版本 versionCode 11→12、versionName 0.8.0→0.9.0；README、ACC 7.11/7.12/20、ROADMAP、`docs/NETWORK_LEAK_AUDIT.md`（第 6 节）、`release/RELEASE_NOTES_v0.9.0.md`、`release/SHA256SUMS` 更新。

### 20.2 自动化测试与构建

- 单测 **15 套件 98 项，0 失败/错误/跳过**：`ConfigEditingTest` 新增 1 项 `dnsLeakGuardRoutesDohViaTargetGroupAndKeepsSavedConfig`（验证 DoH nameserver、respect-rules、proxy-server-nameserver、移除 fallback/policy/direct、IPv6 REJECT 与两条 IP-CIDR 规则、原始 `dns`/规则不变、ConfigValidator 通过）；既有 `runtimeVpnCopyHardensAndCompletesConfigWithoutTouchingSavedYaml` 新增运行时首条规则为 IPv6 REJECT 且原始配置未含该规则的断言。
- `:app:testDebugUnitTest` 首次（改动后）通过（1 分 40 秒）；`:app:testDebugUnitTest :app:assembleRelease` 首次成功（1 分 42 秒）；更新 HomeScreen 文案后最终增量构建成功（1 分 23 秒，98 项通过）。
- 最终 APK **76,735,239 字节**、SHA-256 `8218f4a070a3dcb182dbbf7e52958a40bb81e3e73bac9a6084d35a9aa8f352b7`；`apksigner` 证书不变；`aapt2` versionCode 12 / versionName 0.9.0；无新增依赖/权限。候选包（更新首页文案前）哈希 `ea4cee9b...` 不发布；最终安装的是 `8218...`。

### 20.3 真机验证（Xiaomi 13 Ultra，测试机由 Android 16 / HyperOS 3.0 OTA 升级到 Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 安装 versionCode 12（候选与最终包均 `adb install -r` 成功）。诊断卡显示 `Clash Vergepocket for Android 0.9.0`、`Android 17（SDK 37）`、`Build：Xiaomi/ishtar/ishtar:17/CP2A.260605.016/OS4.0.2.0.XMACNXM:user/release-keys`、目标国家自定义、当前配置“导入的配置（对话）”、`DNS 防泄露：关闭`、`VPN 路由：IPv4 + IPv6 接管（IPv6 流量 REJECT）`。
- **VPN 运行时路由**（应用启动后显示“代理已连接”；设置页网络隐私卡片可见；`ip -o addr show`）：`tun0` 有 `inet 172.19.0.1/30`、`inet6 fd00:1:2:3::1/64` 与 link-local IPv6。`ip -4 route show table all` 有 `default dev tun0 table 1057`；`ip -6 route show table all` 有 `default dev tun0 table 1057 proto static metric 1024`、`fd00:1:2:3::/64 dev tun0` 等。`ip -6 route get 2001:4860:4860::8888` 输出 `2001:4860:4860::8888 dev tun0 table 1057 proto static src fd00:1:2:3::1`。
- **IPv6 阻断对照**：`curl -4 -m 5 https://1.1.1.1/` 返回 `301`；`curl -6 -m 5 https://[2606:4700:4700::1111]/` 返回 `http=000`（命令退出码 35，5 秒超时）；`ping -c 1 -W 3 example.com` 返回 IPv4 地址 `172.66.147.243` 并 1/1 成功。
- **DNS 防泄露开关**：初始开关 `checked=false`；点击后 `checked=true`、诊断卡显示 `DNS 防泄露：已开启（DoH 经目标策略组）`，VPN 热重载后 `ping example.com` 成功（解析 172.66.147.243）、IPv4 HTTPS 仍 301，IPv6 route 仍经 tun0；点击关闭后 `checked=false`、诊断显示“DNS 防泄露：关闭”，VPN 仍运行。
- 测试后：点击首页“停止代理”、强停应用；`tun0` 计数 0、v6 默认路由 0、`:7890` 监听 0、app pid 空；`locksettings set-disabled false`、Sogou 输入法、系统语言 `zh-CN`、时区 `Asia/Shanghai`、自动时区 1、TikTok locale `[]`、mock providers 0。
- 说明：DNS 防泄露为默认关闭的可选开关；本轮真机验证的是开关/热重载/解析连通性与路由状态，**没有抓包**证明 DoH 查询的最终出口，也未在纯 IPv6 网络、其他 Android/OEM 上复测。

### 20.4 未验证 / 限制

- 未用 tcpdump/抓包验证 DNS 查询确实经代理 DoH 出口；`respect-rules` 的规则匹配、目标组选 `DIRECT` 时 DoH 直连或 1.1.1.1 被网络封锁时的失败回退未逐项真机注入；`proxy-server-nameserver` 引导解析（default-nameserver）仍直连且可能暴露代理服务器域名。
- IPv6 捕获与 REJECT 仅在 Android 17 / HyperOS 4.0.2.0 真机验证；Android 16 及更早/OEM 行为未全量验证。IPv6 被拒绝后依赖应用 Happy Eyeballs 回退 IPv4；纯 IPv6 网络不可用。IPv6 规则默认生效而 DNS 防泄露默认关闭，因此默认行为仍可能 DNS 直连。
- 第三方应用（TikTok/浏览器）WebRTC/QUIC 未抓包；本应用自身仍无 WebView/WebRTC/STUN 栈。TikTok “附近”推荐、实体相机二维码、自定义非内置值逐项系统同步、Android 13 以下系统语言切换等既有边界不变。
- v0.9.0 没有实现“目标国家出口守护/日本健康池/无日本时只 REJECT TikTok”的自动 failover；当前 `CountryExitPlanner` 仍只按名称/旗帜选择，`url-test`/`fallback` 由内核自动处理；该策略建议已记录在路线图后续项。

### 20.5 收尾

- 发布 v0.9.0：提交、tag `v0.9.0`、GitHub Release（APK + SHA256SUMS + `RELEASE_NOTES_v0.9.0.md`）；发布前扫描无真实订阅 URL/API Key/token；CI 与 release workflow 需核对。
- 收尾：测试机恢复锁屏/输入法/系统状态、强停应用并停止 VPN；清理 `.tmp` 快照与 `V:`；停 Gradle daemon；保留 `D:\dsh-gradle-home` 缓存与 `dist/` APK；仓库 clean。

## 21. 2027-01-02 v0.10.0：P2 TikTok 连接诊断与当前节点延迟

### 21.1 变更

- `engine/MihomoEngine.kt`：新增 `queryConnections(): List<JsonObject>`，调用核心 `getConnections` action（处理 `data` 为 JSON 字符串或对象，读取 `connections` 数组，失败/内核未运行返回空）；新增 `suspend fun testDelay(proxyName, testUrl="https://www.gstatic.com/generate_204", timeoutMs=5000): Int?`，调用 `testDelay` action（payload `proxy-name`/`test-url`/`timeout`），核心返回正整数延迟才采用。
- `vpn/VergeVpnService.kt`：`TunInterface.resolverProcess(protocol, source, target, uid)` 从返回空改为 `resolveProcess(...)`。Android 10+（API 29）通过 `ConnectivityManager.getConnectionOwnerUid(protocol, parsedSource, parsedTarget)` 查 UID；`PackageManager.getPackagesForUid(uid)` 解析包名（优先已知 TikTok 包，否则首个包名）；返回 `"uid\n包名"` 给 libmihomo 的 process resolver（Go 侧据此设置 metadata.uid 与进程名）；失败/UID<0 返回空，不阻断连接。旧系统使用核心传入的 UID。`parseSocketAddress` 处理 `host:port`/`[v6]:port`。
- `region/TikTokConnectionDiagnostics.kt`：新增纯解析器 `TikTokConnectionInfo(host, network, rule, chains, process, uid)` 与 `TikTokConnectionDiagnostics.parse/isTikTokHost/isTikTokProcess`。host 取 `metadata.host` → `sniffHost` → `process/processPath` → `destinationIP`；rule 由 `rule` + `rulePayload`（括号）拼成，缺失显示“未知”；chains 取字符串数组；按 TikTok 域名后缀、规则含 tiktok、或进程含 tiktok/trill/musically 识别 TikTok。
- `ui/UiState.kt`：`GroupView` 新增 `selectedDelayMs: Int? = null`；新增 `TikTokConnectionView(host, network, rule, chains)` 与 `TikTokDiagnosticsState(loading, error, targetGroup, selectedNode, delayMs, connections, totalConnections, refreshedAt)`；`UiState` 新增 `tiktokDiagnostics`。
- `ui/MainViewModel.kt`：`refreshGroups()` 用 `resolveSelectedLeaf` 沿嵌套组 `now` 解析叶子，用 `proxyDelayMs` 从核心 `history` 读取最近延迟；新增 `refreshTiktokDiagnostics()`：若 VPN 未连接记录错误；连接时读取 `queryProxies` + `queryConnections`，解析目标策略组（`TikTokRules.targetGroup`）→ 叶子 → 调用 `testDelay(leaf)`（失败回退 history），解析当前 TikTok 连接并最多展示 8 条，记录当前连接总数与刷新时间。保持原 `selected` 字段与所有已有逻辑。
- `ui/screens/SettingsScreen.kt`：新增“TikTok 连接诊断（只读）”卡片（位于网络隐私与后台/诊断卡之间）；显示目标策略组、当前节点、`当前节点延迟：N ms（刚刚探测）/探测失败 / 暂无`、当前连接总数与最多 8 条 TikTok 连接的 host · network · rule · chains；`LaunchedEffect(running)` 进入且 VPN 运行时自动刷新，另有“刷新”按钮（VPN 运行时可用）；注明只读、内存快照、刷新时经当前节点请求一次 gstatic generate_204、不显示订阅 URL/API Key/其他应用连接详情。
- `ui/screens/StrategyScreen.kt`：已选出口下方显示 `最近延迟：N ms（内核记录）` 或 `延迟：暂无内核测速记录（等待内核探测）`（`GroupView.selectedDelayMs`，来自核心 history；不额外发请求）。
- 版本 versionCode 12→13、versionName 0.9.0→0.10.0；README、ACC 7.12/7.13/21、ROADMAP、`release/RELEASE_NOTES_v0.10.0.md`、`release/SHA256SUMS` 更新。

### 21.2 自动化测试与构建

- 单测 **16 套件 101 项，0 失败/错误/跳过**；新增 `TikTokConnectionDiagnosticsTest` 3 项：TikTok 域名/规则/链路解析（含 `DomainSuffix (tiktok.com)`、chains 顺序）；非 TikTok 连接过滤与 `sniffHost` 回退、空 metadata 返回 null；进程/UID 识别（host 为空、process=com.ss.android.ugc.trill、uid=10281 时 isTikTok=true，host 回退进程名）。既有 98 项（含 v0.9.0 ConfigEditingTest 的 DNS 防泄露/IPv6 断言、v0.8.0 Prompt 测试）保持通过。
- 构建过程：首次仅 `:app:testDebugUnitTest` 遇到 `JsonObject` 导入缺失与 `listOf` 可空类型编译错误，修复后 47 秒通过；`:app:assembleRelease` 首次 2 分、带进程解析/testDelay 调试构建 1 分 50 秒、移除调试日志并改延迟文案后的最终增量构建 1 分 32 秒成功。
- 最终 APK **76,747,763 字节**、SHA-256 `da3ea81ae1e117caaafbca51e31e9bc27b5543a9e432a33f969b2d70f4dc8779`；`apksigner` 证书不变；`aapt2` versionCode 13 / versionName 0.10.0；无新增依赖/权限。

### 21.3 真机验证（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 安装 versionCode 13 成功（调试包与最终包均安装）。启动 VPN 后进入设置页，“TikTok 连接诊断（只读）”卡片自动刷新；最终包显示 `目标策略组：Proxy`、`当前节点：🇺🇸美国01- Netflix丨OpenAI`、`当前节点延迟：1062 ms（刚刚探测）`、`显示前 8 条（当前共 25 条连接）`；TikTok 列表展示 8 条：`com.ss.android.ugc.trill · udp/tcp · Match · 🇺🇸美国01- Netflix丨OpenAI / Proxy / Others`（调试包另一次刷新显示 652 ms、当前共 28 条连接）。
- **根因与修复验证**：初始调试日志显示所有连接 `metadata.uid=0, process="", host=""`（当时 56 条连接中无 TikTok）；实现 `resolveProcess` 后调试日志出现 `metadata.uid=10281, process=com.ss.android.ugc.trill, host="", destinationIP=142.251.150.120/146.75.114.73, network=tcp/udp`，诊断卡据此显示 TikTok 连接。最终包移除调试日志；`host` 仍可为空（由包名回退显示），规则为 `Match`、链路含 `Proxy` 与 `Others`；说明当前配置的 TikTok 流量走 `MATCH,Others` 兜底而非 TikTok 专用规则，诊断如实呈现。
- 诊断卡在 VPN 运行且进入设置页时自动刷新，手动“刷新”按钮可用；刷新会经当前节点请求 gstatic 测延迟；关闭 VPN 后卡片逻辑显示未连接/刷新按钮禁用（代码路径）。
- 测试后：停止代理（首页“停止代理”）、强停应用；`tun0` 计数 0、`:7890` 监听 0、app pid 空、mock providers 0；恢复 `locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai+自动时区 1、TikTok locale []；仓库 clean。测试中临时调试日志已移除。

### 21.4 未验证 / 限制

- 未独立真机验证策略页“最近延迟”（`getProxies` 的 history 解析）——本轮只验证设置页诊断卡的 `testDelay` 当前节点延迟；`selectedDelayMs` 在核心 `history` 无记录时显示“暂无内核测速记录”。
- `getConnections` 只显示当前活跃连接快照（最多 8 条 TikTok 连接），不保存历史/不自动轮询；`host` 为空时显示进程包名而非域名；进程解析依赖 Android 10+ `getConnectionOwnerUid` 与包可见性；共享 UID/多包名只取一个已知/首个包。
- `testDelay` 仅测试当前选中节点（叶子），失败/不可测时回退 history/“探测失败 / 暂无”；延迟依赖 gstatic generate_204 可达性与当时网络，并非 TikTok 实际连接延迟或丢包。设置页自动刷新与手动刷新都会经当前节点发一次 gstatic HTTPS 请求。
- 当前配置实际 TikTok 命中 `Match`（链路经 `Others`）而不是 Proxy 目标组；未自动改配置，用户可在配置/对话中补充或调整 TikTok 规则（p1-provider 仍待做远程 provider/嵌套策略组说明与手动选节点入口）。
- 既有无验证项（DNS 抓包/纯 IPv6/其他 OEM 与 Android 版本、TikTok “附近”、实体相机二维码、系统语言低版本、中英日 UI、可选指纹等）不变；目标国家出口健康守护仍未实现。

### 21.5 收尾

- 发布 v0.10.0：提交、tag `v0.10.0`、GitHub Release（APK + SHA256SUMS + `RELEASE_NOTES_v0.10.0.md`）；发布前扫描无真实订阅 URL/API Key/token；CI 与 release workflow 需核对。
- 收尾：测试机恢复锁屏/输入法/系统状态，停止 VPN、强停应用；清理 `.tmp` 快照与 `V:`；停 Gradle daemon；保留 `D:\dsh-gradle-home` 缓存与 `dist/` APK；仓库 clean。

## 22. 2027-01-02 v0.11.0：P1 远程 Provider、TikTok 出口组与嵌套策略组说明

### 22.1 变更

- `engine/MihomoEngine.kt`：新增 `queryProviders(): List<JsonObject>`（`queryExternalProviders` action；data 可为 JSON 字符串或数组，读取 `connections` 类似结构外的 provider 数组；解析字段 `name`/`type`/`vehicle-type`/`count`/`update-at`）与 `suspend fun updateExternalProvider(type, name): String?`（`updateExternalProvider` action，payload `type`/`name`；成功 null、失败 message 的前 160 字）。
- `data/SettingsStore.kt`：`AppSettings.tiktokExitGroup: String = ""`（DataStore `tiktok_exit_group`，空=自动）及 `setTiktokExitGroup`。
- `region/TikTokRules.kt`：`targetGroup(config, preferred: String? = null)`：preferred 存在且 type 为 select 时优先；否则 PROXY（仅 select）→首个 select→首个组。`prepareForSubscription(yaml, preferred)` 透传偏好。
- `ui/MainViewModel.kt`：所有 `TikTokRules.targetGroup`/`prepareForSubscription` 调用使用 `_ui.value.settings.tiktokExitGroup`（手动添加 TikTok 规则、订阅导入/更新自动补规则、TikTok 诊断目标组、应用目标国家出口）。新增 `setTiktokExitGroup(group)`（DataStore、UI settings、refreshGroups/refreshTiktokDiagnostics、提示重新应用生效）与 `refreshProviderDiagnostics(refresh: Boolean=false)`（VPN 未连接报错；refresh=true 时逐项调用 updateExternalProvider；重新 query 后写入 ProviderInfoView 列表；刷新失败仅记录“name：刷新失败”，不泄露 URL/token）。新增 `UiState.providerDiagnostics`。
- `ui/UiState.kt`：新增 `ProviderInfoView(name, type, vehicleType, count, updatedAt)`、`ProviderDiagnosticsState(loading, error, providers, refreshErrors, refreshedAt)` 与 `UiState.providerDiagnostics`。
- `ui/screens/SettingsScreen.kt`：新增“TikTok 出口策略组”卡片（`LabeledDropdown`，仅列当前配置的 select 组 + “自动（PROXY / 首个 select）”；选择值走 `setTiktokExitGroup`）与“远程 Provider（规则 / 代理）”卡片（列表/空状态/错误、“刷新远程”按钮、隐私提示）；进入设置且 VPN 运行时同时刷新 TikTok 诊断与 Provider 状态。
- `ui/screens/StrategyScreen.kt`：新增 `groupNames` 传入卡片，成员是策略组时 label 加“（组）”；select 组有嵌套成员时说明先选父子组/子组 url-test/fallback 由内核自动选；自动组提示可在“设置 → TikTok 出口策略组”选 select 组手动固定。
- `ui/screens/RegionScreen.kt`：目标卡片 groupName 使用 `TikTokRules.targetGroup(it, state.settings.tiktokExitGroup)`。
- 版本 versionCode 13→14、versionName 0.10.0→0.11.0；README、ACC 7.13/7.14/22、ROADMAP、`release/RELEASE_NOTES_v0.11.0.md`、`release/SHA256SUMS` 更新。

### 22.2 自动化测试与构建

- 单测 **16 套件 102 项，0 失败/错误/跳过**：`TikTokRulesTest.preferredSelectGroupOverridesAutoAndFallsBackForUnknownOrAutoGroup`：自定义 select 组 `CHOOSE` 优先于自动；`AUTO`（url-test）/未知组/空值回退 `PROXY`；`prepareForSubscription(config.toYaml(), "CHOOSE")` 的 target 为 CHOOSE 且规则含 `DOMAIN-SUFFIX,tiktok.com,CHOOSE`、校验通过。既有 101 项（v0.10.0 诊断、v0.9.0 DNS/IPv6、v0.8.0 提示词等）保持通过。
- `:app:testDebugUnitTest :app:assembleRelease` 最终成功（3 分 47 秒）；APK **76,758,151 字节**、SHA-256 `a0f3cbf5b770d344129432533489d3a79d6b89442e718600dc03e9af16567246`；`apksigner` 证书不变；`aapt2` versionCode 14 / versionName 0.11.0；无新增依赖/权限。

### 22.3 真机验证（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 安装 versionCode 14 成功；启动 VPN 后进入设置页：
  - **远程 Provider（规则 / 代理）**：卡片显示空状态 `当前配置没有外部 rule/proxy provider，或内核未报告。`（当前活跃配置确实没有外部 provider）；“刷新远程”按钮存在且 VPN 运行时可用（未在无 provider 情况下观察到网络刷新成功/失败路径）。
  - **TikTok 出口策略组**：下拉选项为 `自动（PROXY / 首个 select）`、`Proxy`、`OpenAI`、`Netflix`、`DisneyPlus`、`TWMedia`、`Bilibili`。选择 `OpenAI` 后卡片显示 OpenAI，提示“TikTok 出口策略组已设为 OpenAI；重新应用目标国家或在策略页选择后生效。”；诊断卡目标策略组变为 `OpenAI`、当前节点 `🇯🇵日本03-Netflix丨OpenAI`、当前节点延迟 `495 ms（刚刚探测）`。再次打开下拉选择自动后值恢复 `自动（PROXY / 首个 select）`（收尾确认）。
  - **策略页**：`Proxy` 显示当前节点 `🇺🇸美国01- Netflix丨OpenAI` 与 `最近延迟：708 ms（内核记录）`（来源核心 history）；当前配置这一屏的 Proxy 可见成员均为叶子节点，没有出现嵌套组“（组）”标签；嵌套组标签/说明实现已编译，但在该配置未实际观察到。
- 测试后：停止代理、强停应用；`tun0`/v6 默认路由/7890/app pid 清零；`locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai+自动时区、TikTok locale []、mock providers 0；仓库 clean。

### 22.4 未验证 / 限制

- 当前活跃配置没有外部 rule/proxy provider，**真实远程 provider 的刷新成功/失败路径未真机验证**；仅空状态、按钮/查询动作与编译路径验证。Provider `count=0` 只提示“空/可能不可达”，不区分网络、URL 或加载状态；刷新失败只显示 provider 名称+“刷新失败”，不显示可能含 token 的 URL。
- 偏好 TikTok 出口组必须是当前配置的 `select` 组；`url-test`/`fallback` 等自动组仍由内核自动选，不能手动固定；偏好更改后需重新应用目标国家或在策略页选择；配置切换后偏好组不存在会自动回退。
- 嵌套策略组“（组）”标记/说明未在当前配置真机观察到；未构造嵌套测试配置。
- 策略页历史延迟仅当 `history` 有记录时显示，本轮真机显示 708 ms；不额外发测速请求。
- 既有未验证项（v0.9.1 DNS 抓包/纯 IPv6/其他 OEM、TikTok “附近”、实体相机二维码、Android 13 以下系统语言、中英日 UI、可选指纹/OEM 矩阵）不变。目标国家出口健康守护仍未实现。

### 22.5 收尾

- 发布 v0.11.0：提交、tag `v0.11.0`、GitHub Release（APK + SHA256SUMS + `RELEASE_NOTES_v0.11.0.md`）；发布前扫描无真实订阅 URL/API Key/token；CI 与 release workflow 需核对。
- 收尾：测试机恢复锁屏/输入法/系统状态、停止 VPN/强停应用；恢复 TikTok 出口组为自动；清理 `.tmp` 快照与 `V:`；停 Gradle daemon；保留 `D:\dsh-gradle-home` 缓存与 `dist/` APK；仓库 clean。

## 23. 2027-01-02 v0.12.0：P2 设备指纹只读卡片与实验边界

### 23.1 变更

- `region/LocationConsistency.kt`：新增 `DeviceFingerprintReport.format(snapshot, syncSystemLocale, androidRelease, sdk)`，生成只读指纹快照文本（设备型号、Android、`Build.FINGERPRINT`、系统语言/时区/自动时区、TikTok 应用语言读取结果、整机语言实验状态、策略与恢复方式）。`TiktokAppInfo` 新增 `appLocaleKnown: Boolean = true`；`LocationConsistencyReader.readTiktokApps` 仅在 Android 13+ 且 `LocaleManager.getApplicationLocales(pkg)` 成功时标记已知，SecurityException/空服务时为 false。
- `ui/screens/SettingsScreen.kt`：在 TikTok 连接诊断与诊断信息之间新增 **“设备指纹（默认不伪造）”** 只读卡片，从 `LocationConsistencyReader` 读取真机快照；展示当前系统语言/地区/时区、TikTok 应用语言（未知时显示“未读取（受系统权限/版本限制）”）及 `settings.syncSystemLocale` 实验开关。
- `ui/MainViewModel.kt`：`startRuntimeCollectors()` 中新增 `settingsStore.settings.collect { _ui.update { it.copy(settings = stored) } }`，持续同步 DataStore 设置；修复在解锁页修改 `syncSystemLocale` 等设置后返回设置/首页显示旧值的问题。
- `ui/screens/RegionScreen.kt`：“TikTok 语言”一致性使用 `appLocaleKnown`：读不到显示“无法读取（系统限制）”，不再以系统语言推断 TikTok 应用语言已对齐；`appLocaleText` 区分“未知（读取受限）”“跟随系统”与真实应用语言。
- 无新增权限（未申请 `READ_APP_SPECIFIC_LOCALES`）、无新增依赖；`Build.MANUFACTURER/MODEL/FINGERPRINT` 始终读取真机原值。版本 versionCode 14→15、versionName 0.11.0→0.12.0；README、ACC 7.14/7.15/23、ROADMAP、`release/RELEASE_NOTES_v0.12.0.md`、`release/SHA256SUMS` 更新。

### 23.2 自动化测试与构建

- 单测 **17 套件 / 104 项，0 失败/错误/跳过**：新增 `DeviceFingerprintReportTest` 2 项：
  - 真机型号/Build 指纹原样展示；系统语言 `ja-JP`/时区 `Asia/Tokyo`/自动时区开；TikTok 应用语言分别覆盖可读取 `ja-JP`、已知空（未单独设置）与未知（权限限制）；切换 `syncSystemLocale` 时实验状态从 `未开启（默认）` 变为 `已开启`，Build 指纹不变。
  - 未安装 TikTok 包时显示“未检测到已安装的 TikTok 包”，实验默认关闭。
- `:app:testDebugUnitTest :app:assembleRelease` 成功（首轮 3 分 13 秒；数据流与语言读取修正后最终增量 2 分 16 秒）；APK **76,759,667 字节**，SHA-256 `919bd5a8003407f416498cb594c701293ff32db2ae2c0486b9d9049f1af06106`；versionCode 15 / versionName 0.12.0；`aapt2` 权限列表与 v0.11.0 相同（无 `READ_APP_SPECIFIC_LOCALES`）；证书 SHA-256 不变。
- 签名验证通过；无真实订阅 URL/API Key/token/keystore 密码写入发布文档。

### 23.3 真机验证（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 安装最终 versionCode 15 成功。设置页显示标题 `设备指纹（默认不伪造）`，卡片内容：
  - `设备：Xiaomi 2304FPN6DC`
  - `Android 17（SDK 37）`
  - `Build 指纹：Xiaomi/ishtar/ishtar:17/CP2A.260605.016/OS4.0.2.0.XMACNXM:user/release-keys`
  - 系统语言/地区 `zh-CN`、时区 `America/New_York`（自动时区关）；该时区来自进入解锁页时既有的目标国家自动恢复（目标 US）；收尾恢复 Asia/Shanghai + 自动时区。
  - `TikTok 应用语言：· com.ss.android.ugc.trill：未读取（受系统权限/版本限制）`。adb 以 shell 身份执行 `cmd locale get-app-locales com.ss.android.ugc.trill` 为 `[en-US]`，说明读取受限发生在普通应用 `LocaleManager` 调用，而非 TikTok 未设置语言。
  - `整机系统语言/地区实验：未开启（默认）`；策略说明含“Build 指纹、型号与设备代号保持真机原值，本应用不改写”与“可在‘解锁’页一键恢复”。
- 在解锁页开关 `同时切换系统语言/地区` 从开→关：设置页卡片即时从 `已开启` 变为 `未开启（默认）`；最终包中已验证。旧候选包曾在开关开启时仍显示“未开启”，由此发现并修复 `MainViewModel` 未订阅 DataStore 的旧值问题；修复后同一场景显示正确。最终包的开关验证为已开启→关闭（未在最终包重复关闭→开启，但同一状态路径由候选包+单测覆盖）。
- 点击“应用目标国家”/解锁页自动恢复不是本轮新改；观察到的 TikTok 应用语言为 `en-US`、时区 `America/New_York`，本版不改这些流程。
- 收尾：强停应用，无 VPN/tun0/7890/app pid；`locksettings set-disabled false`；Sogou 输入法；系统语言 zh-CN；时区 Asia/Shanghai；自动时区开；TikTok 应用语言清空 `[]`；mock GPS 提供者 0；SIM/定位权限等目标同步保持既有状态。

### 23.4 未验证 / 限制

- 本版**不模拟硬件指纹**，未覆盖 `Build.*` 改写（本来就只是展示真机值）；Android ID、广告 ID、GAID、硬件序列号等也未改动，不承诺“改指纹”或绕过 TikTok 风控。
- 可选实验仍指语言/地区/时区对齐：整机系统语言默认关闭、可一键恢复；TikTok 应用语言/时区/模拟 GPS/运营商覆盖由目标国家流程管理，关闭整机语言开关不会撤销已应用的 TikTok 语言/时区/GPS。本轮最终包只验证开关状态展示“已开启/默认关闭”，未重新执行完整的“开启→应用目标国家→整机语言切换→恢复”全链路；该链路在 v0.7.0 已真机验证。
- 普通应用无法通过 `LocaleManager` 读取 TikTok 等第三方应用的应用级语言（需签名/安装器权限 `READ_APP_SPECIFIC_LOCALES`），本版未申请；卡片和解锁页在 Android 13+ 只能显示“未读取/无法读取”，不能用特权 shell 自动补读。
- `DeviceFingerprintReportTest` 为 JVM 纯函数测试，未用 Robolectric/Compose UI 测试；真机卡片靠 uiautomator dump 验证可见文本。
- 既有未验证项不变：v0.9.1 DNS 抓包/纯 IPv6/其他 OEM、TikTok “附近”、实体相机二维码、Android 13 以下系统语言、中英日 UI、多 OEM 兼容矩阵。日本线路出口健康守护仍未实现。

### 23.5 收尾

- 发布 v0.12.0：提交、tag `v0.12.0`、GitHub Release（APK + SHA256SUMS + `RELEASE_NOTES_v0.12.0.md`）；发布前扫描无真实订阅 URL/API Key/token；CI 与 release workflow 需核对。
- 收尾：测试机恢复锁屏/输入法/系统状态、强停应用；清理 `.tmp` 快照与 `V:`；停 Gradle daemon；保留 `D:\dsh-gradle-home` 缓存与 `dist/` APK；仓库 clean。

## 24. 2027-01-02 v0.13.0：P1 中英日多语言界面

### 24.1 变更

- `data/SettingsStore.kt`：`AppSettings.uiLanguage: String = "system"`（DataStore `ui_language`）与 `setUiLanguage`；`MainViewModel.setUiLanguage` 校验 `system/zh/en/ja`，写入 DataStore、更新 UI，并提示“界面语言已更新。”。
- `ui/LocalizedText.kt`：新增显示层 `Text` 组合函数（字符串与 `AnnotatedString` 重载）；字符串按 `LocalUiLanguage.current` 调用 `UiTranslator.translate`，可选 `localize=false` 保留原文。`AnnotatedString` 重载暂不翻译（当前主 UI 无 AnnotatedString 文本）。
- `ui/i18n/UiTranslator.kt`：`LocalUiLanguage`、`resolveLanguage(preference, systemLanguage)`（system→en/ja/其他回退 zh；显式 zh/en/ja 优先）；`translate` 显示层翻译：
  - 静态整句 O(1) 精确词典；含 `<0>` 的模板构造转义正则匹配整串并递归翻译捕获值（有深度上限）；
  - 冒号结尾的已知标签可做最长前缀翻译（处理 `"当前节点延迟：" + 值` 等拼接）；
  - 多行文本先整段匹配，再逐行（同时尝试带换行模板）翻译，保留未知片段；
  - 语言为 zh、`localize=false`、空串、未知键时原样返回。
- `ui/i18n/UiTranslations.kt`：1112 条模板/语言（en、ja 各 1112 条；源码 305,103 字节）；由 Kotlin 字符串扫描器从主源码完整提取（解析嵌套 `${...}`、注释、字符字面量等，插值归一化为 `<0>` 等）。翻译初稿由构建期翻译端点批量生成（仅源码 UI 字符串，未发送任何用户数据），再人工校正关键导航/术语（Home/Profiles/Settings/Start proxy/Proxy connected/Rules/Global/Direct/Region unlock/TIKTOK REGION UNLOCK/DeepSeek 等）；英文泛指代理的 `Agent` 统一为 `Proxy`，日文 `エージェント` 统一为 `プロキシ`。
- `MainActivity.kt`：`CompositionLocalProvider(LocalUiLanguage provides uiLanguage)` 包裹主 Scaffold；`uiLanguage` 由 `state.settings.uiLanguage` 与 `LocalConfiguration.locales[0].language` 解析；Snackbar 消息经 `UiTranslator.translate`，Toast 与底部导航内容描述翻译。
- `ui/screens/SettingsScreen.kt`：顶部新增“界面语言”卡片（`LabeledDropdown`：跟随系统、简体中文、English、日本語；选择仍接收原始选项字符串，仅显示时翻译）。复制诊断信息时 `UiTranslator.translate(diagnostics, language)`，使剪贴板与界面一致。
- `ui/Components.kt`：全部 `Text` 改名为本地化组件（同包解析）；`SectionLabel` 改为先翻译再 `uppercase(Locale.ROOT)`，修复含拉丁字母的分区标题失配；下拉等 `contentDescription` 翻译。
- `ui/screens/*.kt` 与 `MainActivity.kt`：`androidx.compose.material3.Text` 导入替换为本地化 `Text`；聊天用户/模型消息、计划摘要，以及配置详情/列表的配置名、代理/策略组名、规则文本传 `localize=false`；其余标题/提示/错误/按钮走显示翻译。各屏幕、Components、MainActivity 的 `contentDescription` 接入翻译。
- `vpn/VergeVpnService.kt`：通知渠道名（`VPN 状态`）、说明（`显示代理连接状态与停止按钮`）、通知文本与动作（`停止`）按保存的 `uiLanguage` + 系统语言翻译；`uiLanguage()` 用 `runBlocking` 读取 DataStore `first()`（每次构建通知时读取）。注意：已显示的通知在切换语言后需等下一次通知构建（重连/重载）才更新。
- 无新增权限/依赖；GeoIP/GeoSite 数据未改。版本 versionCode 15→16、versionName 0.12.0→0.13.0；README、ACC 7.15/7.16/24、ROADMAP、`release/RELEASE_NOTES_v0.13.0.md`、`release/SHA256SUMS` 更新。

### 24.2 自动化测试与构建

- 单测 **18 套件 109 项，0 失败/错误/跳过**。新增 `UiTranslatorTest` 5 项：
  1. 显式 `en/ja/zh` 与 `system` 对 `en-GB/ja-JP/zh-Hans-CN/fr-FR/未知值` 的解析；
  2. 人工校正术语（Home/Profiles/Start proxy/プロキシを起動/Settings/設定/Interface language/表示言語/Proxy connected、TIKTOK REGION UNLOCK、OpenAI 兼容对话接口大写路径、Starting proxy.../Stop/VPN ステータス）；
  3. 动态模板与嵌套回退（`目标策略组：Proxy`、`当前节点：日本03`、`当前节点延迟：1062 ms（刚刚探测）`、`当前配置：测试配置`）；
  4. 多行 `启动代理
停止代理`、zh 不翻译、`localize=false`、未知键原样返回；
  5. 词典 en/ja 键集合一致、1112 条以上、每项非空且占位符集合与源模板一致。
- 首轮含所有界面改动构建成功（2 分 35 秒）；`SectionLabel` 修复后构建 f816c306 通过；加入 VPN 通知本地化后最终构建 **2 分 50 秒**。最终 APK **76,864,715 字节**，SHA-256 `22f7e11bb9ba99da993adc8bc4497abe9ac193848d5a20786895cff7e7cd3f06`；versionCode 16 / 0.13.0；`apksigner verify` 通过，证书 SHA-256 不变；无新增权限；GeoData 大小仍为 country.mmdb 7,671,268、geoip.dat 16,876,236、geosite.dat 4,410,457 字节，`assets/system-locale.dex` 2,704 字节。
- 发布前扫描无真实订阅 URL/API Key/token/keystore 密码。
- 机器翻译端点为构建期一次性辅助（仅发送源码 UI 字符串）；运行时不需要网络即可切换语言。

### 24.3 真机验证（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 覆盖安装 versionCode 16 成功；升级前保存的 `日本語` 在重装后仍生效：设置页标题 `設定`、`表示言語`、`OPENAI 互換の会話インターフェース`，首页与底部导航日文。`SectionLabel` 修复后带 `OpenAI` 的分区标题不再残留中文。
- 选择 English（重启前）：设置页 `Settings`、`Interface language`、`English`、`OPENAI COMPATIBLE CONVERSATIONAL INTERFACE`；底部导航 `Home / Profiles / Strategy / Unlock / Settings`；首页 `Proxy connected`、`Stop proxy`、`Proxy mode`、`Rules: ...` 等。应用为 `system`（zh-CN）时设置页/首页显示中文，切回 `Follow system` 后恢复中文。
- 强停并重启应用后 English 仍保持（候选构建 f816c306 与最终 APK 22f7e11 均已验证）；随后切回“跟随系统”恢复中文。
- 英文界面下停止后重新启动 VPN：`dumpsys notification --noredact` 中本应用 `NotificationRecord` 的 `android.text=String (Connected · Imported configuration)`，渠道 `mId='vpn_status', mName=VPN status`，动作 `[0] "Stop"`。重启通知前中文通知已存在，说明通知本地化需在通知重建时生效。
- 测试结束：通过首页“Stop proxy”停止代理并强停应用，`tun0`/7890/app pid 清零；恢复 `locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai、自动时区开、TikTok 应用语言清空、mock GPS 提供者 0；应用界面语言恢复“跟随系统”；无 VPN/tun0/7890/app pid。仓库 clean。

### 24.4 未验证 / 限制

- “跟随系统”在系统为 English/日本語时的运行时切换仅由 `UiTranslatorTest` 断言覆盖；真机仅在 zh-CN 系统下验证“跟随系统=中文”以及显式 English/日本語。未执行整机语言实验来验证系统 locale 变化后自动跟随。
- 真机逐项查看了设置页（含界面语言）、首页、底部导航与 VPN 通知；解锁页、策略页、配置列表/详情、YAML 编辑器、对话页主要依赖统一 `Text` 包装层与词典/单测，未逐页逐句人工复核。英文/日文长句为机器翻译初稿，未做完整母语审校。
- 用户内容（聊天/模型消息、计划摘要、配置名、代理/策略组名、规则文本等）按设计保持原文；若其恰好等于词典键，个别情况下会被翻译（未做专门规避）。应用生成的聊天错误气泡会翻译。
- `AnnotatedString` 的 `Text` 重载未翻译（当前主 UI 无此类文本）；复制诊断信息已改为翻译后写入剪贴板，但未真机验证剪贴板内容；`contentDescription` 已覆盖各页图标/按钮，未用 TalkBack 逐项验证。
- 显示层语言不设置 Android 应用级 locale：系统 VPN 授权弹窗、系统通知栏 UI、系统设置等仍跟随系统语言；日期/数字格式未本地化。
- VPN 前台通知语言在切换界面语言后不立即刷新，需等通知重建；渠道名称更新遵循 Android `createNotificationChannel` 语义。`uiLanguage()` 在构建通知时 `runBlocking` 读取 DataStore，未做 长期性能/ANR 压力测试（本机启动/连接正常）。
- 既有未验证项不变：v0.9.1 DNS 抓包/纯 IPv6/其他 OEM、TikTok “附近”、实体相机二维码、Android 13 以下系统语言、多 OEM 兼容矩阵、架构拆分、可选定时刷新/到期提醒。日本线路出口健康守护仍未实现且用户未确认。

### 24.5 收尾

- 发布 v0.13.0：提交、tag `v0.13.0`、GitHub Release（APK + SHA256SUMS + `RELEASE_NOTES_v0.13.0.md`）；CI 与 release workflow 需核对。
- 收尾：测试机恢复锁屏/输入法/系统状态、停止 VPN/强停应用；清理 `.tmp` 快照与 `V:`；停 Gradle daemon；保留 `D:\dsh-gradle-home` 缓存与 `dist/` APK；仓库 clean。

## 25. 2027-01-02 v0.14.0：P2 OEM 兼容矩阵、设置页自检与一致性评估抽取

### 25.1 变更

- `region/OemCompatibility.kt`（新增）：`OemFamily`（xiaomi/bbk/samsung/google/huawei/vivo/other）、`OemAdvice(id,title,detail)`、`OemCompatibilityInfo` 与 `OemCompatibility.familyOf/info`。仅用 `Build.MANUFACTURER`/`BRAND` 字符串匹配与 Android API 级别，生成 4 条提示（实测范围、无线调试配对、CarrierConfig 与运营商覆盖、后台与通知）。Android 11 以下切换为电脑 ADB 提示；每个非 Xiaomi 家族的 CarrierConfig/后台说明都保留“未实测/尚未真机回归”表述；无 I/O、无网络、无权限。
- `ui/screens/SettingsScreen.kt`：在设备指纹卡片与“诊断信息（只读）”之间新增 **“OEM 兼容性提示（只读）”** 卡片：`厂商：MANUFACTURER BRAND · 归属：familyName` + 4 条标题/说明 + 指向 `docs/OEM_COMPATIBILITY.md` 的只读说明；文本走既有的中英日 `LocalizedText` 显示层。
- `region/RegionConsistency.kt`（新增）：纯 Kotlin `ExitProbeView`、`ConsistencyCheck`、`RegionConsistencyReport`、`RegionConsistencyEvaluator.evaluate(...)`；完整保留原有 9 项判定语义（时区、系统语言/地区、TikTok 语言、定位权限、GPS、SIM、VPN 出口、出口 IP、设备指纹），并把是否计入对齐数的规则显式化：
  - 计入：时区、TikTok 语言、权限、GPS、SIM、VPN 出口、出口 IP；系统语言/地区仅在 `syncSystemLocale=true` 时计入；
  - 不计入：设备指纹；总数为 7 或 8（开启系统语言同步时）；
  - 读受限的 TikTok 语言保持“无法读取（系统限制）”且不计为对齐；出口探测 busy/error 分支保持原显示。
- `ui/screens/RegionScreen.kt`：删除原内联判定/拼装块（约 140 行），改为调用 `RegionConsistencyEvaluator.evaluate(...)`、遍历 `checks` 调 `ConsistencyLine`；`alignmentChecks.size` 变量删除，汇总文本改用 `alignmentTotal`；颜色条件由硬编码 `alignedCount == 7` 修正为 `alignedCount == alignmentTotal`；`probe.busy` 按钮引用改为 `state.exitProbe.busy`。
- `docs/OEM_COMPATIBILITY.md`（新增）：实测环境/已验与未验项、7 行厂商族矩阵（除 Xiaomi 外均标“未实测”）、应用内自检说明、11 步新 OEM 回归清单、已知限制/关联文档。
- `ui/i18n/UiTranslations.kt`：同步扩展 OEM/提示相关字符串；当前词典每语言 1143 条（源模板 1138 条，另保留 5 条旧键）；手工校正 OEM 卡标题、提示标题、厂商族名与引导；新增 OEM 详细提示为构建期机器翻译初稿。
- 无新增权限/依赖；`RegionViewModel` 仍是 `AndroidViewModel`（本轮未做完整 DI/拆分）；版本 versionCode 16→17、versionName 0.13.0→0.14.0；README、ACC 7.16/7.17/25、ROADMAP、`release/RELEASE_NOTES_v0.14.0.md`、`release/SHA256SUMS` 更新。

### 25.2 自动化测试与构建

- 单测 **20 套件 115 项，0 失败/错误/跳过**。新增：
  - `OemCompatibilityTest` 3 项：Xiaomi/Redmi/POCO、OPPO/OnePlus/realme、三星、Google、HONOR、vivo/iQOO 与未知厂商的族识别；Xiaomi 的 4 条提示 ID、实测范围含 Xiaomi 13 Ultra、Carrier 提示引用 HyperOS/SIM1；Android 11 以下与 BBK/Samsung/未知厂商的后台/配对提示。
  - `RegionConsistencyTest` 3 项：开启系统语言同步时 9 条检查/8 条计入/8 条对齐、设备指纹不计入；关闭时总数 7、系统语言不计入、未知 TikTok 语言为“无法读取（系统限制）”、SIM/VPN/出口 IP 的待同步状态；出口探测 busy/error 分支不抛异常且显示正确。
- `:app:testDebugUnitTest :app:assembleRelease` 成功（首次 2 分 4 秒遇到 `probe` 残留编译错误，修正后 2 分 32 秒成功）；APK **76,881,455 字节**，SHA-256 `6026b4ae4f1ce8bb509da1c909dc81b89fd6786676bea260ead72413f6c0e5ed`；versionCode 17 / 0.14.0；`apksigner` 证书 SHA-256 不变；权限列表与 v0.13.0 相同；GeoData 大小仍为 country.mmdb 7,671,268 / geoip.dat 16,876,236 / geosite.dat 4,410,457 字节，system-locale.dex 2,704 字节。
- 发布前敏感信息扫描：无真实订阅 URL、主机地址、API Key、token、keystore 密码。

### 25.3 真机验证（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 安装 versionCode 17 成功。设置页滚动到 **“OEM 兼容性提示（只读）”**：
  - 显示 `厂商：Xiaomi Xiaomi · 归属：小米 / Redmi / POCO（MIUI / HyperOS）`；
  - 显示 `实测范围`、`无线调试配对`、`CarrierConfig 与运营商覆盖`、`后台与通知` 及说明；
  - 实测范围说明含“Xiaomi 13 Ultra / Android 17（HyperOS 4.0.2.0）……其他 OEM、机型与系统版本未实测”；后台提示为 MIUI/HyperOS 自启动/电池优化/前台通知建议；底部说明只读本机厂商信息、不上传。
- 打开“解锁”页（重构后）：仍显示 `当前值 → 目标值` 与 9 项判定；`自检：6 / 7 项已对齐`（当前 `syncSystemLocale=false`，系统语言不计入；出口 IP 未检测），`重新检查`、`应用目标国家`、`验证出口国家` 等按钮存在且页面无崩溃。VPN 当时由既有自动恢复/外部操作处于运行，测试后停止。
- OEM 提示卡只在中文界面真机查看；新英/日词条由 `UiTranslatorTest` 的词典键/占位符校验与既有语言切换覆盖，未逐条真机查看英文 OEM 卡。
- 收尾：首页“停止代理”后强停应用；`tun0`/7890/app pid 清零；恢复 `locksettings set-disabled false`、Sogou 输入法、系统语言 zh-CN、时区 Asia/Shanghai、自动时区开、TikTok 应用语言清空 `[]`、mock GPS 提供者 0；应用界面语言“跟随系统”；仓库 clean。

### 25.4 未验证 / 限制

- **只实测 Xiaomi 13 Ultra / Android 17**：OPPO/OnePlus/realme、三星、Pixel/AOSP、华为/荣耀、vivo/iQOO 与其他 OEM 均为“未实测”，矩阵/应用提示来自公开行为与通用步骤，不是兼容性保证；尚未满足 ROADMAP “至少 2 个 OEM 真机回归”。
- OEM 自检只读 `Build.MANUFACTURER/BRAND` 与 SDK；不探测 ROM 当前是否允许 CarrierConfig、无线调试或 Shizuku；Android 11 以下/无 GMS/纯 IPv6 场景仅逻辑与文档覆盖。
- `RegionConsistencyEvaluator` 只抽出解锁页一致性判定；`RegionViewModel` 仍为 `AndroidViewModel`、直接依赖静态 Android/CarrierConfig/Shizuku 接口，完整依赖注入/拆分、Compose/Robolectric UI 测试未完成；`RegionSyncReport` 等逻辑仍在 ViewModel。
- 真机只检查了中文 OEM 卡片与重构后的解锁页汇总；OEM 英文/日文新词条未逐条真机查看；机器翻译初稿未做母语审校。
- 既有未验证项不变：v0.9.1 tcpdump/DNS 抓包、纯 IPv6、其他 Android/OEM、DNS 防泄露默认开启评估；可选定时刷新/到期提醒；TikTok “附近”、实体相机二维码、Android 13 以下系统语言；日本线路出口健康守护仍未实现且用户未确认。

### 25.5 收尾

- 发布 v0.14.0：提交、tag `v0.14.0`、GitHub Release（APK + SHA256SUMS + `RELEASE_NOTES_v0.14.0.md`）；CI 与 release workflow 需核对。
- 收尾：测试机恢复锁屏/输入法/系统状态、停止 VPN/强停应用；清理 `.tmp` 快照与 `V:`；停 Gradle daemon；保留 `D:\dsh-gradle-home` 缓存与 `dist/` APK；仓库 clean。

## 26. 2027-01-02 v0.15.0：城市选择、日本/美国出口健康守护、对话增强与隐私验证

### 26.1 用户所列 P1/P2 遗留核对

| 项目 | v0.15.0 后状态 | 证据/边界 |
|---|---|---|
| 对话增强失败/超时/“直接发送原文”故障注入 | **已实现并补强** | v0.8.0 起非英语增强失败可“直接发送原文”；v0.15.0 增加 HTTP 503/空结果故障注入测试（`OpenAiClientTest` 新增 1 项）、内联错误 + 重试/直接发送 + `liveRegion`。超时共用同一失败路径，未单独注入超时；真实模型取消/重试未在真机逐项触发。 |
| 增强取消/重试 | **已实现** | `MainViewModel.cancelChatEnhance` 取消协程；失败内联显示“重试增强/直接发送原文”；聊天增强中显示“取消”按钮（真机未用真实模型触发）。 |
| 可选关闭 & 文案无障碍 | **已实现（基本）** | `enhancePromptBeforeSend`（DataStore `enhance_prompt_before_send`，默认开）设置页开关；可见文案/按钮，增强进度与错误 `liveRegion = Polite`；未做 TalkBack 全量审计。 |
| 远程 rule/proxy provider 可达性与嵌套策略组 | **已实现（有边界）** | v0.11.0 设置页 Provider 状态/刷新与嵌套组“（组）”说明；当前配置无外部 provider/嵌套组，真实远程刷新未真机验证。 |
| TikTok 缓存清理引导 | **v0.15.0 已实现** | 解锁页“TikTok 缓存清理引导”三步弹窗（只清缓存、不清数据、打开应用详情）；最终包真机弹窗显示 3 步、包名和按钮。 |
| 诊断卡 TikTok 命中规则/当前节点延迟 | **已实现** | v0.10.0 TikTok 连接诊断（规则/链路/进程）与当前节点延迟；已真机验证。 |
| 可选设备指纹实验（默认不伪造） | **按既有口径实现** | v0.12.0 只读设备指纹快照 + 可选语言/地区/时区对齐；未伪造 Build.MODEL/FINGERPRINT。 |
| 多 OEM 矩阵 | **已实现文档+应用内自检** | v0.14.0 矩阵/`OemCompatibility`/设置页卡；真机仅 Xiaomi，其他 OEM 未实测。 |
| RegionViewModel 拆分与 Compose/Robolectric 测试 | **部分完成** | v0.14.0 抽出 `RegionConsistencyEvaluator` 纯逻辑并单测；`RegionViewModel` 仍依赖 Android，完整依赖注入/拆分与 Compose/Robolectric UI 测试未完成（保留后续）。 |

### 26.2 变更

- `region/data/TargetCities.kt`（新增）：`TargetCity` 与策展城市表（US 10、JP 5、GB/CA/AU/DE/FR 各 5、IT/ES/KR/TW 各 4、CN 5）；`forProfile(profile, allowPresets, includeOwnCity)`、`selected`、`apply`。自定义档案保留自身城市（`OWN-<code>`）并可在同国家码下选择主要城市；仅改参考坐标/时区，其他档案字段不变。
- `data/SettingsStore.kt`：新增 `targetCityId`（`target_city`）、`exitHealthGuardEnabled`（`exit_health_guard`，默认 true）、`enhancePromptBeforeSend`（`enhance_prompt_before_send`，默认 true）及 setter。
- `region/RegionViewModel.kt`：`RegionUiState.targetCityId`、`RegionSettingsView.targetCityId`；settings 流对目标档案应用城市、mock GPS 恢复应用城市；`setTargetCity(cityId)`；切换国家/保存自定义档案清空 `targetCityId`；自定义档案城市逻辑按上。
- `ui/screens/RegionScreen.kt`：目标卡新增“参考城市（定位 / 时区）”下拉（含自定义档案）；缓存引导弹窗三步 + 包名 + 打开应用信息/关闭；一致性评估继续使用 `RegionConsistencyEvaluator`。
- `region/data/TargetCountryProfiles.kt`：`CountryExitPlanner.plans(...)` 返回根组与嵌套 select 子组的全部同国候选切换计划；原有 `plan` 委托首个。
- `region/data/ExitHealthGuard.kt`（新增）：纯 `ExitGuardDecision`/`resolveLeaf`/`candidateLeaves`/`decide`；阈值 1500 ms、最多 5 候选；当前同国健康保持、否则最低延迟同国、否则 REJECT TikTok。
- `core/ClashConfig.kt`：`RuntimeConfigBuilder.forVpn(..., rejectTikTokDomains: List<String> = emptyList())`；为真时在最前插入各 `DOMAIN-SUFFIX,<domain>,REJECT`，再是 IPv6 REJECT，原始配置不变。
- `vpn/VpnRuntime.kt`：`ExitGuardStatus` 流与 `@Volatile exitGuardRejectTikTok`。`vpn/VergeVpnService.kt`：VPN 运行后启动 30 秒守护协程；查询 proxies、最多 5 个 `testDelay`（3 秒）、`changeProxy`、必要时热重载；`reloadProxy` 增加 pending 队列；目标码解析支持自定义档案（按档案两位国家码）并用内置 JP/US profile 匹配节点；状态写 `VpnRuntime.exitGuardStatus`；start/stop 清理状态；通知/channel 逻辑不变。
- `ui/MainViewModel.kt`/`UiState.kt`：收集 `exitGuardStatus`；`setExitHealthGuardEnabled`（关闭时清 flag 并 reloadIfRunning）；`enhanceChatPrompt` 保存 job、内联 `enhanceError`、`cancelChatEnhance`、`clearEnhanceError`、`setEnhancePromptBeforeSend`。`OpenedProfile.enhanceError`。
- `ui/screens/ChatScreen.kt`：设置开关驱动 `needsEnhance`；增强中“取消”；内联错误 + “重试增强/直接发送原文”；失败输入 `liveRegion`；关闭增强提示文案。
- `ui/screens/SettingsScreen.kt`：API 卡新增“非英语输入先增强为英文”开关；网络隐私卡后新增“目标出口健康守护（日本 / 美国）”开关与实时状态。
- `ui/i18n/UiTranslations.kt`：补城市名与守护/增强/缓存引导文案；每语言 1213 条（源模板 1200 条 + 旧键）；关键文案人工校对，其余机器初稿。
- `docs/OEM_COMPATIBILITY.md` 保持；新增 `docs/EXIT_HEALTH_GUARD.md`；`docs/NETWORK_LEAK_AUDIT.md` 追加第 7 节（DNS 默认策略决策）；README/ACC/ROADMAP/SHA256SUMS/`RELEASE_NOTES_v0.15.0.md` 更新。

### 26.3 自动化测试与构建

- 单测 **23 套件 128 项，0 失败/错误/跳过**。新增/增强：
  - `TargetCitiesTest` 4 项：US 10 城市含 NY/LA；仅参考时区/坐标变化；未知国家/城市回退；自定义 US 档案保留自身城市并可切换 LA。
  - `ExitHealthGuardTest` 5 项：候选计划/嵌套组；健康同国保持；不健康或第三国切换最低延迟；无健康节点（JP/US）只 REJECT；嵌套/环解析。
  - `RuntimeTikTokRejectTest` 2 项：REJECT 只进运行时副本且原配置不变；不激活不加规则。
  - `OpenAiClientTest` 新增 1 项：HTTP 503/空内容触发增强失败路径；`UiTranslatorTest` 新增 1 项：缓存引导多行翻译。
- 最终 `:app:testDebugUnitTest :app:assembleRelease` 成功（2 分 08 秒）；APK **76,909,871 字节**，SHA-256 `d18d19eb86951ba85f41764c24a5e307522cd9b81df74ce00681418ff2ac8996`；versionCode 18 / 0.15.0；`apksigner` 证书不变；无新增权限/依赖；GeoData 大小仍为 country.mmdb 7,671,268 / geoip.dat 16,876,236 / geosite.dat 4,410,457 字节，system-locale.dex 2,704 字节。
- 发布前敏感信息扫描无命中。

### 26.4 真机验证（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 安装 versionCode 18 成功。解锁页（自定义 US 档案，城市 New York → Los Angeles）显示 `America/Los_Angeles` 与 `34.0522, -118.2437`；恢复城市回 New York。未重新点“应用目标国家”做系统时区/GPS 写入复测。
- 设置页显示“非英语输入先增强为英文”开关与长说明；显示“DNS 防泄露（实验）”卡；显示“目标出口健康守护（日本 / 美国）”开关与状态。
- 出口守护：自定义 US 档案、规则模式、VPN 运行时，设置页状态显示 `守护中 · 当前出口 🇺🇸美国01- Netflix丨OpenAI · 772 ms`。无健康同国节点的 REJECT 分支本轮未在真机强制触发（由 `ExitHealthGuardTest` 与 `RuntimeTikTokRejectTest` 覆盖）。
- 缓存清理引导：最终包弹窗完整显示 3 条步骤、`当前包：com.ss.android.ugc.trill…`、`关闭`、`打开应用信息`（真机中间构建曾只显示末尾；通过拆分短步骤后最终包显示完整）。
- 网络隐私（v0.15.0 构建运行时代码）：VPN 运行时 `ip -6 route get 2001:4860:4860::8888` → `tun0`；IPv4 gstatic 204；example.com 域名 200；IPv6 curl 失败/TLS connect error（与 REJECT 一致）。测试后停止 VPN/强停应用，tun0/7890/app pid=0。
- 收尾：恢复锁屏、Sogou、系统语言中文 `zh-Hans-CN`、时区 Asia/Shanghai、自动时区开、TikTok 应用语言清空、mock GPS 0、界面语言跟随系统；仓库 clean。系统语言由外部测试设为 en-US 后恢复为 zh-Hans-CN（`cmd locale set-device-locale`），与旧记录 zh-CN 的 BCP-47 表示不同，仍为中文。

### 26.5 DNS 默认策略决策

- **`dnsLeakGuard` 保持默认关闭（opt-in）**。理由：无 root/tcpdump 证据；开启会覆盖显式 DNS 并依赖目标组/1.1.1.1 可达；`default-nameserver` 引导仍直连；纯 IPv6/其他 OEM 未验证。详见 `NETWORK_LEAK_AUDIT.md` 第 7 节。要求在抓包、纯 IPv6、其他 OEM 回归后再评估默认开启。

### 26.6 未验证 / 限制

- 真机只 Xiaomi 13 Ultra/Android 17；其他 OEM、纯 IPv6 网络、真实 tcpdump 抓包未完成。
- 城市切换未在真机再次执行整机时区/GPS 写入；出口守护 REJECT 分支未真实机触发；增强取消/重试/超时未用真实模型逐项测试；DNS 防泄露开启后的 DoH 实际出口仍未抓包。
- 出口守护范围限 JP/US、规则模式，健康标准为 generate_204 ≤1500 ms，候选最多 5，REJECT 仅域名规则；守护循环依赖 App 进程；自定义档案节点匹配在守护中改用内置 JP/US 档案。
- `RegionViewModel` 完整拆分/依赖注入、Compose/Robolectric UI 测试仍未完成；多 OEM 真机、TikTok “附近”、实体相机二维码、Android 13 以下系统语言、可选定时刷新/到期提醒仍待后续。

### 26.7 收尾

- 发布 v0.15.0：提交、tag、GitHub Release（APK + SHA256SUMS + `RELEASE_NOTES_v0.15.0.md`）；CI 与 release workflow 需核对。
- 收尾：清理 `.tmp` 快照与 `V:`；停 Gradle daemon；保留 `D:\dsh-gradle-home` 与 `dist/` APK；仓库 clean。

## 27. 2027-01-02 v0.16.0：城市应用端到端验证与超时故障注入

### 27.1 变更

- 本版**没有修改运行时功能代码**；仅新增测试、版本号与文档。
- `OpenAiClientTest`：`MiniHttpServer` 支持延迟响应（`MiniResponse.delayMs`）；新增 `/slow/chat/completions`（延迟 1200ms）；新增 `completeTextTimeoutMapsToReadableFailure`：
  - 用 `OkHttpClient`（connect 2s / write 2s / read 200ms / call 3s，不重试）构造 `OpenAiClient`；
  - 对延迟端点调用 `completeText`，断言失败、错误信息含“超时”、不含 API Key、耗时 <1000ms（不等待 1200ms 响应）；
  - 覆盖 `OpenAiClient.execute` 的 `SocketTimeoutException` → “请求超时”映射，以及 `OpenAiClientException` 脱敏。
- 其他：`app/build.gradle.kts` versionCode 18→19 / versionName 0.15.0→0.16.0；README、ACC 7.18/7.19/27、ROADMAP、`release/RELEASE_NOTES_v0.16.0.md`、`release/SHA256SUMS` 更新。

### 27.2 城市 → 应用目标国家 → 整机时区 / 模拟 GPS 端到端（Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0）

- 特权服务通过“Start privileged services”启动为 ADB shell 身份（UID 2000）；目标国家 US 档案；目标城市下拉当前 **Los Angeles**，配套卡片显示 `America/Los_Angeles`、`34.0522, -118.2437`。
- 点击“应用目标国家（sync device with VPN exit）”，等待同步完成后读取：
  - `getprop persist.sys.timezone` → `America/Los_Angeles`；
  - `settings get global auto_time_zone` → `0`（关闭自动时区，避免网络时间改回）；
  - `settings get system system_locales` → `en-US`；TikTok 应用语言 `en-US`（均为 US 档案目标值；本轮未开启整机语言实验）；
  - `dumpsys location`：
    - `gps provider [mock]`（user 0）：`last location=Location[gps 34.052200,-118.243700 hAcc=30.0 ... mock]`；
    - `network provider [mock]`：`last location=Location[network 34.052200,-118.243700 hAcc=50.0 ... mock]`；
- 在参考城市下拉切回 **New York**（卡片显示 `America/New_York`、`40.7128, -74.006`），再次点击“应用目标国家”，等待完成后读取：
  - `persist.sys.timezone` → `America/New_York`；
  - `auto_time_zone` → `0`；system/TikTok locale 仍 `en-US`；
  - `gps provider [mock]`（user 0）→ `Location[gps 40.712800,-74.006000 ... mock]`；
  - `network provider [mock]` → `Location[network 40.712800,-74.006000 ... mock]`。
- 结论：城市选择确实进入现有目标同步链路；整机时区与 gps/network mock 提供者坐标随所选城市变化，并能在切回 New York 后恢复。此前 v0.15.0 未做的“应用目标国家”端到端补测完成。
- 真机证据文件在主机 `.tmp/dl`（未提交）：`ui-v0160-*`、`v0160-loc-la.txt`、`v0160-loc-ny.txt`、`v0160-package.txt`。

### 27.3 自动化测试与构建

- `OpenAiClientTest` 10→11 项，全量 **23 套件 129 项，0 失败/错误/跳过**。
- `:app:testDebugUnitTest :app:assembleRelease` 成功（3 分 12 秒）；APK **76,909,871 字节**（与 v0.15.0 相同），SHA-256 `a9fd7e3e63dec95a31c237f10a88e9908d012663e754d26489f978b2c46c6c08`；versionCode 19 / 0.16.0；`apksigner` 证书不变；无新增权限/依赖；GeoData 大小不变。
- 已安装到测试机确认 versionCode 19 / versionName 0.16.0；本轮未重新跑全套用户流程（运行时与 v0.15.0 相同）。
- 发布前扫描无真实订阅 URL/API Key/token。

### 27.4 未验证 / 限制

- 城市应用仅验证 Xiaomi 13 Ultra/Android 17；其他 OEM、双 SIM、整机语言同步、GPS 消费端真实定位刷新未在本轮重复验证。
- 超时为本地延迟 HTTP + 短 readTimeout 的 JVM 故障注入，不是实际模型服务超时；测试服务器延迟 1200ms，断言超时 <1s。
- 既有 v0.15.0 边界仍在：无 root/tcpdump、纯 IPv6/其他 OEM 隐私验证未完成；出口守护 REJECT 分支未真机强制；`RegionViewModel` 构造注入/拆分与 Compose/Robolectric 测试已在 v0.17.0 完成（见第 28 节）。
- 设备当前状态（完成端到端后）：US 目标、New York 城市、整机 tz America/New_York、auto_time_zone=0、system/TikTok locale en-US、gps/network mock 40.7128,-74.006；特权服务运行。测试收尾时由后续 v0.17.0 回归再恢复环境。

### 27.5 收尾

- 发布 v0.16.0：commit `c8ca85d`、tag `v0.16.0`、GitHub Release（APK + SHA256SUMS）；Android CI（2m57s）与 Release workflow（39s）均成功。
- v0.17.0 紧接着完成（RegionViewModel 构造注入/工厂、纯对象/UI 组件拆分、Compose/Robolectric 测试与真机回归），见第 28 节。


## 28. 2027-01-02 v0.17.0：RegionViewModel 依赖注入/拆分与 Robolectric/Compose UI 测试

### 28.1 实现范围

- `RegionViewModel` 从 `AndroidViewModel` 改为 `ViewModel`，构造函数注入 `VergePocketApp` 与 `SettingsStore`（默认取 `app.container.settingsStore`）；新增 `RegionViewModelFactory : ViewModelProvider.Factory`，`RegionScreen` 使用 `viewModel(factory = remember(appContext) { RegionViewModelFactory(appContext) })`。保留显式工厂以继续使用现有 DataStore/特权后端初始化路径。
- 新增纯对象 `RegionTargetResolver`：`resolve(targetCountry, customTargetProfile, targetCityId)` 统一内置/自定义目标档案 + `TargetCities` 主要城市解析；`countryCode(...)` 解析自定义档案两位国家码。解锁页初始目标映射、模拟 GPS 恢复和 `VergeVpnService` 出口守护国家码均复用。
- 新增纯对象 `RegionSyncMessages`：抽出 14 类目标同步/恢复报告文本（目标头、服务未运行、Binder 不可用、操作繁忙、指纹说明、恢复原语言、SIM 结果/运营商说明等）。
- 新增 Compose 组件 `ui/RegionControls.kt`：`RegionCityPicker`（参考城市下拉与说明）和 `ExitGuardCard`（出口健康守护卡：开关、说明、守护中/REJECT/等待/关闭状态）；解锁页与设置页复用。
- **保留边界**：特权服务轮询/配对与 SIM/时区/系统语言/TikTok/定位/模拟 GPS 的具体同步仍由 `RegionViewModel` 协调，未进一步拆成多个服务类；本版 DI 覆盖 App 与 SettingsStore，及上述纯对象/组件。

### 28.2 新增测试

- `RegionTargetResolverTest` **5 项**：内置 US+洛杉矶与 JP+大阪、默认城市与未知城市回退、自定义档案保留身份并可叠加主要城市、未知国家/非法自定义档案返回 null、内置/自定义国家码。
- `RegionSyncMessagesTest` **4 项**：目标头国家/时区/locale；服务/恢复错误文案；SIM 空、应用/失败与运营商说明；指纹说明保留真机 Build 原值与目标语言。
- `RegionControlsUiTest` **3 项**（`@RunWith(RobolectricTestRunner)`、SDK 35、`@GraphicsMode(NATIVE)`、Compose `createComposeRule`）：
  - 打开城市下拉并点击“纽约”，断言选择回调收到“纽约”；
  - 渲染守护卡（当前出口“日本01”、620ms），断言状态文本，点击 Switch 回调 false；
  - 渲染 REJECT 状态，关闭后断言显示“状态：已关闭”。
- 测试依赖：`testImplementation(platform(androidx.compose.bom))`、`androidx.compose.ui:ui-test-junit4`、`org.robolectric:robolectric:4.16.1`、`debugImplementation(androidx.compose.ui:ui-test-manifest)`；`testOptions.unitTests.isIncludeAndroidResources=true`。Robolectric 首次运行耗时约 15.6s，本轮新增测试均在本地 JVM 执行。
- CI 稳定性：把 Robolectric 运行时 `org.robolectric:android-all-instrumented:15-robolectric-13954326-i7` 作为 Gradle 依赖预解析并复制到构建目录，测试启用 `robolectric.offline=true` + `robolectric.dependency.dir`，避免 GitHub Runner 运行时经 MavenArtifactFetcher 二次下载（首轮 CI 因此失败，修复后通过）。本地将 `~/.m2` 中该 artifact 暂时移走后，`RegionControlsUiTest` 3/3 仍通过。
- 总计 **26 套件 / 141 项，0 失败/错误/跳过**（v0.16.0 的 23/129 + 12 项）。

### 28.3 构建与打包校验

- `:app:testDebugUnitTest :app:assembleRelease` 成功（5 分 08 秒）。
- APK **76,912,971 字节**；SHA-256 `d13ee19b27361389efbfa02d548605c68b489d114ee3abf616c6903c093a64e5`；versionCode 20 / versionName 0.17.0；`apksigner` 证书不变；无新增运行时权限。
- GeoData 保持：`country.mmdb` 7,671,268 / `geoip.dat` 16,876,236 / `geosite.dat` 4,410,457 字节；`system-locale.dex` 2,704 字节。
- 发布前敏感信息扫描无真实订阅 URL/API Key/token/keystore 密码；`release/SHA256SUMS` 已更新。

### 28.4 Xiaomi 13 Ultra 真机回归

环境：Xiaomi 13 Ultra / Android 17 / SDK 37 / HyperOS 4.0.2.0 / 1080x2400；覆盖安装 versionCode 20 / versionName 0.17.0 成功。内嵌特权服务通过解锁页启动，UID 2000（ADB shell）。测试时系统/应用语言为 en-US，解锁页与设置页显示英文；系统语言恢复后应用跟随系统中文。

1. **新 ViewModel 工厂与解锁页**：覆盖安装启动后进入“解锁”页，正常显示目标卡片与参考城市下拉，无崩溃（替代原先的 `viewModel()` 无参工厂路径）。
2. **New York → Los Angeles**：打开 `RegionCityPicker` 下拉并选 Los Angeles（英文 UI 中城市名由显示层词典本地化，底层仍存中文 `洛杉矶` / `US-LAX`），卡片显示 `Time zone America/Los_Angeles`、`Reference coordinates Los Angeles (34.0522, -118.2437)`。
3. **应用目标国家（洛杉矶）**：点击“Apply target country (sync device with VPN exit)”并等待约 16s，ADB 回读：
   - `getprop persist.sys.timezone` = `America/Los_Angeles`；
   - `settings get global auto_time_zone` = `0`；
   - `dumpsys location`：`gps provider [mock]` last location `Location[gps 34.052200,-118.243700 hAcc=30.0 ... mock]`；`network provider [mock]` last location `Location[network 34.052200,-118.243700 hAcc=50.0 ... mock]`；
   - `system_locales=en-US`、`cmd locale get-app-locales com.ss.android.ugc.trill` = `[en-US]`（未开启系统语言自动切换，TikTok 应用语言保持目标值）。
4. **Los Angeles → New York 并应用**：下拉切回 New York 并再次点击应用，回读：
   - `persist.sys.timezone` = `America/New_York`；
   - `auto_time_zone` = `0`；
   - gps mock `40.712800,-74.006000 hAcc=30.0 mock`；network mock `40.712800,-74.006000 hAcc=50.0 mock`；
   - system/TikTok locale 仍 `en-US`。
5. **设置页拆分卡**：设置页显示 `TARGET EXIT HEALTH GUARD (JAPAN / US)`、说明文本与 `Status: guarding · current exit 🇺🇸美国01- Netflix丨OpenAI · 739 ms`（英文 UI，由 `ExitGuardCard` 渲染），无崩溃。
6. **收尾**：恢复系统语言 `zh-Hans-CN`、时区 `Asia/Shanghai`、`auto_time_zone=1`、TikTok 应用 locale 清空 `[]`、移除 gps/network 测试提供者；强停应用后 `pidof` 为空、`tun0` 不存在、7890 无监听；`locksettings set-disabled false`；输入法 Sogou。

真机证据文件（主机 `.tmp/dl`，未提交）：`ui-v0170-*`、`v0170-loc-la.txt`、`v0170-loc-ny.txt`、`v0170-loc-clean.txt`、`v0170-package.txt`。

### 28.5 未验证 / 限制

- Compose/Robolectric 测试是**组件级**，用固定输入状态测 `RegionCityPicker` 与 `ExitGuardCard` 渲染/回调；未覆盖完整 `RegionScreen`、真实 `RegionViewModel` 状态机、DataStore、Shizuku 后端或工厂创建。工厂+新 UI 路径由上述真机解锁页/设置页回归验证。
- Robolectric SDK 35 NATIVE 图形模式与真机 Android 17 渲染并非等价；未做 TalkBack、字体缩放、深浅主题逐项视觉审计。
- `RegionViewModel` 仍为特权同步流程协调者，未拆分为多个服务类；不宣称“完全模块化”。
- 既有边界不变：无 root/tcpdump，DNS/DoH 实际出口、纯 IPv6、其他 OEM 未验证；出口守护 REJECT 分支未真机强制；真机仅 Xiaomi 13 Ultra / Android 17。
- 城市切换与应用只在上述设备、US 档案与 en-US 系统语言下回归；其他 OEM、双 SIM、整机语言自动切换未在本轮重复验证。
