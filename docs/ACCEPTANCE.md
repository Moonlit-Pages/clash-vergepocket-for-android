# 验收与验证记录

本文件区分三类结论：

1. **已在本环境验证**：通过命令/测试实际执行并有结果。
2. **已实现但仅通过编译**：代码完整、能打进 APK，但缺少运行时证据。
3. **未实现/不在范围**：见 README 的已知限制。

## 1. 验证环境

- Windows 11（x64），Eclipse Temurin JDK 17.0.21.1。
- Android SDK Platform 35、Build-Tools 35.0.0、Platform-Tools。
- Gradle 8.14.3（Wrapper 固定），AGP 8.12.2，Kotlin 2.2.10。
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

结果：**42 项测试，0 失败，BUILD SUCCESSFUL**。

| 测试类 | 数量 | 主要断言 |
| --- | --- | --- |
| `ConfigValidatorTest` | 12 | 合法示例零错误；未闭合引号/重复键/顶层列表报语法错误；端口与模式/布尔/日志类型错误；代理缺少 server/password；重名节点；未知成员；策略组循环；规则格式与目标；缺失 section 只警告；缺少 MATCH 警告 |
| `ConfigEditingTest` | 5 | 节点增/改/重命名/删；删除被引用节点导致校验失败；策略组与规则增删改/移动后引用校验；未知顶层字段往返保留；运行时副本移除 `tun`/控制端口/secret 并补 DNS、强制 IPv6=false，原配置不被改写 |
| `ConfigMergerTest` | 6 | 按名称合并与保留手动项；不重复追加规则；替换删除缺失项；摘要计数；相同配置摘要为空；手动改动与 AI 草稿合并及顶层覆盖语义 |
| `AiProtocolTest` | 6 | JSON 与代码围栏解析；YAML 为 null；拒绝非 JSON/非字符串 YAML/空答案；系统提示包含 JSON 协议与当前配置；历史压缩并把提案编码给模型、过滤错误消息 |
| `OpenAiClientTest` | 7 | 对本地假 HTTP 服务验证 `/v1/chat/completions` 请求路径、Bearer 头、模型/流式/消息体；完整 `/chat/completions` 不重复追加；HTTP 401 错误脱敏与长度限制；`/models` 解析排序；HTTPS/本机 HTTP 策略；拒绝公网明文/带凭据/带查询的 URL；空 key/model/messages 在联网前失败 |
| `ConfigRepositoryTest` | 6 | 首次生成有效默认配置且幂等；创建/读取/写入/重命名/删除；历史备份裁剪为最近 10 份；对话记录裁剪为最近 60 条；`sourceUrl` 仅本地元数据且写入时保留；非法名称/超大 YAML 被拒绝 |

**没有自动覆盖的部分**：Android Keystore 真机加解密往返、DataStore 实际读写、Compose 组合与交互、SAF 文件选择、OkHttp 对真实服务商的 TLS/响应、Mihomo AAR 的 JNI 加载、VpnService/TUN、通知、开机广播。它们在单元测试中要么被桩替代，要么属于平台层。

## 3. APK 构建与静态检查（已实际执行）

```bash
./gradlew :app:assembleDebug :app:assembleRelease --console=plain
$ANDROID_SDK/build-tools/35.0.0/aapt2 dump badging app/build/outputs/apk/debug/app-debug.apk
$ANDROID_SDK/build-tools/35.0.0/apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
```

已确认：

- `compileSdk=35`、`targetSdk=35`、`minSdk=26`；application label `VergePocket`。
- 权限：`INTERNET`、`ACCESS_NETWORK_STATE`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_SPECIAL_USE`、`POST_NOTIFICATIONS`、`RECEIVE_BOOT_COMPLETED`。没有外部存储、联系人、定位、读取全部包等额外权限。
- `VpnService` 声明 `BIND_VPN_SERVICE`、`exported=false`、`foregroundServiceType=specialUse`，带 `PROPERTY_SPECIAL_USE_FGS_SUBTYPE` 说明；`BootReceiver` 只监听 `BOOT_COMPLETED` 与 `MY_PACKAGE_REPLACED`。
- APK 原生库：`arm64-v8a` / `armeabi-v7a` / `x86_64` 的 `libclash.so`、`libmihomo-jni.so`；没有 32 位 x86 的 `libclash.so`。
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

- Release APK：`vergepocket-0.1.0-release.apk`；大小 155,926,871 字节。
- Release SHA-256：`35ad743494d9bfcbd544dbd68aae39b16345ad4faedf991428f9605d6693ca4e`。
- Release 签名校验：`apksigner verify --verbose --print-certs` 返回 `Verifies`；v2 scheme = true（v1/v3 未使用），单签名者。
- 签名证书 DN：`CN=VergePocket, OU=Android, O=Moonlit-Pages, L=Shanghai, C=CN`；证书 SHA-256：`1BF32F0EDD17B8AA667DE1A3F5F656F4899FE5F6868DD31E1054A3467A704634`。
- Debug APK（非发布附件）：160,611,053 字节；SHA-256 `f60587e1b3fd64f0444caae83ed23b3b245018f3fe9b360a74a3b69ef8e487e1`。
- 校验文件：[release/SHA256SUMS](../release/SHA256SUMS)。Release APK 作为 GitHub Release 附件上传，不提交到 Git（避免仓库体积过大）。
- Release 页面：<https://github.com/Moonlit-Pages/vergepocket/releases/tag/v0.1.0>；仓库：<https://github.com/Moonlit-Pages/vergepocket>。
