# 打包与分发设计

## 目的

本文定义当前 Direct IP prototype 如何构建、打包、清理和分发。当前 deliverable 是一个 JDK-only executable jar 加 service-install commands；它还不是 signed desktop installer 或 auto-updating product bundle。

Packaging design 有三个目标：

- 在只安装 OpenJDK 26、没有外部依赖的干净机器上可运行；
- 产出一个同时支持 Swing UI mode、host service mode、diagnostics 和 LAN verification commands 的 jar；
- 让 build artifacts 可丢弃，使重复验证能从已知干净状态开始。

## Toolchain 约定

主要 toolchain 是 JDK：

- `javac` 编译 production 和 test sources；
- `jar` 写入 executable archive；
- `java -jar` 运行所有受支持的 CLI 和 UI entry point。

Maven metadata 用于 IDE 和常规 Java project workflows，但仓库脚本是该 prototype 的权威 packaging path。代码有意只使用 Java standard library，因此打包不需要 dependency resolution、shading、native library copying 或 module-path assembly。

## 构建产物布局

所有生成输出都位于 `build/` 下：

- `build/classes` 包含 compiled production classes；
- `build/test-classes` 包含 compiled test classes；
- `build/dist/rustdesk-java-rewrite.jar` 是可分发 executable jar；
- smoke tests 创建的临时 stores 保存在 `build/` 下，并由 test runner 删除。
- `lan-evidence/` 是真实两机 LAN 验收生成的 evidence packet，不属于源码或 packaged artifact。

`build/` 是可丢弃目录。Release evidence 应引用 commands、output 和已填写 verification records，而不是 generated class files。
`lan-evidence/` 应作为 release evidence 单独归档，不提交进源码树。

## Script Responsibilities

脚本刻意保持小而 shell-only，便于不懂 Java build system 的人检查和运行。

| Script | 职责 |
| --- | --- |
| `scripts/test.sh` | 清理 stale artifacts，编译 main 和 test sources，运行 Java test entry points，打包 jar，并运行 jar smoke checks。 |
| `scripts/package.sh` | 清理 build path，编译 production sources，写入 manifest，并创建 `build/dist/rustdesk-java-rewrite.jar`。 |
| `scripts/run.sh` | 将 production sources 编译到 `build/classes`，并用传入参数启动 `RustDeskJavaRewriteApp`。 |
| `scripts/lan-evidence-kit.sh` | 生成两机 LAN evidence 目录、LAN record 模板、Host/Client 验收脚本和最终 audit 脚本；不执行真实 LAN workflow，也不保存明文 token。 |
| `scripts/clean.sh` | 使用 shared cleanup helper 删除 `build/`。 |
| `scripts/lib/build-cleanup.sh` | 提供带重试的 build-directory cleanup；失败时报告，而不是带着 stale output 静默继续。 |
| `scripts/test-build-cleanup.sh` | 验证 cleanup behavior，包括 stubborn metadata directories 和 simulated removal failure。 |

Socket-based verification 属于 full test run。只有在 loopback sockets 被阻止的受限环境中，才使用 `SKIP_SOCKET_TESTS=1 scripts/test.sh`。Release candidate 必须走完整 `scripts/test.sh` 路径。

## Jar Manifest 和 Entry Point

Packaged jar 使用普通 manifest：

```text
Main-Class: com.rustdesk.rewrite.app.RustDeskJavaRewriteApp
```

同一个 entry point 分发所有 packaging-visible modes：

- 不提供 CLI action 时启动 Swing UI；
- 使用 `--host-service` 启动 Direct IP host service；
- endpoint、workflow、readiness 和 completion-audit diagnostics；
- profile 和 Direct IP settings management；
- macOS LaunchAgent 和 Linux systemd user-service installation。

保持一个 jar 和一个 main class，可避免 UI、service 和 diagnostic packaging paths 之间漂移。

## 运行时状态位置

默认情况下，runtime state 存储在 jar 之外的 user-writable locations。Automation 和 LAN verification 需要隔离时，应显式传入 paths：

```bash
scripts/run.sh \
  --profile-store=/tmp/rustdesk-java/profiles.properties \
  --direct-access-settings=/tmp/rustdesk-java/options.properties \
  --file-download-dir=/tmp/rustdesk-java/downloads
```

受支持的 runtime stores：

- profile store：outbound Direct IP profiles 和 optional per-profile tokens；
- Direct IP settings：listener enablement、port、token state 和 allowlist；
- file download directory：收到的 remote-transfer payloads。

List、readiness 或 audit commands 永远不打印 tokens。Packaging 目前还不加密本地 property files，因此操作员应把它们放在 user-private directories 中，并通过 operating-system file permissions 管理 host access。

## 服务安装产物

Service integration 由 packaged jar 生成，因此安装后的 service 使用的正是被验证过的 artifact。

### macOS

`--install-macos-autostart=<jar>` 写入 user LaunchAgent，运行：

```bash
java -jar <jar> --host-service
```

LaunchAgent 用于 login autostart。它不会自行请求 Screen Recording 或 Accessibility permissions；真实 host sessions 能捕获屏幕或应用远程输入前，操作员必须给 Java runtime 或未来 packaged app 授权。

### Linux

`--install-linux-user-service=<jar>` 写入 systemd user service unit，运行：

```bash
java -jar <jar> --host-service
```

操作员仍然控制 `systemctl --user daemon-reload`、enablement 和 startup，因此 service activation 是显式且可审计的。

## 分发流程

当前 distribution flow：

1. 使用 `scripts/test.sh` 运行完整本地验证。
2. 如果需要 fresh package-only artifact，使用 `scripts/package.sh` 构建 jar。
3. 使用 `docs/operations-runbook.md` 中的命令运行 jar-level diagnostics。
4. 从同一个 jar 安装可选 service integration。
5. 执行 `docs/lan-verification-runbook.md` 中的 two-machine LAN workflow。
6. 使用 `--verify-lan-verification-record=<path>` 验证已填写 LAN record。
7. 运行 `--project-completion-audit=<path>`，并要求 `project-completion: ready`，之后才可把 rewrite 视为 project-complete。
8. 证据捕获完成后运行 `scripts/clean.sh`，并确认 `build/` 已消失。

## Cleanup 和 Repeatability

`scripts/test.sh`、`scripts/package.sh` 和 `scripts/run.sh` 都会清理或重建各自负责的输出。`scripts/clean.sh` 是 release verification 和 handoff 的显式最终 cleanup command。

Cleanup helper 会重试删除，因为某些 desktop environments 可能在 generated directories 中留下短暂存在的 metadata files。如果 cleanup 仍失败，脚本会停止并报告 stale path，不会带着可能混杂的 build tree 继续。

## 暂未包含

当前 packaging scope 有意排除：

- native macOS `.app`、`.pkg`、notarization 或 code signing flow；
- Windows installer 或 Windows service wrapper；
- Linux `.deb`、`.rpm`、AppImage 或 desktop file；
- bundled JRE 或 custom `jlink` runtime image；
- auto-update、rollback 或 release-channel metadata；
- encrypted local configuration storage；
- native RustDesk capture/input/audio backends。

这些属于 productization work。只有在 Java rewrite 已经为 Direct IP workflow 取得有效 two-machine LAN evidence 之后，才应添加这些项目。
