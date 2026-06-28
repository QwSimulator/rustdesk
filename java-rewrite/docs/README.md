# RustDesk Java 文档索引

这个索引按读者和任务组织 Java 重写项目的文档。需要判断该看哪份文档时，先从这里进入。

## 首次阅读

| 需求 | 文档 |
| --- | --- |
| 理解项目范围、整体架构、验证策略和当前缺口 | `design.md` |
| 查看已实现能力、验证证据和剩余项目级缺口 | `implementation-status.md` |
| 对照 RustDesk 原项目源码区域与 Java rewrite 当前范围 | `rustdesk-parity-map.md` |

## 架构与实现

| 需求 | 文档 |
| --- | --- |
| 包边界、Direct IP 流程、协议消息和验证归属 | `protocol-and-module-design.md` |
| Direct IP 认证、帧加密、allowlist、输出脱敏和安全限制 | `security-and-access-control.md` |
| Swing UI、profile 工作流、Direct IP 控件和远控工作流行为 | `ui-and-workflow-design.md` |
| JDK-only jar 打包、清理、服务分发边界和暂不包含的产品化工作 | `packaging-and-distribution-design.md` |

## 运行与运维

| 需求 | 文档 |
| --- | --- |
| 构建、启动、运行、排障和停止 Java rewrite | `operations-runbook.md` |
| 收集启动证据，执行有边界的可见 UI 启动探针 | `startup-verification-guide.md` |
| 安装或移除 macOS LaunchAgent 与 Linux systemd user service | `operations-runbook.md` 和 `packaging-and-distribution-design.md` |

## 两机 LAN 验收

| 需求 | 文档 |
| --- | --- |
| 完整两机 LAN 验证流程 | `lan-verification-runbook.md` |
| Host/Client 命令速查 | `lan-command-sheet.md` |
| 生成证据目录、验收脚本和 LAN record 模板 | `../scripts/lan-evidence-kit.sh` |
| 证据包目录结构和拒收规则 | `lan-evidence-packet.md` |
| 项目完成要求到证据的审计映射 | `project-completion-evidence-map.md` |

## 发布决策

| 需求 | 文档 |
| --- | --- |
| 报告项目级完成前的最终证据清单 | `release-readiness-checklist.md` |
| 人工可读的项目完成决策记录 | `project-release-decision-record.md` |
| RustDesk parity 与 intentional non-parity 范围决策 | `rustdesk-parity-map.md` |

## 测试与质量

| 需求 | 文档 |
| --- | --- |
| 测试分层、socket 测试模式、jar smoke 覆盖和质量门禁 | `testing-and-quality-strategy.md` |
| 清理与可重复构建要求 | `packaging-and-distribution-design.md` |

## 完成规则

本 Java rewrite 只有在本地测试、启动、打包和清理门禁通过后，才能称为本地就绪。只有真实两台机器的 LAN 验证记录通过，并且最终审计输出下面信号后，才能称为项目级完成：

```text
project-completion: ready
```

本地 loopback 测试、生成出来但未填写的模板、以及测试脚本内置的示例 LAN record，都不能替代真实两机 LAN 证据。
