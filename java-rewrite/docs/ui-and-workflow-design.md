# RustDesk Java UI 与 Workflow 设计

本文描述 Java rewrite 当前的 Swing desktop workflow。该 UI 是可用的 Direct IP desktop prototype，不是 RustDesk Flutter UI 的 feature-equivalent rewrite。

## UI Structure

`WorkspacePanel` 拥有可见 Swing layout：

- 左侧 remote screen area。
- 右侧 profile list 和 configuration controls。
- Remote screen 下方的 status text。
- 右侧 settings area 中的 Direct IP host settings。
- Incoming Direct IP session count 和 close action。

Split-pane layout 把大部分空间给 remote screen，同时保留 profile 和 host controls，方便重复 LAN 操作。

## Main User Workflows

| Workflow | 用户动作 | 主要类 | 结果 |
| --- | --- | --- | --- |
| Start app | 运行 `scripts/run.sh` 或 `java -jar ...` | `RustDeskJavaRewriteApp`, `WorkspaceApplication` | Swing frame 打开并初始化 profiles/settings |
| Save profile | 填写 id/name/target/token 并点击 save | `WorkspacePanel`, `WorkspaceController`, `WorkspaceApplicationService` | Profile 持久化，list 刷新 |
| Open profile | 从 list 选择 profile | `WorkspaceController`, `DirectTcpSessionStarter`, `RemoteScreenSessionRunner` | Direct IP session 打开，remote screen runner 启动 |
| Disconnect profile | 点击 selected profile 的 disconnect | `WorkspaceController`, `WorkspaceApplicationService` | 该 profile 的 active session 关闭 |
| Delete profile | 点击 selected profile 的 delete | `WorkspaceController`, `WorkspaceApplicationService` | Profile 删除，active session 关闭 |
| Configure host access | Toggle Direct IP、编辑 port/token/allowlist、apply | `WorkspacePanel`, `DirectAccessController` | Listener start、stop 或 restart |
| Accept incoming Direct IP | Incoming client 通过 auth/authorization | `DirectAccessServer`, `SwingIncomingDirectSessionAuthorizer`, `IncomingDirectSessionRegistry` | Host session runner 启动，incoming count 刷新 |
| Close incoming Direct IP | 点击 close incoming | `WorkspaceApplication`, `IncomingDirectSessionRegistry` | 最新 incoming session 关闭 |
| Send remote input | 在 remote screen view 中移动/点击/输入 | `WorkspacePanel`, `RemoteInputSender` | Input event 发送到 host |
| Send file | UI 用 path 调用 file send action | `WorkspacePanel`, `RemoteFileTransferSender` | File transfer messages 被发送 |

## 应用装配

`WorkspaceApplication.create(...)` 连接 UI、storage、networking 和 remote desktop workflows：

```mermaid
flowchart LR
    Panel["WorkspacePanel"] --> Controller["WorkspaceController"]
    Controller --> Service["WorkspaceApplicationService"]
    Service --> Profiles["WorkspaceProfileRepository"]
    Service --> Starter["RemoteSessionStarter"]
    Starter --> ClientRunner["RemoteScreenSessionRunner"]
    Panel --> DirectSettings["DirectAccessSettingsRepository"]
    DirectSettings --> DirectController["DirectAccessController"]
    DirectController --> IncomingRegistry["IncomingDirectSessionRegistry"]
    IncomingRegistry --> HostRunner["RemoteHostSessionRunner"]
```

`UiDispatcher` 将 Swing event dispatch 与 test execution 隔离。Production UI 使用 Swing dispatcher；tests 和 smoke checks 可以使用 immediate dispatcher。

## Client Session 流程

用户选择 profile 时：

1. `WorkspacePanel` 更新 form fields，并调用 `openProfileAction`。
2. `WorkspaceController.openProfile()` 请求 `WorkspaceApplicationService` 打开 profile。
3. `DirectTcpSessionStarter` 连接 profile target 并执行 Direct IP handshake。
4. Accepted session 传给 `RemoteScreenSessionRunner`。
5. `RemoteScreenSessionRunner` 在 daemon thread 上接收 host messages。
6. Screen frames dispatch 回 Swing，并更新 `RemoteScreenView`。
7. 当 clipboard、file transfer 和 audio adapters 可用时，对应 receivers 处理这些 messages。
8. Remote input 和 file sender actions 绑定到已接受的 session handle。

Connection failures 会显示在 status label 中，失败 sessions 会被关闭。

## Host Direct IP 流程

启用 Direct IP host access 时：

1. `WorkspacePanel` 提交 `DirectAccessSettings`。
2. `WorkspaceApplication` 保存 settings，并通过 `DirectAccessController` 应用。
3. Listener 根据 settings changes start、stop 或 restart。
4. Listener state 显示为 `Direct IP: 监听 :<port>` 或 `Direct IP: 已关闭`。
5. 已接受的 incoming sessions 注册进 `IncomingDirectSessionRegistry`。
6. Host workflows 通过 `RemoteHostSessionRunner` 启动。
7. Panel 中的 incoming session count 更新。

如果应用 settings 失败，application 会尝试恢复 previous settings，并在 status label 中报告任何 restore failure。

## Remote Desktop Message Handling

`RemoteScreenSessionRunner` 接受以下 host message types：

- `screen-frame`：更新 remote screen view。
- `clipboard-text`：更新 local clipboard，并抑制 clipboard echo。
- `file-start`、`file-chunk`、`file-end`：接收文件到配置的 download directory。
- `audio-frame`：audio output 可用时播放 host audio。

Unexpected host message types 或 unavailable optional receivers 会以 I/O failure 形式关闭 session。

## Error 和 Status States

当前 Swing prototype 通过 status label 报告 user-facing state。

| 状态 | Status behavior |
| --- | --- |
| No selection | `选择右侧远程桌面开始连接` |
| Opening profile | Shows profile name and target |
| Connected | Shows profile name and target |
| Profile saved/deleted/disconnected | Shows operation-specific confirmation |
| Invalid profile/direct settings | Shows validation error |
| Direct IP listener running/stopped | Updates Direct IP runtime label |
| Incoming session closed | Shows profile id for closed incoming session |
| Remote frame received | Shows frame dimensions |
| Remote input/file send error | Shows send failure |

这让 prototype 保持轻量；更完整的 production UI 应分离 inline validation、transient toasts、persistent errors 和 connection state。

## 验证

UI 和 workflow design 由以下内容覆盖：

- `WorkspacePanelTest` 覆盖 panel state、masked token fields、Direct IP settings、incoming session count 和 profile actions。
- `WorkspaceControllerTest` 覆盖 profile lifecycle 和 connection dispatch。
- `WorkspaceApplicationTest` 覆盖 app assembly、Direct IP settings application、listener restart/restore behavior 和 incoming session handling。
- `WorkspaceApplicationScreenTest` 覆盖 screen rendering 和 incoming close behavior。
- `RemoteScreenSessionRunnerTest` 覆盖 screen、clipboard、file、audio 和 error-handling paths。
- `--ui-startup-smoke-test` 覆盖 non-interactive app assembly startup。

Visible Swing startup 仍然是 operator check，并在 `release-readiness-checklist.md` 中跟踪。

## 已知 UI 限制

- UI 是 Swing，不是最终 Flutter interface。
- Layout 和 visual styling 是 functional，而不是 polished。
- Host permission remediation 是 diagnostic；不会 deep-link 到 native OS settings。
- Audio availability 依赖 JavaSound devices 和 OS permissions。
- 真实 two-machine usability 仍需要 LAN verification runbook 和最终 project-completion audit。
