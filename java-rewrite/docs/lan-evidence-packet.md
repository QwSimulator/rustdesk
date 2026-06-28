# 两机 LAN 证据包

本文定义真实两机 LAN 验证期间需要收集的证据包。它是最终项目完成审计的交接格式。

配合阅读：

- `docs/lan-verification-runbook.md`：完整步骤；
- `docs/lan-command-sheet.md`：Host/Client 短命令参考；
- `docs/project-completion-evidence-map.md`：审计要求；
- `docs/release-readiness-checklist.md`：readiness 检查；
- `docs/project-release-decision-record.md`：最终发布决策。

## 证据包目录结构

为每个候选版本创建一个目录：

```text
lan-evidence/
  README.md
  lan-verification.md
  host/
    readiness.txt
    permission-check.txt
    permission-guide.txt
    workflow-host.txt
    host-service.txt
    screenshots/
  client/
    workflow-client.txt
    endpoint-handshake.txt
    workflow-notes.txt
    screenshots/
  final/
    verify-lan-record.txt
    project-completion-audit.txt
    cleanup.txt
```

`lan-verification.md` 是权威记录。其他文件是该记录引用的支持证据。

## 证据包 README

`lan-evidence/README.md` 应该标识候选版本：

```markdown
# RustDesk Java LAN Evidence

- Candidate owner:
- Candidate date:
- Git revision:
- Java version:
- Jar file name:
- Jar checksum:
- Host machine:
- Client machine:
- Direct IP host-service port:
- Direct IP workflow port:
- Access token used: yes/no
- LAN verification record: lan-verification.md
```

不要在证据包中保存明文 access token。
`lan-evidence/` 是 release evidence，不是源码交付内容。它应被单独归档，不提交进源码树。

## 本地候选版本证据

把 jar 移动到两台机器之前，先收集本地证据：

```bash
scripts/test.sh > lan-evidence/final/local-test.txt 2>&1
scripts/package.sh > lan-evidence/final/package.txt 2>&1
java -jar build/dist/rustdesk-java-rewrite.jar --help > lan-evidence/final/help.txt 2>&1
```

只有本地验证通过后，才把打包好的 jar 拷贝到两台机器。

## Host 证据

在 Host 机器上收集：

```bash
java -Djava.awt.headless=true -jar rustdesk-java-rewrite.jar \
  --deployment-readiness-check \
  > lan-evidence/host/readiness.txt 2>&1

java -jar rustdesk-java-rewrite.jar \
  --host-permission-check \
  > lan-evidence/host/permission-check.txt 2>&1

java -jar rustdesk-java-rewrite.jar \
  --host-permission-guide \
  > lan-evidence/host/permission-guide.txt 2>&1
```

启动自动 workflow Host 并保存输出：

```bash
java -jar rustdesk-java-rewrite.jar \
  --direct-workflow-host \
  --direct-access-port=22000 \
  --direct-access-token=<token-if-configured> \
  > lan-evidence/host/workflow-host.txt 2>&1
```

交互式 host-service 测试需要保存 listener 输出：

```bash
java -jar rustdesk-java-rewrite.jar \
  --direct-access-port=21118 \
  --direct-access-token=<token-if-configured> \
  --host-service \
  > lan-evidence/host/host-service.txt 2>&1
```

如果 host service 必须保持前台运行，可以在 Client 测试完成后复制或 tee 它的输出。

## Client 证据

在 Client 机器上收集：

```bash
java -jar rustdesk-java-rewrite.jar \
  --direct-workflow-client=<host-ip>:22000 \
  --direct-connection-token=<token-if-configured> \
  > lan-evidence/client/workflow-client.txt 2>&1

java -jar rustdesk-java-rewrite.jar \
  --direct-connection-test=<host-ip>:21118 \
  --direct-connection-token=<token-if-configured> \
  > lan-evidence/client/endpoint-handshake.txt 2>&1
```

workflow client 证据必须包含：

```text
Direct IP workflow client: ok screen=true clipboard=true input=true file=true audio=true
```

在 `lan-evidence/client/workflow-notes.txt` 中记录手工 workflow 备注：

```text
Screen rendering:
Remote input:
Clipboard:
File transfer:
Audio:
Limitations accepted:
```

截图应放在 `client/screenshots/` 或 `host/screenshots/` 下，并在
`lan-verification.md` 中引用。

## 填写 LAN Record

测试前生成模板：

```bash
scripts/run.sh --write-lan-verification-template=lan-evidence/lan-verification.md
```

填写 machine、preflight、workflow、failure 和 completion-decision 的所有部分。
不要留下空字段。

Workflow 结果必须是：

- `PASS`：行为已被实际观察到；
- `ACCEPTED`：本次发布有意接受该限制。

只有写明具体原因时才能使用 `ACCEPTED`。缺少证据不是可接受限制。

## 最终审计证据

填完 `lan-verification.md` 后，从 checkout 中运行：

```bash
scripts/run.sh \
  --verify-lan-verification-record=lan-evidence/lan-verification.md \
  > lan-evidence/final/verify-lan-record.txt 2>&1

scripts/run.sh \
  --project-completion-audit=lan-evidence/lan-verification.md \
  > lan-evidence/final/project-completion-audit.txt 2>&1
```

最终审计证据必须包含：

```text
project-completion: ready
```

然后清理生成的 build 输出：

```bash
scripts/clean.sh
git diff --check
test ! -e java-rewrite/build
```

把命令输出摘要保存到 `lan-evidence/final/cleanup.txt`。

## 证据包拒收规则

如果出现任一情况，拒收证据包：

- `lan-verification.md` 仍是未填写的生成模板；
- Host 和 Client 证据来自同一台机器；
- endpoint 或 workflow 命令目标是 `127.0.0.1`、`localhost` 或仅 loopback 地址；
- 证据中保存了明文 access token；
- workflow 行为空，或标记为 `ACCEPTED` 但没有原因；
- `verify-lan-record.txt` 不包含 `LAN verification record: valid`；
- `project-completion-audit.txt` 不包含 `project-completion: ready`；
- 缺少 cleanup 证据。

只有所有拒收规则都为 false，证据包才算完整。
