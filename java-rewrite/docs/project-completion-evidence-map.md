# 项目完成证据映射

本文把 Java rewrite completion requirements 映射到能够证明或阻塞它们的精确证据。声明项目级完成前，把它作为最终审计索引。

该映射有意比本地测试成功更严格。本地自动化可以证明 Java modules、packaged jar 和 loopback Direct IP behavior；但它不能证明真实 host 服务过单独的 LAN client。最后一步需要已填写的 LAN verification record 和通过的 project-completion audit。

## 证据状态

| 状态 | 含义 |
| --- | --- |
| `Local-ready` | 由当前 checkout 的本地命令证明。 |
| `LAN-required` | 代码已存在，但验收需要 two-machine LAN record。 |
| `Accepted-scope` | Release owner 在 LAN record 中明确接受某项限制。 |
| `Blocked` | 证据缺失、矛盾或验证失败。 |

不确定或间接证据一律视为 `Blocked`。

## Completion Requirements

| 要求 | 必需证据 | 通过信号 | 阻塞信号 |
| --- | --- | --- | --- |
| JDK-only build works | `scripts/test.sh` output | Command exits `0` and builds `build/dist/rustdesk-java-rewrite.jar` | Compile、test、jar 或 smoke check failure |
| Packaged jar exposes the supported CLI | `scripts/test.sh` jar smoke section | Help 和 action smoke checks 通过，包含 profile、Direct IP、readiness、LAN record、permission guide 和 workflow actions | Missing help output 或 failed jar action |
| Swing startup path is assembled | `--ui-startup-smoke-test` 和 `docs/startup-verification-guide.md` 中的 bounded visible startup probe | Smoke test exits `0`；visible probe reports `visible-ui-process: alive-after-5s`；operator confirms the window opens and closes cleanly | Headless smoke failure、process exits early，或 operator cannot see/use the window |
| Direct IP local transport works | 未设置 `SKIP_SOCKET_TESTS=1` 的完整 `scripts/test.sh` | Loopback socket tests 和 Direct IP workflow self-tests 通过 | Socket tests skipped、blocked 或 failing |
| Host deployment preflight is ready | `--deployment-readiness-check` | Report includes `ui-startup: ok` and `direct-loopback: ok` | Readiness check fails 或 token/profile output leaks secrets |
| Host permissions are ready or accepted | `--host-permission-check`、`--host-permission-guide` notes、LAN record permission fields | Required screen capture、input、clipboard、audio 和 firewall conditions 已授权或被明确接受 | Permission failure without remediation notes or acceptance decision |
| Host listener starts on the target LAN machine | LAN record preflight section | Host command and observed listener result are summarized | Host command missing、failed，或 only on loopback |
| Client reaches the real host endpoint | LAN record preflight section | 从 client machine 记录 `--direct-connection-test=<host-ip>:21118` result | Endpoint test missing、failed，或 run against localhost only |
| Automated two-machine protocol workflow works | LAN record automated workflow section | Client output includes `Direct IP workflow client: ok screen=true clipboard=true input=true file=true audio=true` | Output missing、failed、edited without source notes，或 run on one machine only |
| Interactive screen workflow is accepted | LAN record workflow table | Screen row is `PASS` or `ACCEPTED` with notes | Blank result、failed result，或 acceptance without reason |
| Interactive remote input workflow is accepted | LAN record workflow table | Remote input row is `PASS` or `ACCEPTED` with notes | Blank result、failed result，或 missing OS permission acceptance |
| Interactive clipboard workflow is accepted | LAN record workflow table | Clipboard row is `PASS` or `ACCEPTED` with notes | Blank result、failed result，或 no transfer evidence |
| Interactive file transfer workflow is accepted | LAN record workflow table | File transfer row is `PASS` or `ACCEPTED` with notes | Blank result、failed result，或 no name/content match evidence |
| Interactive audio workflow is accepted | LAN record workflow table | Audio row is `PASS` or `ACCEPTED` with notes | Blank result、failed result，或 no limitation decision |
| Known scope gaps are accepted | LAN record completion decision 和 `docs/implementation-status.md` | Remaining gaps are checked as implemented or accepted out of scope | Gaps are unreviewed 或 contradicted by release notes |
| LAN record shape is valid | `--verify-lan-verification-record=<path>` | Output includes `LAN verification record: valid` | Validator rejects missing fields、unchecked decisions 或 incomplete workflow rows |
| Final project audit passes | `--project-completion-audit=<path>` | Output includes `project-completion: ready` | Output includes `project-completion: incomplete` 或 command exits non-zero |
| Workspace is clean of generated build output | `scripts/clean.sh`, `test ! -e java-rewrite/build`, `git diff --check` | Cleanup 和 whitespace checks exit `0` | Stale `build/` remains 或 whitespace check fails |

## 审计顺序

按以下顺序收集证据：

1. 从 `java-rewrite/` 运行完整本地验证：

   ```bash
   scripts/test.sh
   ```

2. Package 和 startup evidence：

   ```bash
   scripts/package.sh
   java -jar build/dist/rustdesk-java-rewrite.jar --help
   java -Djava.awt.headless=true -jar build/dist/rustdesk-java-rewrite.jar --ui-startup-smoke-test
   java -Djava.awt.headless=true -jar build/dist/rustdesk-java-rewrite.jar --deployment-readiness-check
   java -jar build/dist/rustdesk-java-rewrite.jar --host-permission-check
   java -jar build/dist/rustdesk-java-rewrite.jar --host-permission-guide
   ```

3. 执行 `docs/startup-verification-guide.md` 中的 visible UI operator probe。

4. 执行 `docs/lan-verification-runbook.md` 中的 two-machine LAN procedure，并按 `docs/lan-evidence-packet.md` 组织 evidence。

5. 验证已填写 LAN record：

   ```bash
   scripts/run.sh --verify-lan-verification-record=lan-verification.md
   ```

6. 最终 audit：

   ```bash
   scripts/run.sh --project-completion-audit=lan-verification.md
   ```

7. 填写 `docs/project-release-decision-record.md` 中的 final release decision record。

8. Cleanup：

   ```bash
   scripts/clean.sh
   git diff --check
   test ! -e java-rewrite/build
   ```

## 不可接受的替代证据

不要把以下内容作为项目级完成证明：

- 单独的 `SKIP_SOCKET_TESTS=1 scripts/test.sh`；
- 用 loopback Direct IP tests 替代 two-machine LAN record；
- 未填写的 generated LAN verification template；
- `scripts/test.sh` 中的 completed sample LAN record；
- 未被 LAN record 引用的 screenshots 或 notes；
- 未组织进 LAN evidence packet 的零散 command output；
- 只有通过的 `--verify-lan-verification-record`，但没有最终 `--project-completion-audit`；
- 基于 localhost-only evidence 生成的 final audit。

## 当前项目状态

Java rewrite 只有在本地命令通过后才是 `Local-ready`。同一 revision 还必须拥有真实 two-machine LAN record，且 `--project-completion-audit=<record>` 打印以下内容后，才成为项目级完成：

```text
project-completion: ready
```
