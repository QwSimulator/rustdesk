#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
BUILD_DIR="$ROOT_DIR/build/test-classes"
DIST_JAR="$ROOT_DIR/build/dist/rustdesk-java-rewrite.jar"

# shellcheck source=/dev/null
source "$ROOT_DIR/scripts/lib/build-cleanup.sh"

bash "$ROOT_DIR/scripts/test-build-cleanup.sh"

clean_build_path "$BUILD_DIR"
mkdir -p "$BUILD_DIR"
mkdir -p "$ROOT_DIR/src/main/java"

find "$ROOT_DIR/src/main/java" "$ROOT_DIR/src/test/java" -name '*.java' -print0 \
  | xargs -0 javac -d "$BUILD_DIR"

run_test() {
  java -Djava.awt.headless=true -cp "$BUILD_DIR" "$1"
}

run_socket_test() {
  if [[ "${SKIP_SOCKET_TESTS:-0}" == "1" ]]; then
    echo "skip socket test: $1"
    return
  fi
  run_test "$1"
}

SOCKET_TESTS=(
  com.rustdesk.rewrite.app.WorkspaceApplicationTest
  com.rustdesk.rewrite.app.DirectIpSelfTestTest
  com.rustdesk.rewrite.server.DirectAccessControllerTest
  com.rustdesk.rewrite.server.DirectAccessServerTest
  com.rustdesk.rewrite.session.DirectTcpSessionStarterTest
)

is_socket_test() {
  local test_class="$1"
  local socket_test
  for socket_test in "${SOCKET_TESTS[@]}"; do
    if [[ "$test_class" == "$socket_test" ]]; then
      return 0
    fi
  done
  return 1
}

while IFS= read -r test_file; do
  test_class="${test_file#"$ROOT_DIR/src/test/java/"}"
  test_class="${test_class%.java}"
  test_class="${test_class//\//.}"
  if is_socket_test "$test_class"; then
    run_socket_test "$test_class"
  else
    run_test "$test_class"
  fi
done < <(find "$ROOT_DIR/src/test/java" -name '*Test.java' | sort)

"$ROOT_DIR/scripts/package.sh"
jar tf "$DIST_JAR" | grep -Fx "com/rustdesk/rewrite/app/RustDeskJavaRewriteApp.class" >/dev/null
unzip -p "$DIST_JAR" META-INF/MANIFEST.MF \
  | tr -d '\r' \
  | grep -Fx "Main-Class: com.rustdesk.rewrite.app.RustDeskJavaRewriteApp" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--host-permission-check" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--direct-runner-workflow-self-test" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--list-profiles" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--delete-profile" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--host-permission-guide" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--ui-startup-smoke-test" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--deployment-readiness-check" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--write-lan-verification-template" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--verify-lan-verification-record" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--project-completion-audit" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--direct-workflow-host" >/dev/null
java -jar "$DIST_JAR" --help | grep -F -- "--direct-workflow-client" >/dev/null
CONFIGURE_SMOKE_DIR="$(mktemp -d)"
trap 'rm -rf "$CONFIGURE_SMOKE_DIR"' EXIT
java -jar "$DIST_JAR" \
  --direct-access-settings="$CONFIGURE_SMOKE_DIR/options.properties" \
  --configure-direct-access \
  --direct-access-port=22000 \
  --direct-access-token=secret-code \
  --direct-access-allowed-profile-ids=office-host,lab-host
grep -F "direct-server=true" "$CONFIGURE_SMOKE_DIR/options.properties" >/dev/null
grep -F "direct-access-port=22000" "$CONFIGURE_SMOKE_DIR/options.properties" >/dev/null
grep -F "direct-access-token=secret-code" "$CONFIGURE_SMOKE_DIR/options.properties" >/dev/null
grep -F "direct-access-allowed-profile-ids=office-host,lab-host" "$CONFIGURE_SMOKE_DIR/options.properties" >/dev/null
java -jar "$DIST_JAR" \
  --profile-store="$CONFIGURE_SMOKE_DIR/profiles.properties" \
  --save-profile \
  --profile-id=office-host \
  --profile-name="Office Host" \
  --profile-target=192.168.1.50:21118 \
  --profile-access-token=secret-code
grep -F "profiles.2.id=office-host" "$CONFIGURE_SMOKE_DIR/profiles.properties" >/dev/null
grep -F "profiles.2.name=Office Host" "$CONFIGURE_SMOKE_DIR/profiles.properties" >/dev/null
grep -F "profiles.2.target=192.168.1.50\\:21118" "$CONFIGURE_SMOKE_DIR/profiles.properties" >/dev/null
grep -F "profiles.2.access-token=secret-code" "$CONFIGURE_SMOKE_DIR/profiles.properties" >/dev/null
PROFILE_LIST_OUTPUT="$(java -jar "$DIST_JAR" \
  --profile-store="$CONFIGURE_SMOKE_DIR/profiles.properties" \
  --list-profiles)"
printf '%s' "$PROFILE_LIST_OUTPUT" | grep -F "office-host" >/dev/null
printf '%s' "$PROFILE_LIST_OUTPUT" | grep -F "Office Host" >/dev/null
printf '%s' "$PROFILE_LIST_OUTPUT" | grep -F "192.168.1.50:21118" >/dev/null
if printf '%s' "$PROFILE_LIST_OUTPUT" | grep -F "secret-code" >/dev/null; then
  echo "profile list leaked access token" >&2
  exit 1
fi
java -jar "$DIST_JAR" \
  --profile-store="$CONFIGURE_SMOKE_DIR/profiles.properties" \
  --delete-profile \
  --profile-id=office-host
if grep -F "office-host" "$CONFIGURE_SMOKE_DIR/profiles.properties" >/dev/null; then
  echo "deleted profile still present" >&2
  exit 1
fi
if java -jar "$DIST_JAR" --direct-connection-test=127.0.0.1:1 >/dev/null 2>&1; then
  echo "unreachable direct connection unexpectedly succeeded" >&2
  exit 1
fi
if java -jar "$DIST_JAR" --direct-workflow-client=127.0.0.1:1 >/dev/null 2>&1; then
  echo "unreachable direct workflow client unexpectedly succeeded" >&2
  exit 1
fi
PERMISSION_GUIDE_OUTPUT="$(java -jar "$DIST_JAR" --host-permission-guide)"
printf '%s' "$PERMISSION_GUIDE_OUTPUT" | grep -F "Host Permission Guide" >/dev/null
printf '%s' "$PERMISSION_GUIDE_OUTPUT" | grep -F "Screen Recording" >/dev/null
printf '%s' "$PERMISSION_GUIDE_OUTPUT" | grep -F "Accessibility" >/dev/null
printf '%s' "$PERMISSION_GUIDE_OUTPUT" | grep -F "firewall" >/dev/null
java -Djava.awt.headless=true -jar "$DIST_JAR" \
  --profile-store="$CONFIGURE_SMOKE_DIR/ui-profiles.properties" \
  --direct-access-settings="$CONFIGURE_SMOKE_DIR/ui-options.properties" \
  --file-download-dir="$CONFIGURE_SMOKE_DIR/downloads" \
  --ui-startup-smoke-test
java -jar "$DIST_JAR" \
  --write-lan-verification-template="$CONFIGURE_SMOKE_DIR/lan-verification.md"
grep -F "# RustDesk Java LAN Verification" "$CONFIGURE_SMOKE_DIR/lan-verification.md" >/dev/null
grep -F "Screen rendering" "$CONFIGURE_SMOKE_DIR/lan-verification.md" >/dev/null
"$ROOT_DIR/scripts/lan-evidence-kit.sh" \
  --output-dir="$CONFIGURE_SMOKE_DIR/lan-kit" \
  --host-ip=192.168.1.50 \
  --workflow-port=22000 \
  --host-service-port=21118 >/dev/null
test -x "$CONFIGURE_SMOKE_DIR/lan-kit/scripts/host-workflow.sh"
test -x "$CONFIGURE_SMOKE_DIR/lan-kit/scripts/client-workflow.sh"
test -x "$CONFIGURE_SMOKE_DIR/lan-kit/scripts/final-audit.sh"
grep -F 'KIT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"' "$CONFIGURE_SMOKE_DIR/lan-kit/scripts/host-workflow.sh" >/dev/null
grep -F '> "$KIT_DIR/client/workflow-client.txt" 2>&1' "$CONFIGURE_SMOKE_DIR/lan-kit/scripts/client-workflow.sh" >/dev/null
grep -F "局域网内用 Host 的直连 IP" "$CONFIGURE_SMOKE_DIR/lan-kit/README.md" >/dev/null
grep -F "HOST_IP=192.168.1.50" "$CONFIGURE_SMOKE_DIR/lan-kit/README.md" >/dev/null
if grep -R "secret-code" "$CONFIGURE_SMOKE_DIR/lan-kit" >/dev/null; then
  echo "LAN evidence kit leaked a test token" >&2
  exit 1
fi
if java -jar "$DIST_JAR" \
  --verify-lan-verification-record="$CONFIGURE_SMOKE_DIR/lan-verification.md" >/dev/null 2>&1; then
  echo "empty LAN verification template unexpectedly passed validation" >&2
  exit 1
fi
cat > "$CONFIGURE_SMOKE_DIR/completed-lan-verification.md" <<'EOF'
# RustDesk Java LAN Verification

## Evidence owner

- Owner: QA
- Date: 2026-06-28
- Java version: OpenJDK 26
- Git revision: abc123
- Packaged jar path: build/dist/rustdesk-java-rewrite.jar

## Machines

### Host machine

- Hostname: host-lan
- OS/version: macOS
- Host IP: 192.168.1.50
- Direct IP port: 21118
- Screen Recording permission: granted
- Accessibility permission: granted
- Clipboard permission: granted
- Microphone/audio permission: accepted out of scope

### Client machine

- Hostname: client-lan
- OS/version: macOS
- Client IP: 192.168.1.51
- Network path to host: same subnet

## Preflight commands

Host readiness: passed
Host listener: started
Client endpoint handshake: passed
Automated Direct IP workflow: passed

## Workflow evidence

| Workflow | Evidence to capture | Result | Notes |
| --- | --- | --- | --- |
| Screen rendering | Client displays current host screen and updates after host screen changes | PASS | screenshot reviewed |
| Remote input | Client mouse move/click and keyboard input affect host app | PASS | host app changed |
| Clipboard | Text copied on one side arrives on the other side | PASS | text matched |
| File transfer | File upload/download completes with matching name and content | PASS | checksum matched |
| Audio | Host audio is received and played on client, or limitation is explicitly accepted | ACCEPTED | no audio device on host |

## Completion decision

- [x] Full local verification passed from a clean checkout.
- [x] Packaged jar configured profiles/settings, ran diagnostics, and started Swing UI.
- [x] Host service accepted and served a real remote client on another machine.
- [x] Screen, input, clipboard, file transfer, and audio workflows were verified on a real LAN.
- [x] Remaining gaps were implemented or explicitly accepted as out of scope.

Decision: ACCEPTED
EOF
java -jar "$DIST_JAR" \
  --verify-lan-verification-record="$CONFIGURE_SMOKE_DIR/completed-lan-verification.md" \
  | grep -F "LAN verification record: valid" >/dev/null

if [[ "${SKIP_SOCKET_TESTS:-0}" != "1" ]]; then
  READINESS_OUTPUT="$(java -Djava.awt.headless=true -jar "$DIST_JAR" \
    --profile-store="$CONFIGURE_SMOKE_DIR/readiness-profiles.properties" \
    --direct-access-settings="$CONFIGURE_SMOKE_DIR/readiness-options.properties" \
    --file-download-dir="$CONFIGURE_SMOKE_DIR/readiness-downloads" \
    --deployment-readiness-check)"
  printf '%s' "$READINESS_OUTPUT" | grep -F "profiles: 2" >/dev/null
  printf '%s' "$READINESS_OUTPUT" | grep -F "direct-access: disabled" >/dev/null
  printf '%s' "$READINESS_OUTPUT" | grep -F "ui-startup: ok" >/dev/null
  printf '%s' "$READINESS_OUTPUT" | grep -F "direct-loopback: ok" >/dev/null
  COMPLETION_OUTPUT="$(java -Djava.awt.headless=true -jar "$DIST_JAR" \
    --profile-store="$CONFIGURE_SMOKE_DIR/completion-profiles.properties" \
    --direct-access-settings="$CONFIGURE_SMOKE_DIR/completion-options.properties" \
    --file-download-dir="$CONFIGURE_SMOKE_DIR/completion-downloads" \
    --project-completion-audit="$CONFIGURE_SMOKE_DIR/completed-lan-verification.md")"
  printf '%s' "$COMPLETION_OUTPUT" | grep -F "project-completion: ready" >/dev/null
  printf '%s' "$COMPLETION_OUTPUT" | grep -F "LAN verification record: valid" >/dev/null
  java -Djava.awt.headless=true -jar "$DIST_JAR" --direct-workflow-self-test
  java -Djava.awt.headless=true -jar "$DIST_JAR" --direct-runner-workflow-self-test
fi
