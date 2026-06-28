# RustDesk 到 Java Rewrite 的 Parity Map

本文把 RustDesk source areas 映射到 Java rewrite。它是 scope-control document：Java rewrite 是 Direct IP LAN prototype，不是 feature-complete RustDesk replacement。

当评审某个 RustDesk capability 在当前 Java release 中是已实现、evidence-gated、有意受限还是 out of scope 时，使用本 map。

## 范围摘要

当前 Java rewrite 覆盖 direct remote desktop path：

- Direct IP profile 和 endpoint configuration；
- host listener 和 client connection startup；
- optional access-token proof 和 encrypted frame transport；
- screen、input、clipboard、file、audio protocol workflows；
- Swing desktop UI 和 headless host-service entry points；
- local verification、startup evidence、LAN evidence 和 final completion audit commands。

当前 Java rewrite 不覆盖：

- RustDesk ID server rendezvous compatibility；
- relay/NAT traversal；
- mobile clients；
- Flutter UI parity；
- native installers、signing 或 bundled runtimes；
- production-grade codec、capture 和 latency tuning。

## Source Area Mapping

| RustDesk area | RustDesk responsibility | Java rewrite area | Current status |
| --- | --- | --- | --- |
| `src/rendezvous_mediator.rs` | RustDesk server-mediated rendezvous and connection setup | Not implemented | Direct IP LAN release 范围外 |
| `src/server/` | Host-side audio、clipboard、input、video 和 network services | `server`, `screen`, `input`, `clipboard`, `filetransfer`, `audio` | 本地已实现；真实 workflows 由 LAN evidence gate 控制 |
| `src/platform/` | Platform-specific host integration 和 permissions | `platform`, `app.AwtHostPermissionDiagnostics`, `app.HostPermissionGuide` | 限于 Java/AWT diagnostics 和 user-service install artifacts |
| `flutter/` | 当前 RustDesk UI | `ui`, `app.WorkspaceApplication` | 仅 Swing prototype，不是 Flutter parity |
| `src/ui/` | Legacy Sciter UI | Not targeted | 上游已 deprecated 的 UI path 不重写 |
| `libs/hbb_common/src/config.rs` | Shared RustDesk options 和 config | `config`, `workspace`, `storage` | 仅 Direct IP settings 和 profile stores |
| `libs/scrap/` | Native screen capture | `screen.AwtScreenCaptureSource` | Java standard API implementation；performance 和 platform parity 有限制 |
| `libs/enigo/` | Cross-platform input control | `input.AwtRemoteInputController` | 基于 Java Robot 的 input control；由 OS permission gate 控制 |
| `libs/clipboard/` | Clipboard integration | `clipboard.AwtClipboard` 和 sync runners | Java AWT clipboard integration；需要 LAN acceptance |
| `libs/hbb_common/` protocol utilities | Shared protocol/config utilities | `protocol`, `session`, `net` | Java-specific Direct IP framing 和 messages，不兼容 RustDesk wire |
| File transfer implementation | Secure remote file movement | `filetransfer` plus remote session runners | Java protocol 已实现；需要真实 LAN evidence |
| Audio/video services | Real-time media transport | `audio`, `screen`, `protocol` | 作为 Java protocol workflows 实现；不等同 codec/latency parity |

## Direct IP 功能 Parity

| 能力 | Java package/classes | 证据 | 备注 |
| --- | --- | --- | --- |
| Save/list/delete known Direct IP hosts | `workspace`, `RustDeskJavaRewriteApp` | Java tests and jar smoke | Profile listing hides access tokens |
| Configure host listener | `config`, `server.DirectAccessController` | Java tests and jar smoke | Settings 只映射 Direct IP concepts |
| Connect by host IP and port | `net.DirectAddress`, `session.DirectTcpSessionStarter` | socket tests and endpoint command | 真实 endpoint proof 需要 LAN record |
| Accept inbound Direct IP sessions | `server.DirectAccessServer`, `HeadlessHostService` | socket tests and service tests | 真实 host service 需要 desktop permissions |
| Access-token proof | `server.DirectAccessAuthenticator` | authenticator and socket tests | 不是完整 account 或 device policy |
| Encrypted frames after token setup | `session.SecureRemoteSessionHandle` | secure session tests | 配置 token 时启用 |
| Screen workflow | `screen`, `ui.RemoteScreenSessionRunner` | screen tests and workflow self-tests | 真实 screen acceptance 由 LAN gate 控制 |
| Remote input workflow | `input`, `server.RemoteHostSessionRunner` | input tests and workflow self-tests | 需要 OS accessibility/input permission |
| Clipboard workflow | `clipboard`, session runners | clipboard tests and workflow self-tests | 需要 desktop clipboard availability |
| File transfer workflow | `filetransfer`, session runners | file-transfer tests and workflow self-tests | 使用 Java protocol，不是 RustDesk wire protocol |
| Audio workflow | `audio`, session runners | audio tests and workflow self-tests | 需要 device availability 和 LAN proof |
| Host startup diagnostics | `DeploymentReadinessCheck`, `HostPermissionGuide` | app tests, jar smoke, startup guide | Diagnostics 不能替代 LAN evidence |
| Final completion gate | `LanVerificationRecordValidator`, `ProjectCompletionAudit` | validator/audit tests and jar smoke | 需要真实 two-machine LAN record |

## Intentional Non-Parity

以下 RustDesk product capabilities 有意放在 Java Direct IP prototype 之外：

- ID server registration and discovery；
- relay server selection and relay transport；
- NAT traversal；
- RustDesk account、address book 和 cloud policy flows；
- mobile UI 和 mobile permissions；
- Flutter feature parity；
- RustDesk native codec、capture 和 audio performance stack；
- Windows service packaging 和 native installer flows；
- binary compatibility with RustDesk network peers。

如果这些变成 release requirements，应作为独立 project phases 添加，并配套各自的 design、test plan 和 acceptance evidence。

## 评审规则

当 reviewer 询问 Java rewrite 是否 “RustDesk complete” 时，按以下区别回答：

- 当 local test、startup、packaging 和 cleanup gates 通过时，它对 Java Direct IP LAN prototype 是 locally verified。
- 只有真实 two-machine LAN verification record 通过 `--verify-lan-verification-record` 和 `--project-completion-audit` 后，它才是 project-level complete。
- 在 intentional non-parity items 被明确实现或 accepted as out of scope 前，它不是完整 RustDesk replacement。
