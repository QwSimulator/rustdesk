# RustDesk Java 安全与访问控制

本文说明 Java rewrite 为 Direct IP LAN 部署目标实现的安全控制。范围刻意限定在当前 Java 实现内，不声称兼容 RustDesk ID servers、relays 或更完整的 account/device management。

## 安全目标

- 只有 host 配置为监听时才接受 Direct IP 连接。
- 可选要求共享 access token，且不在 wire 上发送 token 本身。
- 在 host 进程内拒绝重复播放的 token proof。
- 配置 access token 时加密 remote desktop frames。
- 在 CLI listing 和 readiness output 中避免打印已保存 access tokens。
- 项目级完成必须由真实 LAN evidence 门禁控制，而不是只依赖 loopback tests。

## 信任边界

| Boundary | Trusted side | Untrusted side | Control |
| --- | --- | --- | --- |
| Host settings file | Local host operator | Remote client | 仅当 `direct-server=true` 时 host 才监听 |
| Direct IP socket | Host process | Network peer | Client hello parsing、token proof、allowlist、authorizer |
| Remote desktop channel | 已接受的 host/client pair | Network observers | 配置 token 时使用 AES-GCM frame wrapping |
| Profile store | Local user account | Shell/UI consumers | `--list-profiles` 省略 access tokens |
| Completion gate | Release owner | Incomplete evidence | LAN record validator 和 project-completion audit |

## Direct IP 认证

未配置 host access token 时，只有 `access-token-nonce` 和 `access-token-proof` 都缺失，host 才接受 client hello。

配置 host access token 时：

1. Client 生成随机 16-byte nonce，并以 32 hex characters 发送。
2. Client 对以下字段计算 HMAC-SHA256 proof：
   - profile id
   - profile name
   - target
   - nonce
3. Host 使用其配置的 token 重新计算 proof。
4. Host 使用 `MessageDigest.isEqual` 比较 expected proof 和 provided proof。
5. Host 记住已接受的 `nonce + proof` pair，并在进程内拒绝重复 proof。

Access token 本身永远不会在 client hello 中发送。

## Frame 加密

如果配置了 access token 且 handshake 被接受，双方都会用 `SecureRemoteSessionHandle` 包装 session。

- Key material 由 access token 和 session context 经过 SHA-256 派生。
- 每个 frame 使用 AES/GCM/NoPadding。
- 每个 encrypted frame 包含：
  - magic header `RDJ-ENC/1`
  - random 12-byte nonce
  - ciphertext 和 128-bit GCM tag
- Magic header 作为 additional authenticated data 参与认证。
- 认证失败会表现为 I/O failure，并终止正常 message processing。

未配置 access token 时，frames 不会由该 wrapper 加密。

## Authorization 和 Allowlist

认证后，host 可以应用两层检查：

- `direct-access-allowed-profile-ids` 限制可接受的 client profile ids。
- `IncomingDirectSessionAuthorizer` 允许 app/UI approve 或 reject 已解析的 client hello。

在 Swing mode 中，incoming sessions 可在接受前展示给操作员。在 unattended host-service wiring 中，当前装配使用 allow-all authorizer，并叠加已配置 token 和 profile allowlist。

## Token Handling 和 Output Hygiene

当操作员配置 Direct IP access 或保存 profile 时，CLI 可能把 tokens 写入本地 properties files。这些文件必须由正常 OS user-account permissions 保护。

以下输出有意避免打印 token values：

- `--list-profiles`
- `--deployment-readiness-check`
- `--project-completion-audit`

Readiness output 只用 `configured` 或 `not-configured` 报告 token state。

## 证据门禁

安全敏感的完成声明需要证据：

- `scripts/test.sh` 验证 token proof handling、encrypted session behavior、Direct IP loopback behavior 和 packaged jar smoke checks。
- `--deployment-readiness-check` 确认本地 UI startup 和 Direct IP loopback readiness，且不打印 token values。
- `--verify-lan-verification-record=<path>` 拒绝未填写的 LAN evidence。
- `--project-completion-audit=<path>` 在打印 `project-completion: ready` 前合并 readiness 和 LAN record validation。

## 已知限制

- 没有 RustDesk ID server、relay server、NAT traversal 或 public device identity system。
- 没有多用户 account、role 或 policy engine；只提供 access token、profile id allowlist 和 authorizer hook。
- Java rewrite 不会对本地 properties files 中保存的 access tokens 做额外 at-rest encryption。
- Replay tracking 是 in-memory 且 process-local。
- 未配置 token 的 Direct IP connections 不会由 `SecureRemoteSessionHandle` 加密。
- Host-service mode 当前依赖外部 service management 和本地 OS permissions 来完成 process isolation 与 persistence。

## 运维建议

- 每个真实 LAN host 都配置 access token。
- 当操作员知道预期 client profiles 时，限制 `direct-access-allowed-profile-ids`。
- 使用本地用户账号权限保护 profile 和 settings files。
- 仅在 `--host-permission-check` 和 `--deployment-readiness-check` 通过后启用 host-service autostart。
- 将填写好的 LAN verification record 和最终 project-completion audit output 与 release evidence 一起保存。
