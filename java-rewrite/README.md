# RustDesk Java Rewrite

该目录包含 RustDesk direct remote desktop flow 的 Java rewrite prototype。

## 环境要求

- OpenJDK 26
- 可选：Maven 3.9+，用于标准 Java project tooling

当前代码只使用 JDK standard library。

先阅读 `docs/README.md` 文档索引。关键入口包括：`docs/design.md`
用于查看架构和缺口，`docs/operations-runbook.md` 用于运行程序，
`docs/lan-verification-runbook.md` 用于两机 LAN 验收，
`docs/project-completion-evidence-map.md` 用于最终审计证据映射。

## 构建与运行

用仓库脚本编译并测试：

```bash
scripts/test.sh
```

只使用 JDK toolchain 构建 executable jar：

```bash
scripts/package.sh
java -jar build/dist/rustdesk-java-rewrite.jar --help
java -jar build/dist/rustdesk-java-rewrite.jar --direct-workflow-self-test
```

不打开 Swing UI，保存 Direct IP profile：

```bash
scripts/run.sh \
  --save-profile \
  --profile-id=office-host \
  --profile-name="Office Host" \
  --profile-target=192.168.1.50:21118 \
  --profile-access-token=optional-access-token
```

列出 Direct IP profiles，且不暴露已保存 access tokens：

```bash
scripts/run.sh --list-profiles
```

按 id 删除 Direct IP profile：

```bash
scripts/run.sh \
  --delete-profile \
  --profile-id=office-host
```

编译并运行 Swing desktop app：

```bash
scripts/run.sh
```

运行非交互式 Swing startup smoke test：

```bash
scripts/run.sh --ui-startup-smoke-test
```

LAN 测试前运行 deployment readiness report：

```bash
scripts/run.sh --deployment-readiness-check
```

创建 two-machine LAN verification evidence template：

```bash
scripts/run.sh --write-lan-verification-template=lan-verification.md
```

生成可复制到 Host/Client 的 LAN evidence kit：

```bash
scripts/lan-evidence-kit.sh \
  --output-dir=lan-evidence \
  --host-ip=192.168.1.50
```

把 rewrite 视为 project-complete 前，验证已填写的 LAN verification record：

```bash
scripts/run.sh --verify-lan-verification-record=lan-verification.md
```

LAN record 填写完成后运行最终 project-completion audit：

```bash
scripts/run.sh --project-completion-audit=lan-verification.md
```

不启动 listener，检查 host permissions：

```bash
scripts/run.sh --host-permission-check
```

打印目标桌面的 host permission remediation guidance：

```bash
scripts/run.sh --host-permission-guide
```

不打开 Swing UI，配置 Direct IP host listener：

```bash
scripts/run.sh \
  --configure-direct-access \
  --direct-access-port=21118 \
  --direct-access-token=optional-access-token \
  --direct-access-allowed-profile-ids=office-host,lab-host
```

不打开 Swing UI，运行 Direct IP host service：

```bash
scripts/run.sh --host-service
```

不打开 Swing UI，运行本地 Direct IP loopback self-test：

```bash
scripts/run.sh --direct-self-test
```

不打开 Swing UI，运行本地 Direct IP protocol workflow self-test：

```bash
scripts/run.sh --direct-workflow-self-test
```

不打开 Swing UI，运行本地 Direct IP runner workflow self-test：

```bash
scripts/run.sh --direct-runner-workflow-self-test
```

不打开 Swing UI，验证真实 Direct IP host endpoint：

```bash
scripts/run.sh \
  --direct-connection-test=192.168.1.50:21118 \
  --direct-connection-token=optional-access-token
```

跨两台机器运行自动 Direct IP workflow probe：

```bash
# host machine
scripts/run.sh \
  --direct-workflow-host \
  --direct-access-port=22000 \
  --direct-access-token=optional-access-token

# client machine
scripts/run.sh \
  --direct-workflow-client=192.168.1.50:22000 \
  --direct-connection-token=optional-access-token
```

成功后，将 `Direct IP workflow ... ok screen=true clipboard=true
input=true file=true audio=true` 输出复制进 LAN verification record。

Host service startup 会为 screen capture、remote input control 和 clipboard access 执行本地 capability preflight。在 macOS 上，使用 host service 前需给 Java runtime 或 packaged app 授予 Screen Recording 和 Accessibility 权限。不要用 `-Djava.awt.headless=true` 运行 host service；真实 host sessions 需要 AWT screen capture、input control 和 clipboard access，headless mode 会被拒绝，而不是接受不可用 sessions。

运行多个环境或自动检查时，使用显式 local stores：

```bash
scripts/run.sh \
  --profile-store=/tmp/rustdesk-java/profiles.properties \
  --direct-access-settings=/tmp/rustdesk-java/options.properties \
  --file-download-dir=/tmp/rustdesk-java/downloads
```

如果已安装 Maven：

```bash
mvn -q -DskipTests package
java -jar target/rustdesk-java-rewrite-0.1.0-SNAPSHOT.jar
```

为 packaged jar 安装或移除 macOS login autostart：

```bash
java -jar target/rustdesk-java-rewrite-0.1.0-SNAPSHOT.jar \
  --install-macos-autostart="$PWD/target/rustdesk-java-rewrite-0.1.0-SNAPSHOT.jar"

java -jar target/rustdesk-java-rewrite-0.1.0-SNAPSHOT.jar \
  --uninstall-macos-autostart
```

生成的 LaunchAgent 会以 `--host-service` 启动 jar，因此 login autostart 会在不打开 Swing UI 的情况下运行 Direct IP host listener。

为 packaged jar 安装或移除 Linux systemd user service unit：

```bash
java -jar target/rustdesk-java-rewrite-0.1.0-SNAPSHOT.jar \
  --install-linux-user-service="$PWD/target/rustdesk-java-rewrite-0.1.0-SNAPSHOT.jar"

systemctl --user daemon-reload
systemctl --user enable --now rustdesk-java-rewrite.service

java -jar target/rustdesk-java-rewrite-0.1.0-SNAPSHOT.jar \
  --uninstall-linux-user-service
```

生成的 user service 同样以 `--host-service` 运行 jar。

## 测试

运行全部 tests：

```bash
scripts/test.sh
```

部分测试会绑定 loopback TCP sockets。受限沙箱中可运行 non-socket regression set：

```bash
SKIP_SOCKET_TESTS=1 scripts/test.sh
```

## 已实现能力

- Direct IP session handshake、HMAC access-token proof check、incoming authorization hook、configurable inbound profile allowlist、Swing permission prompt、encrypted frame transport 和 TCP transport
- Screen frame capture、transport 和 Swing rendering
- Mouse 和 keyboard input events
- Clipboard receive 和 polling-based send
- File transfer start/chunk/end protocol、sender、receiver 和 session wiring
- Audio frame protocol、JavaSound PCM input/output adapters、sender、receiver 和 session wiring
- 基础 Swing UI，可 create/update/delete workspace profiles，支持 optional Direct IP access tokens、per-profile disconnect、direct access settings，以及带 close control 的 inbound session registry
- Desktop platform 支持 AWT SystemTray 时，提供基础 system tray integration，包含 show 和 exit actions
- Packaged jars 的 macOS LaunchAgent login autostart install/uninstall
- Packaged jars 的 Linux systemd user service unit install/uninstall
- 用于 unattended service setup 的 CLI Direct IP host configuration
- 用于 unattended Direct IP setup 的 CLI workspace profile save/list/delete commands
- 面向 screen capture、remote input control 和 clipboard access 的 standalone host permission preflight
- 面向 macOS、Linux desktop sessions 和通用 Direct IP host checks 的 host permission remediation guide
- 用于 packaged jar checks 的 non-interactive Swing startup smoke-test command
- Deployment readiness report，覆盖 profile/config/UI startup/Direct IP loopback checks，且不打印已保存 access tokens
- 面向真实 two-machine screen/input/clipboard/file/audio acceptance 的 LAN verification evidence template generation
- 面向 project-level completion evidence 的 LAN verification record validation
- 合并 deployment readiness 和已填写 LAN verification evidence 的 project-completion audit
- 面向 service managers 和 LaunchAgents 的 headless Direct IP host service mode
- 面向 screen capture、remote input control 和 clipboard access 的 host service permission diagnostics
- 用于 installation 和 smoke-test checks 的 Direct IP loopback self-test command
- 用于 screen、clipboard、input、file、audio message exchange checks 的 Direct IP protocol workflow self-test
- 用于自动 two-machine LAN message exchange checks 的 Direct IP protocol workflow host/client commands
- Direct IP runner workflow self-test，通过 loopback screen、clipboard、input、file、audio flows 驱动 host 和 client session runners
- 用于真实 host handshake checks 的 Direct IP endpoint connection-test command

## 已知缺口

- 尚未实现 Relay/NAT traversal 和 RustDesk ID server compatibility。
- Authentication 限于 Direct IP access token proof。Direct IP handshake 后可启用 frame encryption，inbound sessions 可由 authorization policy、per-host profile allowlist 或默认 Swing permission prompt 拒绝。更完整的 role/device/user access control 仍然很少。
- UI 是 Swing desktop prototype，不是 feature-equivalent Flutter rewrite。
- 更完整的 installer integration 和 native OS-specific permission remediation flows 尚未完成；CLI 提供的是 operator guide，不是自动 system settings wizard。
- 真实 remote hosts 的端到端验证仍需在受限沙箱外运行；本地 workflow self-tests 验证 screen/input/clipboard/file/audio 的 Direct IP protocol message exchange 和 host/client session-runner wiring，而 endpoint connection-test 只验证真实 host handshake，不验证另一台机器上的完整 remote desktop workflow。
