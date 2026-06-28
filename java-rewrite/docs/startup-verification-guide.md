# 启动验证指南

本指南定义 Java rewrite 的 startup checks。它把 startup evidence 从完整两机 LAN acceptance 流程中拆出来，用来补充 operations runbook。

Startup verification 证明 packaged jar 可以启动、装配 Swing application path，并运行本地 Direct IP readiness checks。它本身不证明项目级完成。

## 构建 Jar

从仓库根目录执行：

```bash
java-rewrite/scripts/package.sh
```

预期 artifact 是：

```text
java-rewrite/build/dist/rustdesk-java-rewrite.jar
```

确认 packaged entry point：

```bash
java -jar java-rewrite/build/dist/rustdesk-java-rewrite.jar --help
```

Help output 必须包含 startup、readiness、host permission、Direct IP、LAN evidence、service 和 profile actions。

## Headless Startup Smoke Test

运行：

```bash
java -Djava.awt.headless=true \
  -jar java-rewrite/build/dist/rustdesk-java-rewrite.jar \
  --ui-startup-smoke-test
```

该命令创建与 Swing UI mode 相同的 application assembly，但不创建 `JFrame`。它适合 CI-like 环境，并应以 code `0` 退出。

通过该检查证明：

- profile storage 可以加载；
- Direct IP settings 可以加载；
- application services 可以初始化并干净关闭；
- packaged jar 可以到达 UI startup path。

它不证明可见窗口已经出现。

## Deployment Readiness Check

运行：

```bash
java -Djava.awt.headless=true \
  -jar java-rewrite/build/dist/rustdesk-java-rewrite.jar \
  --deployment-readiness-check
```

预期通过信号：

```text
ui-startup: ok
direct-loopback: ok
```

该命令包含本地 Direct IP loopback check。在受限沙箱中，它可能因 `Operation not permitted` 等操作系统错误失败。该失败表示环境阻止了 loopback socket check；在把它作为 readiness evidence 前，应在允许 localhost sockets 的环境中重新运行同一命令。

Readiness output 不得打印 access-token values。Tokens 只报告为 configured 或 not configured。

## Host 权限检查

运行诊断：

```bash
java -jar java-rewrite/build/dist/rustdesk-java-rewrite.jar \
  --host-permission-check
```

如果诊断失败，或目标桌面需要手工权限设置，打印 operator guide：

```bash
java -jar java-rewrite/build/dist/rustdesk-java-rewrite.jar \
  --host-permission-guide
```

将权限结果或接受的限制记录到 LAN verification record。该 guide 不会自动修改系统设置。

## Visible UI Bounded Probe

使用显式临时 stores 和受限进程生命周期运行可见 Swing startup path：

```bash
RUN_DIR=/tmp/rustdesk-java-visible-startup
rm -rf "$RUN_DIR"
mkdir -p "$RUN_DIR"
java -jar java-rewrite/build/dist/rustdesk-java-rewrite.jar \
  --profile-store="$RUN_DIR/profiles.properties" \
  --direct-access-settings="$RUN_DIR/options.properties" \
  --file-download-dir="$RUN_DIR/downloads" \
  >"$RUN_DIR/stdout.log" 2>"$RUN_DIR/stderr.log" &
pid=$!
sleep 5
if kill -0 "$pid" 2>/dev/null; then
  echo "visible-ui-process: alive-after-5s pid=$pid"
  kill "$pid"
  wait "$pid" 2>/dev/null || true
  rm -rf "$RUN_DIR"
  exit 0
fi
echo "visible-ui-process: exited-before-5s pid=$pid"
cat "$RUN_DIR/stdout.log"
cat "$RUN_DIR/stderr.log"
rm -rf "$RUN_DIR"
exit 1
```

通过的 probe 会打印：

```text
visible-ui-process: alive-after-5s
```

这证明 foreground Swing startup path 可以进入 running 状态，而不是立刻崩溃。仍然需要目标桌面上的操作员确认窗口可见、可用，并能干净关闭。

## 证据分类

| Startup evidence | Proves | Does not prove |
| --- | --- | --- |
| `--help` | Jar entry point 和 CLI dispatch 存在 | UI 或 Direct IP runtime behavior |
| `--ui-startup-smoke-test` | UI assembly 可在无窗口情况下初始化 | 可见 desktop usability |
| `--deployment-readiness-check` | UI assembly 和 Direct IP loopback 本地 ready | 真实 LAN connectivity |
| `--host-permission-check` | 本地 host capabilities 可用，或明确失败 | 跨机器 workflow success |
| Visible bounded probe | Swing process startup 后仍存活 | 完整手工 UI acceptance |

项目级完成仍需要 `docs/project-completion-evidence-map.md` 中描述的 LAN verification record 和最终 `--project-completion-audit=<record>` 信号。
