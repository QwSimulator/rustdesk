# RustDesk Java LAN 验证 Runbook

这份 runbook 把项目级完成门禁拆成可重复执行的两机流程。它应该在本地验证通过之后、宣布 Java rewrite 项目级完成之前执行。

证据目录结构和最终交接文件请看 `lan-evidence-packet.md`。短命令参考请看
`lan-command-sheet.md`。

## 前置条件

- 两台机器位于同一个可达 LAN。
- 两台机器都已安装 OpenJDK 26。
- 同一个 `rustdesk-java-rewrite.jar` 已拷贝到两台机器。
- Host OS 已授予 screen capture、remote input、clipboard、audio 所需权限；如果平台要求这些权限，必须先处理。
- 选定一个 Direct IP workflow 端口，例如 `22000`。
- 如需 token，访问 token 必须通过带外方式共享。

## 本地基线

开始 LAN 测试前，在干净 checkout 中运行：

```bash
scripts/test.sh
scripts/run.sh --deployment-readiness-check
scripts/run.sh --write-lan-verification-template=lan-verification.md
```

如果希望把 Host/Client 命令和 evidence 目录一次性生成出来，可以运行：

```bash
scripts/lan-evidence-kit.sh \
  --output-dir=lan-evidence \
  --host-ip=<host-ip>
```

生成的 kit 只是验收辅助工具，不会替代真实两机测试，也不会把明文 token 写入证据。需要 token 时，在执行 Host/Client 脚本的 shell 中设置 `RUSTDESK_JAVA_DIRECT_TOKEN`。

把本地验证结果和 readiness 摘要写入 `lan-verification.md`。

## Host 机器

在 `lan-verification.md` 中记录 Host 字段：

- hostname
- OS/version
- LAN IP address
- Direct IP port
- Screen Recording、Accessibility/input、Clipboard、Microphone/audio 权限状态

启动自动单 Client workflow listener：

```bash
java -jar rustdesk-java-rewrite.jar \
  --direct-workflow-host \
  --direct-access-port=22000 \
  --direct-access-token=<token-if-configured>
```

保持该命令运行，直到 Client workflow 完成。把成功输出写入 LAN record 的 automated workflow 部分。

交互式 host-service 测试使用：

```bash
java -jar rustdesk-java-rewrite.jar \
  --direct-access-port=21118 \
  --direct-access-token=<token-if-configured> \
  --host-service
```

如果 Host 在开始监听前失败，先修复输出中报告的权限或端口问题，再重新运行 Host 命令。

## Client 机器

在 `lan-verification.md` 中记录 Client 字段：

- hostname
- OS/version
- LAN IP address
- network path to host

让自动 workflow Client 连接 Host workflow 端口：

```bash
java -jar rustdesk-java-rewrite.jar \
  --direct-workflow-client=<host-ip>:22000 \
  --direct-connection-token=<token-if-configured>
```

必须得到下面的成功输出：

```text
Direct IP workflow client: ok screen=true clipboard=true input=true file=true audio=true
```

然后验证交互式 host-service endpoint：

```bash
java -jar rustdesk-java-rewrite.jar \
  --direct-connection-test=<host-ip>:21118 \
  --direct-connection-token=<token-if-configured>
```

把两个命令的结果摘要写入 LAN record 的 preflight 部分。

## 交互式 Workflow 证据

填写 `lan-verification.md` 中的 workflow evidence 表：

- Screen rendering：Client 能看到 Host 屏幕，并且 Host 侧可见变化后 Client 有更新。
- Remote input：Client 的鼠标或键盘操作会影响 Host 侧应用。
- Clipboard：一侧复制的文本可以传到另一侧。
- File transfer：上传或下载的文件名称和内容符合预期。
- Audio：Host audio 能在 Client 播放；如果限制被接受，必须写明原因。

每一行都必须标记为 `PASS` 或 `ACCEPTED`。只有当限制对本次发布是有意接受的，才使用 `ACCEPTED`；缺少证据不能写成 `ACCEPTED`。

## 最终门禁

填完 LAN record 后运行：

```bash
scripts/run.sh --verify-lan-verification-record=lan-verification.md
scripts/run.sh --project-completion-audit=lan-verification.md
```

只有最终审计输出下面信号时，才能报告 Java rewrite 项目级完成：

```text
project-completion: ready
```

把填好的 `lan-verification.md` 和 evidence packet 一起保存为 release evidence。
