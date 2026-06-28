# RustDesk Java 重写设计

## 目标

本项目是 RustDesk Direct IP 远程桌面流程的 Java 重写原型。首个支持的部署目标是企业 LAN 场景：操作员通过已知主机 IP 直接连接目标机器，不依赖 RustDesk ID server、relay server 或 NAT traversal。

本重写按 Java-only 小模块拆分，让远程桌面链路中的每一部分都可以在没有 native library 的情况下测试：

- Direct IP handshake 和 TCP transport
- 加密远程桌面 frame transport
- screen、input、clipboard、file、audio 工作流
- Swing 桌面 UI 和 headless host service 入口
- macOS LaunchAgent 与 Linux systemd user-service 集成
- JDK-only 构建和打包脚本

已实现能力、证据归属和剩余项目级缺口记录在 `docs/implementation-status.md`。最终审计证据映射记录在 `docs/project-completion-evidence-map.md`。

## 架构

包边界、wire message 形态和 Host/Client 数据流详见
`docs/protocol-and-module-design.md`。
RustDesk 源码区域 parity 和 intentional non-parity 详见
`docs/rustdesk-parity-map.md`。
Direct IP authentication、frame encryption、allowlist、输出脱敏和安全限制详见
`docs/security-and-access-control.md`。

### Application Layer

`com.rustdesk.rewrite.app` 负责进程入口和应用装配。

- `RustDeskJavaRewriteApp` 解析 CLI action，启动 Swing UI，运行 self-test，写入配置，并安装服务集成。
- `WorkspaceApplication` 装配 Swing UI、profile service、outbound session runner、Direct IP listener、incoming session registry 和 host session handler。
- `HeadlessHostService` 为 service manager 启动 Direct IP host mode，并在打开 listener 之前运行 host permission diagnostics。
- `DirectIpSelfTest`、`DirectIpWorkflowSelfTest` 和 `DirectIpRunnerWorkflowSelfTest` 提供逐层加深的本地 loopback 验证。

### Configuration 和 Profiles

`com.rustdesk.rewrite.config` 使用 Java properties 文件保存 host listener 设置。配置键对应 RustDesk 风格的 Direct IP 概念：

- `direct-server`
- `direct-access-port`
- `direct-access-token`
- `direct-access-allowed-profile-ids`

`com.rustdesk.rewrite.workspace` 保存 outbound connection profiles。每个 profile 包含 id、display name、Direct IP endpoint 和可选 access token。
`WorkspaceApplicationService.saveProfile()` 按 id 更新已有 profile，或按顺序追加新 profile。`deleteProfile()` 按 id 删除 profile，并在持久化更新后的列表前关闭匹配的 active session。

CLI 支持无人值守配置：

- `--save-profile`
- `--list-profiles`
- `--delete-profile`
- `--configure-direct-access`
- `--host-permission-check`
- `--host-permission-guide`
- `--ui-startup-smoke-test`
- `--deployment-readiness-check`
- `--write-lan-verification-template`
- `--verify-lan-verification-record`
- `--project-completion-audit`
- `--direct-workflow-host`
- `--direct-workflow-client`
- `--host-service`

### Direct IP Session Flow

Direct IP listener 由 `DirectAccessServer` 实现。

1. Client 打开到目标 host:port 的 TCP socket，并发送 client hello。
2. Host 使用 `DirectSessionHandshake` 解析 hello。
3. `DirectAccessAuthenticator` 校验可选 access-token HMAC proof。
4. 可选 authorization 和 profile allowlist 检查运行。
5. Host 发送 peer accepted response。
6. 如果配置了 access token，双方用 `SecureRemoteSessionHandle` 包装 session。
7. 远程桌面消息通过 `RemoteDesktopChannel` 交换。

Direct IP self-tests 会通过 loopback socket 验证 handshake、protocol message exchange 和 host/client runner wiring。

对于两机 LAN 自动化，`--direct-workflow-host` 启动一个 one-client workflow listener，`--direct-workflow-client=<host:port>` 连接它。它们交换与 loopback workflow self-test 相同的 screen、input、clipboard、file、audio protocol messages，但网络路径是真实 LAN。这个检查在完整交互式远程桌面工作流被接受前，证明两台机器之间的 Direct IP transport 和 protocol 兼容性。成功运行会打印
`Direct IP workflow ... ok screen=true clipboard=true input=true file=true audio=true`，该输出应复制到 LAN verification record。

### Remote Desktop Workflows

远程桌面协议通过 length-prefixed byte stream 传输 `RemoteDesktopMessage` frame。

支持的 message type：

- `screen-frame`
- `input-event`
- `clipboard-text`
- `file-start`
- `file-chunk`
- `file-end`
- `audio-frame`

Host 侧工作流由 `RemoteHostSessionRunner` 协调：

- 从 `ScreenCaptureSource` 发布 screen frames
- 接收 input events，并通过 `RemoteInputController` 应用到本机
- 接收 clipboard text 到 `LocalClipboard`
- 通过 `RemoteClipboardSyncRunner` 发送本机 clipboard changes
- 把上传文件接收到配置的 download directory
- 在 audio input 可用时发送 captured audio frames

Client 侧工作流由 `RemoteScreenSessionRunner` 协调：

- 将 remote screen frames 渲染到 `WorkspacePanel`
- 通过绑定的 UI actions 发送 local input 和 file uploads
- 接收 remote clipboard text 和 file downloads
- 在 `AudioOutput` 可用时播放 audio

### UI 和 Service Modes

启动、服务安装、endpoint 检查和排障流程详见 `docs/operations-runbook.md`。
启动证据边界和有边界的可见 UI 启动探针详见
`docs/startup-verification-guide.md`。
Swing UI 布局、profile 工作流、Direct IP 控件和远程桌面消息处理详见
`docs/ui-and-workflow-design.md`。

没有请求 CLI action 时，进程启动 Swing UI mode。该模式加载 profiles，允许编辑 profile，启动 outbound sessions，配置 Direct IP host settings，并显示 incoming session 状态。

`--ui-startup-smoke-test` 使用与 Swing UI mode 相同的 application assembly path，但替换为 immediate UI dispatcher，且不创建 `JFrame`。它初始化应用，验证 profiles 和 Direct IP runtime state 能加载，然后关闭资源，让 packaged jar startup 可以在不打开桌面窗口的情况下测试。

`--deployment-readiness-check` 为真实 LAN 测试生成本地 preflight report。它汇总 profile count、Direct IP host settings、UI startup smoke-test 状态和 Direct IP loopback handshake 状态。Access token 只报告 configured/not-configured，不打印 token 值。

`--write-lan-verification-template=<path>` 写入项目级验收所需的 Markdown evidence template。模板记录 Host/Client 机器信息、preflight command output、endpoint handshake evidence，以及 screen rendering、remote input、clipboard、file transfer、audio 的手工 workflow 结果。该模板应在真实两机 LAN 测试期间填写，并随 release evidence 保存。

`--verify-lan-verification-record=<path>` 验证已填写的 evidence record。它拒绝空模板，要求 host/client details，要求所有 preflight command output 都有摘要，要求所有 completion checklist items 都被勾选，并要求每个 workflow row 标记为 `PASS` 或 `ACCEPTED`。该命令是 completion gate；生成但未填写的模板不能作为项目级证据。

`--project-completion-audit=<lan-record>` 把 deployment readiness 和 LAN verification record validation 合成最终报告。只有本地 readiness 通过且已填写的 LAN evidence record 有效时，它才打印 `project-completion: ready`。

Headless host service mode 面向 launch agents 和 user services。虽然名字里有 headless，真实 host sessions 不能使用
`-Djava.awt.headless=true`；host 需要 AWT screen capture、input 和 clipboard 能力。Java headless mode 下，默认 host session handler 会显式失败，避免接受不可用 session。

`--host-permission-guide` 打印 macOS、Linux desktop sessions 和通用 Direct IP host 准备步骤。它补充 `--host-permission-check`：check 证明本地 capability 当前是否可用，guide 解释不可用时应修改什么。

## 构建和打包

项目只使用 JDK standard library。

打包细节、生成 artifact 布局、cleanup 行为、service installation artifacts 和 distribution exclusions 详见 `docs/packaging-and-distribution-design.md`。

- `scripts/test.sh` 编译 main/test sources 并运行所有 test entry points。
- `scripts/package.sh` 构建带 `Main-Class` manifest 的 `build/dist/rustdesk-java-rewrite.jar`。
- Maven metadata 用于标准 Java tooling，但仓库脚本是主要 no-dependency workflow。

Packaged jar 的 smoke test 覆盖：

- manifest entry point
- `--help`
- `--configure-direct-access`
- `--save-profile`
- `--list-profiles`
- `--delete-profile`
- `--host-permission-guide`
- `--ui-startup-smoke-test`
- `--deployment-readiness-check`
- `--write-lan-verification-template`
- `--verify-lan-verification-record`
- `--project-completion-audit`
- `--direct-workflow-host`
- `--direct-workflow-client`
- 对不可达 loopback endpoint 的负向 `--direct-connection-test` dispatch 检查
- Direct IP protocol workflow self-test
- Direct IP host/client runner workflow self-test

## 验证策略

测试分层、jar smoke coverage 和质量门禁详见 `docs/testing-and-quality-strategy.md`。

测试是带 `TestSupport` assertions 的普通 Java `main` classes。这样项目不依赖外部 test framework。

Socket-based tests 在 `scripts/test.sh` 中显式标记，可用下面命令跳过：

```bash
SKIP_SOCKET_TESTS=1 scripts/test.sh
```

完整验证需要 loopback TCP sockets，运行：

```bash
scripts/test.sh
```

真实两机 LAN 测试前，运行：

```bash
scripts/run.sh --deployment-readiness-check
scripts/run.sh --write-lan-verification-template=lan-verification.md
```

面向操作员的流程维护在 `docs/lan-verification-runbook.md`。它覆盖机器前置条件、Host/Client 命令、交互式 workflow checks 和最终证据处理。

然后在 serving machine 启动 Host，并从 Client machine 运行 endpoint connection test：

```bash
scripts/run.sh --host-service
scripts/run.sh --direct-connection-test=<host-ip>:21118 --direct-connection-token=<token-if-configured>
```

要在同一 LAN path 上做自动 protocol workflow check，运行：

```bash
# host machine
scripts/run.sh --direct-workflow-host --direct-access-port=22000 --direct-access-token=<token-if-configured>

# client machine
scripts/run.sh --direct-workflow-client=<host-ip>:22000 --direct-connection-token=<token-if-configured>
```

把观察到的命令输出和 workflow 结果填入 `lan-verification.md`。项目级完成要求该证据证明 Host 服务过真实 Client，并且 screen、input、clipboard、file transfer、audio 都在真实 LAN 上验证过，或被明确接受为 out of scope。Preflight 部分必须包含 readiness、host listener startup 和 client endpoint handshake 的观察输出摘要。

声明完成前先验证已填写证据：

```bash
scripts/run.sh --verify-lan-verification-record=lan-verification.md
scripts/run.sh --project-completion-audit=lan-verification.md
```

最终审计必须打印 `project-completion: ready`，才能报告 Java rewrite 项目级完成。

### 项目级证据矩阵

项目级完成是证据驱动的。本地 test suite 能证明 Java modules 和 packaged jar 行为，但不能证明真实 Host 服务过另一台物理机器。LAN record 是最后一步的权威证据。

| 要求 | 证据来源 | 通过信号 |
| --- | --- | --- |
| JDK-only build 和 unit coverage | `scripts/test.sh` | 命令成功退出 |
| Packaged jar entry point 和 CLI actions | `scripts/test.sh` jar smoke checks | Help 和 action smoke checks 通过 |
| 本地 Direct IP protocol 正确性 | Loopback tests 和 self-tests | Direct IP loopback 与 workflow tests 通过 |
| UI assembly 不开窗口也能启动 | `--ui-startup-smoke-test` | 命令成功退出 |
| Host 可以准备部署 | `--deployment-readiness-check` | 报告包含 `ui-startup: ok` 和 `direct-loopback: ok` |
| 真实 endpoint 在 LAN 上可达 | 已填写 LAN record preflight 部分 | Host listener 和 client handshake 结果有摘要 |
| 两机 protocol workflow 可用 | 已填写 LAN record automated workflow 部分 | Direct workflow 输出被复制进记录 |
| 交互式远控验收 | 已填写 LAN workflow evidence 表 | Screen、input、clipboard、file、audio 行为 `PASS` 或 `ACCEPTED` |
| 最终 release gate | `--project-completion-audit=<lan-record>` | 报告打印 `project-completion: ready` |

最终审计有意依赖已填写 LAN record，而不是从本地 self-tests 推断真实世界成功。这可以避免把 loopback-only 运行误认为项目级完成。

报告完成前，工作区还应通过：

```bash
java-rewrite/scripts/clean.sh
git diff --check
test ! -e java-rewrite/build
```

## 当前缺口

- Relay/NAT traversal 和 RustDesk ID server compatibility 未实现。
- UI 是 Swing，不是与 Flutter rewrite feature-equivalent 的版本。
- Access control 限于 Direct IP access tokens、authorization hooks 和 inbound profile allowlists。
- 真实 remote-host end-to-end validation 仍需在受限沙箱之外、至少两台机器上执行。
- Distribution 当前是 executable jar 加可选 user-service installation commands，不是 signed native installer 或 bundled runtime。
- OS-specific permission remediation 是 operator CLI guide，不是 native settings wizard。
- Audio 和 screen capture 使用 Java standard APIs，尚未针对 RustDesk 级 latency、codec efficiency 或 platform-specific capture paths 调优。

## 完成标准

最终证据清单维护在 `docs/release-readiness-checklist.md`；requirement-to-evidence 审计映射维护在 `docs/project-completion-evidence-map.md`。

Java rewrite 不能视为项目级完成，直到：

1. 从干净 checkout 运行 full local verification 通过。
2. Packaged jar 可以 save/list/delete profiles、configure host settings、run diagnostics，并启动 Swing UI。
3. 已填写 LAN verification record 证明 host service 接受并服务了另一台机器上的真实 remote client。
4. 同一份 LAN verification record 包含自动两机 Direct IP workflow 输出，并证明 screen、input、clipboard、file transfer、audio workflows 已在真实 LAN 上验证，或被明确接受为 out of scope。
5. 上述剩余缺口已被实现，或被明确接受为本次 release 的 out of scope，并且 LAN verification record 通过 `--verify-lan-verification-record`。
6. 最终 project-completion audit 打印 `project-completion: ready`。

在第 6 项由来自两台独立机器的 LAN record 支撑之前，本 rewrite 只能称为本地已验证，不能称为项目级完成。
