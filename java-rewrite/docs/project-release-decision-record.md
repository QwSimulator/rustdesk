# 项目发布决策记录

两机 LAN evidence packet 完成后使用本记录。它是用于判断 Java rewrite 是否可以报告为 project-level complete 的最终人类可读决策说明。

除非下面每个必需 evidence item 都已填写，且最终 audit 打印 `project-completion: ready`，否则不要将 release 标记为 accepted。

## Candidate

- Candidate owner:
- Candidate date:
- Git revision:
- Java version:
- Packaged jar path:
- Jar checksum:
- Host machine:
- Client machine:
- LAN verification record path:
- LAN evidence packet path:

## 证据路径

| 证据 | 路径 | 必需信号 |
| --- | --- | --- |
| Local full test |  | `scripts/test.sh` exits `0` |
| Packaged jar help |  | CLI help prints supported actions |
| Startup smoke test |  | `--ui-startup-smoke-test` exits `0` |
| Deployment readiness |  | `ui-startup: ok` and `direct-loopback: ok` |
| Visible UI probe |  | `visible-ui-process: alive-after-5s` and operator note |
| Host permission evidence |  | permissions granted or accepted |
| Automated workflow host |  | host workflow completed |
| Automated workflow client |  | `Direct IP workflow client: ok screen=true clipboard=true input=true file=true audio=true` |
| Endpoint handshake |  | client endpoint test recorded |
| Manual workflow notes |  | screen/input/clipboard/file/audio rows decided |
| LAN record validation |  | `LAN verification record: valid` |
| Project completion audit |  | `project-completion: ready` |
| Cleanup evidence |  | `scripts/clean.sh`, `git diff --check`, and `test ! -e java-rewrite/build` exit `0` |

## 范围决策

Review `docs/rustdesk-parity-map.md` 和 `docs/implementation-status.md` 中的 known non-parity 和 limited-scope items。

| Scope item | Decision | Notes |
| --- | --- | --- |
| RustDesk ID server compatibility | Accepted out of scope / Required before release |  |
| Relay/NAT traversal | Accepted out of scope / Required before release |  |
| Flutter UI parity | Accepted out of scope / Required before release |  |
| Native installer/signing/bundled runtime | Accepted out of scope / Required before release |  |
| Native codec/capture/audio performance parity | Accepted out of scope / Required before release |  |
| Broader account/device/user policy | Accepted out of scope / Required before release |  |

## Workflow 决策

| Workflow | 结果 | 证据引用 | 决策备注 |
| --- | --- | --- | --- |
| Screen rendering | PASS / ACCEPTED / BLOCKED |  |  |
| Remote input | PASS / ACCEPTED / BLOCKED |  |  |
| Clipboard | PASS / ACCEPTED / BLOCKED |  |  |
| File transfer | PASS / ACCEPTED / BLOCKED |  |  |
| Audio | PASS / ACCEPTED / BLOCKED |  |  |

只有 release owner 有意接受限制时，才使用 `ACCEPTED`。证据缺失、失败或模糊时使用 `BLOCKED`。

## Final Decision

- `[ ]` Accepted for project-level completion.
- `[ ]` Not accepted; missing or failed evidence remains.

Decision owner:

Decision date:

Required follow-up items:

- 

Decision notes:

- 

## Rejection Rules

如果以下任一情况为真，拒绝 release decision：

- `Project completion audit` evidence 不包含 `project-completion: ready`；
- host 和 client evidence 来自同一台机器；
- 任一 workflow row 是 `BLOCKED`；
- 任一 `ACCEPTED` workflow 或 scope item 缺少 release-owner reason；
- evidence packet 中出现 plaintext access-token values；
- cleanup evidence 缺失或失败；
- decision owner 和 decision date 为空。
