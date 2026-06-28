#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
OUTPUT_DIR="$ROOT_DIR/lan-evidence"
HOST_IP=""
WORKFLOW_PORT="22000"
HOST_SERVICE_PORT="21118"

usage() {
  cat <<'USAGE'
Usage: scripts/lan-evidence-kit.sh [options]

Generate a two-machine LAN evidence kit for the Direct IP Java rewrite.

Options:
  --output-dir=<path>          Evidence directory to create. Default: ./lan-evidence
  --host-ip=<ip>               Host LAN IP to place in client commands.
  --workflow-port=<port>       Automated workflow port. Default: 22000
  --host-service-port=<port>   Interactive host-service port. Default: 21118
  --help                       Print this help.

The generated scripts never store a plaintext token. If a token is needed,
set RUSTDESK_JAVA_DIRECT_TOKEN in the shell that runs the host/client script.
USAGE
}

for arg in "$@"; do
  case "$arg" in
    --output-dir=*)
      OUTPUT_DIR="${arg#*=}"
      ;;
    --host-ip=*)
      HOST_IP="${arg#*=}"
      ;;
    --workflow-port=*)
      WORKFLOW_PORT="${arg#*=}"
      ;;
    --host-service-port=*)
      HOST_SERVICE_PORT="${arg#*=}"
      ;;
    --help)
      usage
      exit 0
      ;;
    *)
      echo "unknown option: $arg" >&2
      usage >&2
      exit 2
      ;;
  esac
done

mkdir -p \
  "$OUTPUT_DIR/host/screenshots" \
  "$OUTPUT_DIR/client/screenshots" \
  "$OUTPUT_DIR/final" \
  "$OUTPUT_DIR/scripts"

"$ROOT_DIR/scripts/run.sh" \
  --write-lan-verification-template="$OUTPUT_DIR/lan-verification.md" >/dev/null

cat >"$OUTPUT_DIR/scripts/host-workflow.sh" <<EOF
#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="\$(cd "\$(dirname "\$0")" && pwd)"
KIT_DIR="\$(cd "\$SCRIPT_DIR/.." && pwd)"
JAR_PATH="\${JAR_PATH:-\$KIT_DIR/../rustdesk-java-rewrite.jar}"
TOKEN_ARGS=()
if [[ -n "\${RUSTDESK_JAVA_DIRECT_TOKEN:-}" ]]; then
  TOKEN_ARGS=(--direct-access-token="\$RUSTDESK_JAVA_DIRECT_TOKEN")
fi

mkdir -p "\$KIT_DIR/host"
java -jar "\$JAR_PATH" \\
  --direct-workflow-host \\
  --direct-access-port=$WORKFLOW_PORT \\
  "\${TOKEN_ARGS[@]}" \\
  > "\$KIT_DIR/host/workflow-host.txt" 2>&1
EOF

cat >"$OUTPUT_DIR/scripts/host-service.sh" <<EOF
#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="\$(cd "\$(dirname "\$0")" && pwd)"
KIT_DIR="\$(cd "\$SCRIPT_DIR/.." && pwd)"
JAR_PATH="\${JAR_PATH:-\$KIT_DIR/../rustdesk-java-rewrite.jar}"
TOKEN_ARGS=()
if [[ -n "\${RUSTDESK_JAVA_DIRECT_TOKEN:-}" ]]; then
  TOKEN_ARGS=(--direct-access-token="\$RUSTDESK_JAVA_DIRECT_TOKEN")
fi

mkdir -p "\$KIT_DIR/host"
java -jar "\$JAR_PATH" \\
  --direct-access-port=$HOST_SERVICE_PORT \\
  "\${TOKEN_ARGS[@]}" \\
  --host-service \\
  > "\$KIT_DIR/host/host-service.txt" 2>&1
EOF

cat >"$OUTPUT_DIR/scripts/client-workflow.sh" <<EOF
#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="\$(cd "\$(dirname "\$0")" && pwd)"
KIT_DIR="\$(cd "\$SCRIPT_DIR/.." && pwd)"
JAR_PATH="\${JAR_PATH:-\$KIT_DIR/../rustdesk-java-rewrite.jar}"
HOST_IP="\${HOST_IP:-$HOST_IP}"
if [[ -z "\$HOST_IP" ]]; then
  echo "HOST_IP is required. Set HOST_IP or regenerate the kit with --host-ip=<ip>." >&2
  exit 2
fi
TOKEN_ARGS=()
if [[ -n "\${RUSTDESK_JAVA_DIRECT_TOKEN:-}" ]]; then
  TOKEN_ARGS=(--direct-connection-token="\$RUSTDESK_JAVA_DIRECT_TOKEN")
fi

mkdir -p "\$KIT_DIR/client"
java -jar "\$JAR_PATH" \\
  --direct-workflow-client="\$HOST_IP:$WORKFLOW_PORT" \\
  "\${TOKEN_ARGS[@]}" \\
  > "\$KIT_DIR/client/workflow-client.txt" 2>&1
EOF

cat >"$OUTPUT_DIR/scripts/client-endpoint.sh" <<EOF
#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="\$(cd "\$(dirname "\$0")" && pwd)"
KIT_DIR="\$(cd "\$SCRIPT_DIR/.." && pwd)"
JAR_PATH="\${JAR_PATH:-\$KIT_DIR/../rustdesk-java-rewrite.jar}"
HOST_IP="\${HOST_IP:-$HOST_IP}"
if [[ -z "\$HOST_IP" ]]; then
  echo "HOST_IP is required. Set HOST_IP or regenerate the kit with --host-ip=<ip>." >&2
  exit 2
fi
TOKEN_ARGS=()
if [[ -n "\${RUSTDESK_JAVA_DIRECT_TOKEN:-}" ]]; then
  TOKEN_ARGS=(--direct-connection-token="\$RUSTDESK_JAVA_DIRECT_TOKEN")
fi

mkdir -p "\$KIT_DIR/client"
java -jar "\$JAR_PATH" \\
  --direct-connection-test="\$HOST_IP:$HOST_SERVICE_PORT" \\
  "\${TOKEN_ARGS[@]}" \\
  > "\$KIT_DIR/client/endpoint-handshake.txt" 2>&1
EOF

cat >"$OUTPUT_DIR/scripts/final-audit.sh" <<EOF
#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="\$(cd "\$(dirname "\$0")" && pwd)"
KIT_DIR="\$(cd "\$SCRIPT_DIR/.." && pwd)"
CHECKOUT_DIR="\${CHECKOUT_DIR:-$ROOT_DIR}"
RECORD_PATH="\${RECORD_PATH:-\$KIT_DIR/lan-verification.md}"

mkdir -p "\$KIT_DIR/final"
"\$CHECKOUT_DIR/scripts/run.sh" \\
  --verify-lan-verification-record="\$RECORD_PATH" \\
  > "\$KIT_DIR/final/verify-lan-record.txt" 2>&1
"\$CHECKOUT_DIR/scripts/run.sh" \\
  --project-completion-audit="\$RECORD_PATH" \\
  > "\$KIT_DIR/final/project-completion-audit.txt" 2>&1
EOF

chmod +x "$OUTPUT_DIR"/scripts/*.sh

HOST_IP_TEXT="$HOST_IP"
if [[ -z "$HOST_IP_TEXT" ]]; then
  HOST_IP_TEXT="<set HOST_IP on the client machine>"
fi

cat >"$OUTPUT_DIR/README.md" <<EOF
# RustDesk Java LAN Evidence Kit

目标：在同一局域网内用 Host 的直连 IP 验证 Java rewrite，不使用互联网中继服务、RustDesk ID server、relay 或 NAT traversal。

## 产物

- \`lan-verification.md\`：项目级完成审计所需的 LAN 验收记录模板。
- \`scripts/host-workflow.sh\`：Host 机器自动 workflow listener。
- \`scripts/client-workflow.sh\`：Client 机器自动 workflow probe。
- \`scripts/host-service.sh\`：Host 机器交互式 Direct IP host service。
- \`scripts/client-endpoint.sh\`：Client 机器 endpoint handshake 检查。
- \`scripts/final-audit.sh\`：填写记录后的最终验证和 project-completion audit。

## 使用方式

1. 先运行完整本地验证并构建 jar：

   \`\`\`bash
   scripts/test.sh
   scripts/package.sh
   \`\`\`

2. 把 \`build/dist/rustdesk-java-rewrite.jar\` 和本目录复制到 Host、Client 两台机器。

3. 如需 token，不要写进证据文件；在运行脚本前设置：

   \`\`\`bash
   export RUSTDESK_JAVA_DIRECT_TOKEN='<token>'
   \`\`\`

4. Host 机器运行自动 workflow：

   \`\`\`bash
   cd <copied-kit-parent>
   JAR_PATH=./rustdesk-java-rewrite.jar ./lan-evidence/scripts/host-workflow.sh
   \`\`\`

5. Client 机器运行自动 workflow：

   \`\`\`bash
   cd <copied-kit-parent>
   HOST_IP=$HOST_IP_TEXT JAR_PATH=./rustdesk-java-rewrite.jar ./lan-evidence/scripts/client-workflow.sh
   \`\`\`

   成功输出必须包含：

   \`\`\`text
   Direct IP workflow client: ok screen=true clipboard=true input=true file=true audio=true
   \`\`\`

6. Host 机器启动交互式 host service，Client 机器运行 endpoint 检查，然后完成 screen/input/clipboard/file/audio 手工验收。

7. 填写 \`lan-verification.md\` 后，在 checkout 中运行：

   \`\`\`bash
   CHECKOUT_DIR=<checkout-java-rewrite-path> ./lan-evidence/scripts/final-audit.sh
   \`\`\`

   最终必须在 \`final/project-completion-audit.txt\` 中看到：

   \`\`\`text
   project-completion: ready
   \`\`\`
EOF

echo "$OUTPUT_DIR"
