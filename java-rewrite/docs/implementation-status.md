# RustDesk Java 实现状态

本文把已实现能力映射到代码归属、自动化验证和剩余证据缺口。阅读更深入的设计和 runbook 前，可以先把它作为快速审计索引。

最终 requirement-to-evidence 审计请看 `docs/project-completion-evidence-map.md`。
RustDesk 源码区域 parity 和 intentional non-parity 请看 `docs/rustdesk-parity-map.md`。

## 状态说明

- `Implemented`：代码已存在，并由本地测试或 jar smoke checks 覆盖。
- `Evidence-gated`：代码已存在，但项目级验收需要已填写的 LAN evidence。
- `Limited`：有意窄于 RustDesk 生产行为。
- `Not implemented`：不在当前 Java rewrite 范围内。

## 能力矩阵

| Capability | Status | Main code | Verification | Remaining evidence or gap |
| --- | --- | --- | --- | --- |
| JDK-only build 和 executable jar | Implemented | `scripts/package.sh`, `RustDeskJavaRewriteApp` | `scripts/test.sh` jar smoke | 本地 readiness 无剩余缺口 |
| CLI launch actions | Implemented | `RustDeskJavaRewriteApp` | `RustDeskJavaRewriteAppTest`, jar smoke | 本地 readiness 无剩余缺口 |
| Direct IP endpoint parsing | Implemented | `DirectAddress` | `DirectAddressTest` | 无 |
| Direct IP handshake | Implemented | `DirectSessionHandshake`, `DirectAccessServer`, `DirectTcpSessionStarter` | `DirectSessionHandshakeTest`, socket tests | 真实 endpoint 证明需要 LAN record |
| Access-token proof | Implemented | `DirectAccessAuthenticator` | `DirectAccessAuthenticatorTest`, socket tests | 未实现 token rotation 和 account policy |
| AES-GCM frame wrapping | Implemented | `SecureRemoteSessionHandle` | `SecureRemoteSessionHandleTest` | 仅在配置 token 时启用 |
| Profile allowlist | Implemented | `DirectAccessController` | `DirectAccessControllerTest`, app tests | 未实现更完整的 user/device policy |
| Profile storage | Implemented | `WorkspaceProfile`, `FileWorkspaceProfileRepository`, `WorkspaceApplicationService` | workspace tests, jar smoke | 已保存 token 依赖本地文件权限保护 |
| Direct IP host settings | Implemented | `DirectAccessSettings`, `FileDirectAccessSettingsRepository` | config tests, jar smoke | OS firewall 配置由操作员负责 |
| Swing desktop UI | Implemented | `WorkspacePanel`, `WorkspaceController`, `WorkspaceApplication` | UI/app tests, startup smoke, bounded visible startup probe | 不等同于 Flutter UI 的功能 parity |
| System tray integration | Implemented | `WorkspaceTrayController`, `AwtWorkspaceTrayIntegration` | `WorkspaceTrayControllerTest` | 依赖 AWT SystemTray 支持 |
| Screen capture/send/render | Evidence-gated | `AwtScreenCaptureSource`, `ScreenFramePublisher`, `RemoteScreenSessionRunner`, `WorkspacePanel` | screen/UI tests, workflow self-tests | 真实 screen workflow 需要 LAN record |
| Remote input | Evidence-gated | `RemoteInputSender`, `RemoteInputReceiver`, `AwtRemoteInputController` | input tests, workflow self-tests | 真实 input workflow 需要 LAN record 和 OS 权限 |
| Clipboard sync | Evidence-gated | `AwtClipboard`, `RemoteClipboardSyncRunner`, clipboard receivers/senders | clipboard tests, workflow self-tests | 真实 clipboard workflow 需要 LAN record |
| File transfer | Evidence-gated | `RemoteFileTransferSender`, `RemoteFileTransferReceiver` | file transfer tests, workflow self-tests | 真实 file workflow 需要 LAN record |
| Audio send/receive | Evidence-gated | `JavaSoundAudioInput`, `JavaSoundAudioOutput`, `RemoteAudioSender`, `RemoteAudioReceiver` | audio tests, workflow self-tests | 需要设备可用性和 LAN 证明 |
| Headless host service | Implemented | `HeadlessHostService`, `DirectAccessHostServiceController` | `HeadlessHostServiceTest`, operations runbook | 真实 host session 不得在 Java headless 下运行 |
| Host permission guide | Implemented | `HostPermissionGuide`, `RustDeskJavaRewriteApp` | `RustDeskJavaRewriteAppTest`, jar smoke | 指导操作员，但不自动修改 OS 设置 |
| macOS LaunchAgent | Implemented | `MacLaunchAgentAutostart` | platform tests, jar smoke dispatch | 实际 OS install 应由操作员验证 |
| Linux systemd user service | Implemented | `LinuxSystemdUserService` | platform tests, jar smoke dispatch | 实际 systemd activation 应由操作员验证 |
| Deployment readiness report | Implemented | `DeploymentReadinessCheck` | readiness tests, jar smoke | 不能替代 LAN record |
| LAN evidence template | Implemented | `LanVerificationTemplate` | template tests, jar smoke | 必须在真实 LAN 测试期间填写 |
| LAN evidence validator | Implemented | `LanVerificationRecordValidator` | validator tests, jar smoke | 校验记录形态，不证明 screenshot/notes 的真实性 |
| Project completion audit | Evidence-gated | `ProjectCompletionAudit` | audit tests, jar smoke | 项目完成前需要真实 LAN record |
| RustDesk ID server compatibility | Not implemented | n/a | n/a | 当前 Direct IP rewrite 范围外 |
| Relay/NAT traversal | Not implemented | n/a | n/a | 当前 Direct IP rewrite 范围外 |
| Flutter UI parity | Not implemented | n/a | n/a | 当前 UI 是 Swing prototype |

## 本地 Readiness 摘要

当以下命令通过时，Java rewrite 可视为本地 ready：

```bash
scripts/test.sh
scripts/clean.sh
git diff --check
test ! -e java-rewrite/build
```

本地 startup path 还包含以下额外证据：

```bash
java -Djava.awt.headless=true -jar build/dist/rustdesk-java-rewrite.jar --ui-startup-smoke-test
java -Djava.awt.headless=true -jar build/dist/rustdesk-java-rewrite.jar --deployment-readiness-check
```

`operations-runbook.md` 中的 bounded visible startup probe 可验证 Swing 进程能进入 running 状态，且不会让 UI 长时间遗留运行。

## 项目级完成缺口

项目级完成在填写好的两机 LAN record 通过以下命令前仍未被证明：

```bash
scripts/run.sh --verify-lan-verification-record=lan-verification.md
scripts/run.sh --project-completion-audit=lan-verification.md
```

要求的最终信号是：

```text
project-completion: ready
```

没有这份真实 LAN evidence 时，rewrite 只是本地已验证，而不是项目级完成。
