# RustDesk Java 发布就绪清单

在报告 Java rewrite 项目级完成之前，使用这份清单做最终检查。它是必要证据的索引，不替代详细 runbook。

## 候选版本元数据

在 release notes 或 LAN verification record 中填写：

- 候选版本负责人:
- 候选版本日期:
- Git revision:
- Java version:
- Packaged jar 路径:
- Host 机器:
- Client 机器:
- LAN verification record 路径:
- LAN evidence packet 路径:

## 必需证据

| 状态 | 要求 | 证据位置 | 通过信号 |
| --- | --- | --- | --- |
| `[ ]` | 干净的本地验证 | `scripts/test.sh` 终端输出 | 命令退出码为 `0` |
| `[ ]` | 已构建 packaged jar | Release candidate 准备期间的 `build/dist/rustdesk-java-rewrite.jar` | `java -jar ... --help` 打印 CLI usage |
| `[ ]` | 自动 Swing 启动路径可用 | `--ui-startup-smoke-test` 输出 | 命令退出码为 `0` |
| `[ ]` | 可见 Swing UI 启动路径可用 | bounded startup probe 输出和 `java -jar build/dist/rustdesk-java-rewrite.jar` 操作员记录 | probe 报告 `visible-ui-process: alive-after-5s`；目标桌面窗口可打开并可正常关闭 |
| `[ ]` | Deployment readiness 通过 | `--deployment-readiness-check` 输出 | 报告包含 `ui-startup: ok` 和 `direct-loopback: ok` |
| `[ ]` | Host 权限已就绪或被接受 | `--host-permission-check` 输出、必要时的 `--host-permission-guide` 备注、LAN record 备注 | 必需桌面能力已授权，或限制被明确接受 |
| `[ ]` | Direct IP host listener 启动 | LAN verification record 的 preflight 部分 | Host listener 命令和输出摘要已记录 |
| `[ ]` | Client endpoint handshake 成功 | LAN verification record 的 preflight 部分 | `--direct-connection-test=<host-ip>:21118` 结果已记录 |
| `[ ]` | 自动两机 workflow 成功 | LAN verification record 的 automated workflow 部分 | Client 输出包含 `Direct IP workflow client: ok screen=true clipboard=true input=true file=true audio=true` |
| `[ ]` | Screen workflow 已接受 | LAN verification record 的 workflow 表 | 行结果为 `PASS` 或带备注的 `ACCEPTED` |
| `[ ]` | Remote input workflow 已接受 | LAN verification record 的 workflow 表 | 行结果为 `PASS` 或带备注的 `ACCEPTED` |
| `[ ]` | Clipboard workflow 已接受 | LAN verification record 的 workflow 表 | 行结果为 `PASS` 或带备注的 `ACCEPTED` |
| `[ ]` | File transfer workflow 已接受 | LAN verification record 的 workflow 表 | 行结果为 `PASS` 或带备注的 `ACCEPTED` |
| `[ ]` | Audio workflow 已接受 | LAN verification record 的 workflow 表 | 行结果为 `PASS` 或带备注的 `ACCEPTED` |
| `[ ]` | LAN record 验证通过 | `--verify-lan-verification-record=<path>` 输出 | `LAN verification record: valid` |
| `[ ]` | Project completion audit 通过 | `--project-completion-audit=<path>` 输出 | `project-completion: ready` |
| `[ ]` | LAN evidence packet 完整 | `docs/lan-evidence-packet.md` 定义的 packet 目录 | 必需 host、client、final、cleanup 文件均存在 |
| `[ ]` | 工作区 build artifacts 已清理 | `scripts/clean.sh` 后运行 `test ! -e java-rewrite/build` | 两个命令退出码均为 `0` |
| `[ ]` | Patch 无 whitespace 错误 | `git diff --check` | 命令退出码为 `0` |

## 完成决策

除非上面每一行必需证据都已勾选，否则不要报告项目级完成。最终接受决策记录在
`docs/project-release-decision-record.md` 中。

完成决策:

- `[ ]` 接受为项目级完成
- `[ ]` 不接受，仍缺少证据

决策负责人:

决策日期:

备注:

## 相关文档

- `docs/design.md`
- `docs/protocol-and-module-design.md`
- `docs/startup-verification-guide.md`
- `docs/operations-runbook.md`
- `docs/lan-verification-runbook.md`
- `docs/lan-command-sheet.md`
- `docs/lan-evidence-packet.md`
- `docs/project-completion-evidence-map.md`
- `docs/project-release-decision-record.md`
- `docs/rustdesk-parity-map.md`
