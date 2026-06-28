# 两机 LAN 命令速查单

这是执行真实 LAN 验收时给操作员使用的短命令清单。完整流程请看
`lan-verification-runbook.md`，证据目录结构请看
`lan-evidence-packet.md`。

替换下面这些参数值：

- `<host-ip>`：Host 机器的 LAN 地址；
- `<token-if-configured>`：可选的共享访问 token；如果未配置 token，就移除对应 token 参数；
- `22000`：自动 workflow 端口，如有调整请替换；
- `21118`：host-service 端口，如有调整请替换。

不要把明文 token 存进证据文件。

## 1. 本地基线

把 jar 拷贝到两台机器之前，先在 checkout 中运行：

```bash
scripts/test.sh
scripts/package.sh
scripts/run.sh --write-lan-verification-template=lan-evidence/lan-verification.md
```

也可以生成一套可复制到 Host/Client 的证据包和脚本：

```bash
scripts/lan-evidence-kit.sh \
  --output-dir=lan-evidence \
  --host-ip=<host-ip> \
  --workflow-port=22000 \
  --host-service-port=21118
```

该脚本只生成模板和命令，不执行真实 LAN workflow，也不会把明文 token 写入证据包。需要 token 时，在 Host/Client shell 中设置 `RUSTDESK_JAVA_DIRECT_TOKEN`。

然后把 `build/dist/rustdesk-java-rewrite.jar` 拷贝到 Host 和 Client 两台机器。

## 2. Host 机器

创建证据目录：

```bash
mkdir -p lan-evidence/host/screenshots
```

收集 Host readiness 和权限证据：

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

启动自动 workflow Host：

```bash
java -jar rustdesk-java-rewrite.jar \
  --direct-workflow-host \
  --direct-access-port=22000 \
  --direct-access-token=<token-if-configured> \
  > lan-evidence/host/workflow-host.txt 2>&1
```

保持该命令运行，直到 Client workflow 完成。

启动交互式 host service：

```bash
java -jar rustdesk-java-rewrite.jar \
  --direct-access-port=21118 \
  --direct-access-token=<token-if-configured> \
  --host-service \
  > lan-evidence/host/host-service.txt 2>&1
```

在 Client 执行 endpoint 和手工 workflow 检查期间，保持 host service 运行。

## 3. Client 机器

创建证据目录：

```bash
mkdir -p lan-evidence/client/screenshots
```

运行自动 workflow Client：

```bash
java -jar rustdesk-java-rewrite.jar \
  --direct-workflow-client=<host-ip>:22000 \
  --direct-connection-token=<token-if-configured> \
  > lan-evidence/client/workflow-client.txt 2>&1
```

必须出现下面的成功信号：

```text
Direct IP workflow client: ok screen=true clipboard=true input=true file=true audio=true
```

运行 host-service endpoint handshake：

```bash
java -jar rustdesk-java-rewrite.jar \
  --direct-connection-test=<host-ip>:21118 \
  --direct-connection-token=<token-if-configured> \
  > lan-evidence/client/endpoint-handshake.txt 2>&1
```

记录手工 workflow 备注：

```bash
cat > lan-evidence/client/workflow-notes.txt <<'EOF'
Screen rendering:
Remote input:
Clipboard:
File transfer:
Audio:
Limitations accepted:
EOF
```

## 4. 填写 LAN 记录

更新 `lan-evidence/lan-verification.md`，至少填写：

- Host 和 Client 机器信息；
- readiness、host listener、client endpoint、自动 workflow 摘要；
- screen/input/clipboard/file/audio workflow 行，结果必须是 `PASS` 或 `ACCEPTED`；
- 如有失败，填写失败备注；
- completion decision 勾选项。

只有 release owner 明确接受某个限制时，才使用 `ACCEPTED`。

## 5. 最终审计

从 checkout 中运行：

```bash
scripts/run.sh \
  --verify-lan-verification-record=lan-evidence/lan-verification.md \
  > lan-evidence/final/verify-lan-record.txt 2>&1

scripts/run.sh \
  --project-completion-audit=lan-evidence/lan-verification.md \
  > lan-evidence/final/project-completion-audit.txt 2>&1
```

最终必须出现下面的信号：

```text
project-completion: ready
```

清理生成的 build 输出：

```bash
scripts/clean.sh
git diff --check
test ! -e java-rewrite/build
```

把清理结果摘要保存到 `lan-evidence/final/cleanup.txt`。

## 停止条件

遇到下面情况时，停止验收并保留失败证据：

- Host 和 Client 实际上是同一台机器；
- Client 命令使用了 `localhost` 或 `127.0.0.1`；
- workflow client 成功信号缺失；
- 手工 workflow 行无法标记为 `PASS` 或 `ACCEPTED`；
- LAN record validator 失败；
- 最终审计没有输出 `project-completion: ready`。
