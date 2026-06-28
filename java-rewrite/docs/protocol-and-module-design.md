# RustDesk Java 协议与模块设计

本文在 `design.md` 的架构说明基础上，展开包边界、协议形态和验证归属。它描述的是
`src/main/java/com/rustdesk/rewrite` 下已经实现的 Java rewrite。
安全控制和限制另见 `security-and-access-control.md`。

## 包边界

| Package | 职责 | 关键类 |
| --- | --- | --- |
| `app` | 进程入口、CLI actions、应用装配、readiness checks 和 release evidence gates | `RustDeskJavaRewriteApp`, `WorkspaceApplication`, `HeadlessHostService`, `DeploymentReadinessCheck`, `ProjectCompletionAudit` |
| `config` | 以 Java properties 持久化 Direct IP host-listener settings | `DirectAccessSettings`, `FileDirectAccessSettingsRepository` |
| `workspace` | 已保存 Direct IP profiles 和面向 profile 的 application service | `WorkspaceProfile`, `WorkspaceProfiles`, `WorkspaceApplicationService`, `FileWorkspaceProfileRepository` |
| `protocol` | Wire framing、Direct IP hello 解析和远程桌面 message 序列化 | `ByteFrameCodec`, `DirectSessionHandshake`, `RemoteDesktopMessage` |
| `server` | Host 侧 Direct IP listener、authentication、authorization、session registry 和 host runner | `DirectAccessServer`, `DirectAccessController`, `DirectAccessAuthenticator`, `RemoteHostSessionRunner` |
| `session` | Client 侧 session startup、socket/session handles、secure frame wrapping 和 channel abstraction | `DirectTcpSessionStarter`, `SocketRemoteSessionHandle`, `SecureRemoteSessionHandle`, `RemoteDesktopChannel` |
| `screen` | Host screen capture abstraction 和 frame publishing | `ScreenCaptureSource`, `AwtScreenCaptureSource`, `ScreenFramePublisher` |
| `ui` | Swing client view、controller binding、incoming prompt 和 remote screen runner | `WorkspacePanel`, `WorkspaceController`, `RemoteScreenSessionRunner`, `SwingIncomingDirectSessionAuthorizer` |
| `input` | Remote input event model、sender/receiver 和 AWT input adapter | `RemoteInputEvent`, `RemoteInputSender`, `RemoteInputReceiver`, `AwtRemoteInputController` |
| `clipboard` | Local clipboard abstraction 和双向 clipboard sync | `LocalClipboard`, `AwtClipboard`, `RemoteClipboardSender`, `RemoteClipboardReceiver`, `RemoteClipboardSyncRunner` |
| `filetransfer` | File upload/download protocol helpers | `RemoteFileTransferSender`, `RemoteFileTransferReceiver`, `FileTransferFileNames` |
| `audio` | PCM audio frame model、JavaSound adapters 和 remote audio sender/receiver | `AudioFrame`, `JavaSoundAudioInput`, `JavaSoundAudioOutput`, `RemoteAudioSender`, `RemoteAudioReceiver` |
| `platform` | 面向 unattended host mode 的 OS service integration | `MacLaunchAgentAutostart`, `LinuxSystemdUserService` |
| `storage` | Atomic properties file writes | `AtomicPropertiesStore` |
| `net` | Direct endpoint parsing | `DirectAddress` |

## Direct IP 握手

本 Direct IP transport 有意避开 RustDesk ID servers、relay servers 和 NAT traversal，面向 LAN-focused rewrite。

```mermaid
sequenceDiagram
    participant Client as Client
    participant Host as Host
    Client->>Host: TCP connect to host:port
    Client->>Host: client hello
    Host->>Host: parse DirectSessionClientHello
    Host->>Host: verify optional token proof
    Host->>Host: run IncomingDirectSessionAuthorizer
    Host->>Client: accepted or rejected response
    alt token configured
        Client->>Client: wrap session with SecureRemoteSessionHandle
        Host->>Host: wrap session with SecureRemoteSessionHandle
    end
    Client<->>Host: RemoteDesktopMessage frames
```

Host 使用 `DirectAccessAuthenticator` 校验可选 HMAC-based token proofs。Token 值只作为配置输入；readiness reports 和 profile listing 只报告 configured/not-configured，不打印 token。

## Frame 和 Message 形态

所有 protocol payload 都通过 `RemoteSessionHandle` 以 length-prefixed byte frames 传输。`RemoteDesktopChannel` 位于 session handle 之上，交换带类型的 `RemoteDesktopMessage`。

支持的 remote desktop message types：

| Type | Producer | Consumer | Payload 含义 |
| --- | --- | --- | --- |
| `screen-frame` | host | client | Encoded screen image bytes 和 frame metadata |
| `input-event` | client | host | Mouse 和 keyboard event fields |
| `clipboard-text` | host 或 client | opposite peer | Plain text clipboard update |
| `file-start` | sender | receiver | File name 和 transfer metadata |
| `file-chunk` | sender | receiver | File content bytes |
| `file-end` | sender | receiver | Transfer completion marker |
| `audio-frame` | host | client | PCM audio frame bytes 和 format metadata |

File transfer 顺序是 `file-start`、零个或多个 `file-chunk` messages、然后 `file-end`。Receiver 应通过 `FileTransferFileNames` 拒绝 malformed names，并写入配置的 download directory。

## Host 运行流程

`WorkspaceApplication` 和 `HeadlessHostService` 都围绕 `DirectAccessController` 装配 host mode。

```mermaid
flowchart LR
    Settings["DirectAccessSettingsRepository"] --> Controller["DirectAccessController"]
    Controller --> Server["DirectAccessServer"]
    Server --> Auth["DirectAccessAuthenticator"]
    Server --> Authorizer["IncomingDirectSessionAuthorizer"]
    Server --> Handler["IncomingDirectSessionHandler"]
    Handler --> Runner["RemoteHostSessionRunner"]
    Runner --> Screen["ScreenCaptureSource"]
    Runner --> Input["RemoteInputController"]
    Runner --> Clipboard["LocalClipboard"]
    Runner --> Files["RemoteFileTransferReceiver"]
    Runner --> Audio["AudioInput"]
```

Host service mode 在打开 listener 前运行 permission diagnostics。它不能以
`java.awt.headless=true` 运行，因为 screen capture、input 和 clipboard workflows 依赖 AWT desktop capabilities。

## Client 运行流程

已保存的 `WorkspaceProfile` 驱动 outbound client sessions。Profile 包含 Direct IP endpoint 和可选 access token。Client 通过 `DirectTcpSessionStarter` 打开 socket，然后把已接受的 session 绑定到 `RemoteScreenSessionRunner`。

```mermaid
flowchart LR
    Profile["WorkspaceProfile"] --> Starter["DirectTcpSessionStarter"]
    Starter --> Handle["RemoteSessionHandle"]
    Handle --> Channel["RemoteDesktopChannel"]
    Channel --> Runner["RemoteScreenSessionRunner"]
    Runner --> View["WorkspacePanel / RemoteScreenView"]
    Runner --> Input["RemoteInputSender"]
    Runner --> Clipboard["RemoteClipboardReceiver"]
    Runner --> Files["RemoteFileTransferSender/Receiver"]
    Runner --> Audio["AudioOutput"]
```

Swing UI 保存 active sessions，使用户可以断开 profiles 或关闭 incoming sessions，而不需要重启进程。

## 错误处理规则

- 生产代码应通过类似 `Result` 的返回值、checked exceptions，或 CLI entry points 中明确的 `IllegalStateException` 边界暴露失败。
- 校验 readiness 或 release evidence 的 CLI actions 在 report 不完整时以非零状态失败。
- Access tokens 不得打印到 profile lists、readiness reports 或 project-completion reports。
- Host mode 在 Java headless mode 下 fail fast，而不是接受不可用的 remote sessions。
- LAN verification record 失败必须继续阻塞 project-completion，即使本地 loopback tests 通过。

## 验证归属

| 关注点 | 主要验证 |
| --- | --- |
| Properties persistence 和 profile operations | `scripts/test.sh` 中的 Java test entry points 和 jar smoke checks |
| Direct IP handshake 和 token proof | `DirectAccessServerTest`, `DirectAccessControllerTest`, `DirectTcpSessionStarterTest` |
| 本地 protocol message exchange | `DirectIpWorkflowSelfTest` |
| Host/client runner wiring | `DirectIpRunnerWorkflowSelfTest` |
| Swing app assembly | `WorkspaceApplicationTest` 和 `--ui-startup-smoke-test` |
| Packaged jar dispatch | `scripts/test.sh` jar smoke checks |
| Deployment readiness | `--deployment-readiness-check` |
| 真实两机验收 | 已填写 LAN verification record 加 `--project-completion-audit` |

本地测试是必要条件，但不足以证明项目级完成。真实 Direct IP 远程桌面验收仍然必须依赖两机 LAN record。
