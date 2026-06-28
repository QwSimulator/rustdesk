# RustDesk Java 运维 Runbook

本 runbook 覆盖代码通过本地验证后，如何启动、验证、运行和停止 Java rewrite。Startup 证据请配合 `startup-verification-guide.md` 使用；项目级验收请配合 `lan-verification-runbook.md` 使用。

## 构建可运行 Jar

从 `java-rewrite/` 执行：

```bash
scripts/test.sh
scripts/package.sh
java -jar build/dist/rustdesk-java-rewrite.jar --help
```

Jar 路径是：

```text
build/dist/rustdesk-java-rewrite.jar
```

如需可重复运行，请显式传入 store paths：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar \
  --profile-store=/tmp/rustdesk-java/profiles.properties \
  --direct-access-settings=/tmp/rustdesk-java/options.properties \
  --file-download-dir=/tmp/rustdesk-java/downloads \
  --help
```

## 启动前检查

打开可见 desktop window 前，先运行非交互式 startup 和 readiness checks：

```bash
java -Djava.awt.headless=true -jar build/dist/rustdesk-java-rewrite.jar \
  --ui-startup-smoke-test

java -Djava.awt.headless=true -jar build/dist/rustdesk-java-rewrite.jar \
  --deployment-readiness-check
```

Readiness report 应包含：

```text
ui-startup: ok
direct-loopback: ok
```

这些命令是受限环境或 CI-like 环境中的自动 startup evidence。它们证明 application assembly、profile/settings loading 和 Direct IP loopback readiness，但不证明用户桌面上已经打开可见 Swing window。

可见 UI startup 使用：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar
```

把该 foreground command 视为操作员动作：窗口打开期间进程会保持运行；可视检查完成后，应从 UI 关闭或在 terminal 中中断。

如需不遗留 UI 进程的 bounded startup probe：

```bash
RUN_DIR=/tmp/rustdesk-java-visible-startup
rm -rf "$RUN_DIR"
mkdir -p "$RUN_DIR"
java -jar build/dist/rustdesk-java-rewrite.jar \
  --profile-store="$RUN_DIR/profiles.properties" \
  --direct-access-settings="$RUN_DIR/options.properties" \
  --file-download-dir="$RUN_DIR/downloads" &
pid=$!
sleep 5
kill -0 "$pid" && echo "visible-ui-process: alive-after-5s"
kill "$pid"
wait "$pid" 2>/dev/null || true
```

该 probe 确认可见 UI 进程可以进入 running 状态。它仍不能替代操作员在目标桌面上确认窗口可见且可用。

如果 host 会服务远程 clients，还要运行：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar --host-permission-check
```

在 macOS 上，启动 host mode 前需给 Java runtime 或 packaged app 授予 Screen Recording 和 Accessibility 权限。

如果 permission check 失败，打印 host permission guide：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar --host-permission-guide
```

该 guide 列出 macOS Screen Recording、Accessibility、audio input、firewall、Linux desktop-session、clipboard 和 headless-mode checks。它是操作员 runbook，不会自动修改系统权限。

## 启动 Desktop UI

从 `java-rewrite/` 启动 Swing app：

```bash
scripts/run.sh
```

或直接启动 packaged jar：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar
```

可见 UI 负责 profile management、outbound Direct IP connections、Direct IP host settings 和 incoming session prompts。

## 配置 Direct IP Access

不打开 UI，直接配置 host listener：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar \
  --configure-direct-access \
  --direct-access-port=21118 \
  --direct-access-token=<optional-token> \
  --direct-access-allowed-profile-ids=<optional-profile-id-list>
```

为已知 host 保存 outbound profile：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar \
  --save-profile \
  --profile-id=office-host \
  --profile-name="Office Host" \
  --profile-target=<host-ip>:21118 \
  --profile-access-token=<optional-token>
```

列出 profiles，且不打印已保存 access tokens：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar --list-profiles
```

## 启动 Host Service Mode

Host service mode 会在不打开 Swing UI 的情况下运行 Direct IP listener：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar --host-service
```

真实 host-service runs 不要添加 `-Djava.awt.headless=true`。Screen capture、input control、clipboard 和 audio workflows 都需要 desktop capabilities。

用 `Ctrl-C` 停止 foreground host service mode。Shutdown hook 会释放 listener 和 application resources。

## 安装 Autostart Service

为 packaged jar 安装 macOS login autostart：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar \
  --install-macos-autostart="$PWD/build/dist/rustdesk-java-rewrite.jar"
```

移除：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar --uninstall-macos-autostart
```

安装 Linux systemd user service unit：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar \
  --install-linux-user-service="$PWD/build/dist/rustdesk-java-rewrite.jar"

systemctl --user daemon-reload
systemctl --user enable --now rustdesk-java-rewrite.service
```

移除：

```bash
systemctl --user disable --now rustdesk-java-rewrite.service

java -jar build/dist/rustdesk-java-rewrite.jar --uninstall-linux-user-service
systemctl --user daemon-reload
```

## Endpoint 和 Workflow Checks

检查真实 host endpoint 是否接受 Direct IP handshake：

```bash
java -jar build/dist/rustdesk-java-rewrite.jar \
  --direct-connection-test=<host-ip>:21118 \
  --direct-connection-token=<optional-token>
```

跨两台机器检查 protocol workflow：

```bash
# host
java -jar build/dist/rustdesk-java-rewrite.jar \
  --direct-workflow-host \
  --direct-access-port=22000 \
  --direct-access-token=<optional-token>

# client
java -jar build/dist/rustdesk-java-rewrite.jar \
  --direct-workflow-client=<host-ip>:22000 \
  --direct-connection-token=<optional-token>
```

Client 应打印：

```text
Direct IP workflow client: ok screen=true clipboard=true input=true file=true audio=true
```

将该输出复制进 LAN verification record。

## 故障排查

| Symptom | Check | Likely fix |
| --- | --- | --- |
| UI 打开前失败 | `--ui-startup-smoke-test` | 修复 profile/settings 文件权限或非法 runtime state |
| Host service 拒绝启动 | `--host-permission-check` 和 `--host-permission-guide` | 授予 screen capture、input、clipboard、audio 或 firewall access |
| Client 无法连接 | `--direct-connection-test=<host-ip>:21118` | 检查 LAN reachability、firewall、port 和 token |
| Token-authenticated session 失败 | Host 和 client token inputs | 两侧使用同一 token，或移除 token requirement |
| Workflow host 一直等待 | Client command target | 将 client 连接到 workflow port，而不是 host-service port |
| File transfer 失败 | Download directory | 确认配置目录存在且可写 |
| Completion audit 失败 | Audit report blocking issues | 填写缺失 LAN record sections，或重新运行 readiness checks |

## Release 证据

报告项目级完成前，保存以下证据：

- `scripts/test.sh` output
- `--deployment-readiness-check` output
- 需要权限变更时的 `--host-permission-guide` output 或 notes
- 已填写的 `lan-verification.md`
- `--verify-lan-verification-record=lan-verification.md` output
- `--project-completion-audit=lan-verification.md` output

最终 audit 必须打印：

```text
project-completion: ready
```
