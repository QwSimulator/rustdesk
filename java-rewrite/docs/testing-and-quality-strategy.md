# RustDesk Java 测试与质量策略

本文说明 Java rewrite 如何验证、每个测试层证明什么，以及本地自动化的边界在哪里。

## Test Runner

主要测试入口是：

```bash
scripts/test.sh
```

它执行以下步骤：

1. 运行 shell-level build cleanup tests。
2. 删除并重建 `build/test-classes`。
3. 使用 `javac` 编译全部 main 和 test Java sources。
4. 将每个 `*Test.java` class 作为 plain Java `main` test 运行。
5. 构建 `build/dist/rustdesk-java-rewrite.jar`。
6. Smoke-test packaged jar manifest 和 CLI dispatch。
7. 启用 socket tests 时运行额外 Direct IP self-tests。

项目有意避免外部 test framework，使 no-dependency JDK workflow 保持为权威 baseline。

## 测试分组

| 分组 | 范围 | 示例 | 证明内容 |
| --- | --- | --- | --- |
| Pure Java unit tests | Serialization、repositories、models、adapters、带 fakes 的 UI controller behavior | `RemoteDesktopMessageTest`, `WorkspaceProfileTest`, `RemoteInputSenderTest` | 无 network 或 desktop dependencies 的核心行为 |
| Desktop-adapter tests | AWT screen、input、clipboard 和 permission diagnostics，带 guarded execution | `AwtScreenCaptureSourceTest`, `AwtClipboardTest`, `AwtHostPermissionDiagnosticsTest` | Desktop APIs 在可用时工作，或明确失败 |
| Socket loopback tests | localhost 上的 Direct IP server/client networking | `DirectAccessServerTest`, `DirectTcpSessionStarterTest`, `DirectIpSelfTestTest` | loopback 上的真实 TCP handshake 和 frame transport |
| Session runner tests | 使用 in-memory 或 loopback sessions 的 host/client workflow orchestration | `RemoteHostSessionRunnerTest`, `RemoteScreenSessionRunnerTest`, `DirectIpRunnerWorkflowSelfTest` | Screen、input、clipboard、file、audio wiring 已连接 |
| App/CLI tests | Launch option parsing 和 action dispatch | `RustDeskJavaRewriteAppTest`, `WorkspaceApplicationTest` | CLI commands 和 app assembly paths 可到达 |
| Evidence gate tests | LAN record template、validator、readiness、completion audit | `LanVerificationTemplateTest`, `LanVerificationRecordValidatorTest`, `ProjectCompletionAuditTest` | Project-completion gates 会拒绝缺失证据 |
| Shell script tests | Build cleanup behavior 和 script helpers | `scripts/test-build-cleanup.sh` | Build scripts 能容忍 metadata-only build directories，并在无法删除目标时失败 |
| Packaged jar smoke tests | Manifest、CLI help、config/profile commands、readiness、workflow self-tests | `scripts/test.sh` jar section | 用户运行的 built jar 与测试中的行为一致 |

## Socket Test Mode

部分测试会绑定 loopback TCP sockets。它们在 `scripts/test.sh` 中显式列出：

- `WorkspaceApplicationTest`
- `DirectIpSelfTestTest`
- `DirectAccessControllerTest`
- `DirectAccessServerTest`
- `DirectTcpSessionStarterTest`

Loopback sockets 可用时运行完整 suite：

```bash
scripts/test.sh
```

受限沙箱中运行 non-socket regression subset：

```bash
SKIP_SOCKET_TESTS=1 scripts/test.sh
```

Non-socket suite 适合快速 regression checks，但 release 前不能替代 full suite。

## Jar Smoke Coverage

编译测试后，`scripts/test.sh` 会构建 executable jar 并验证：

- manifest entry point 是 `com.rustdesk.rewrite.app.RustDeskJavaRewriteApp`
- help output 暴露关键 CLI actions
- host permission guide output 包含 desktop remediation steps
- Direct IP settings 可以保存
- profiles 可以保存、列出和删除
- profile listing 不泄漏已保存 access tokens
- 不可达 Direct IP connection attempts 会失败
- UI startup smoke test 可以运行
- LAN verification template generation 可以工作
- LAN evidence kit generation 可以工作，且生成脚本不写入明文 token
- empty LAN template validation 会失败
- completed sample LAN record 可以验证通过
- full mode 会运行 deployment readiness 和 Direct IP workflow self-tests

这一层证明用户实际运行的 artifact 行为与测试一致，而不仅是 classes 能编译。

## 报告完成前的质量门禁

声明 local readiness 前：

```bash
scripts/test.sh
scripts/clean.sh
git diff --check
test ! -e java-rewrite/build
```

声明 project-level completion 前：

```bash
scripts/run.sh --verify-lan-verification-record=lan-verification.md
scripts/run.sh --project-completion-audit=lan-verification.md
```

最终命令必须打印：

```text
project-completion: ready
```

最终 audit 需要本地 readiness 和已填写的 LAN verification record。仅靠本地自动化不能证明真实 host 已在 LAN 上服务另一台机器。

## Regression Expectations

新增行为应包含 focused Java test entry point，或扩展已有测试。推荐流程：

1. 添加或更新一个会因缺失行为失败的测试。
2. 实现最小 production change 使测试通过。
3. 通过 `scripts/test.sh` 运行 targeted test；当行为跨模块边界时运行 full suite。
4. 添加用户可见 CLI actions 时，同步 jar smoke checks。

影响 Direct IP、security、startup 或 completion evidence 的行为，应在同一 change 中更新相关 docs 和 runbooks。

## 已知自动化限制

- Loopback socket tests 不证明跨机器 firewall、routing 或 permission behavior。
- Headless UI smoke tests 不证明 interactive desktop usability。
- JavaSound 和 AWT adapter tests 受 host machine 可用设备和权限限制。
- `scripts/test.sh` 中的 completed sample LAN record 只证明 validator logic，不证明真实 LAN test 已发生。
- Project-level completion 在真实 two-machine LAN record 通过最终 audit 前仍未被证明。
