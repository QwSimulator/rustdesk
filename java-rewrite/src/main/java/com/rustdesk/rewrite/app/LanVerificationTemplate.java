package com.rustdesk.rewrite.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class LanVerificationTemplate {
    private LanVerificationTemplate() {
    }

    public static String markdown() {
        return String.join(System.lineSeparator(),
                "# RustDesk Java LAN Verification",
                "",
                "## Evidence owner",
                "",
                "- Owner:",
                "- Date:",
                "- Java version:",
                "- Git revision:",
                "- Packaged jar path:",
                "",
                "## Machines",
                "",
                "### Host machine",
                "",
                "- Hostname:",
                "- OS/version:",
                "- Host IP:",
                "- Direct IP port:",
                "- Screen Recording permission:",
                "- Accessibility permission:",
                "- Clipboard permission:",
                "- Microphone/audio permission:",
                "",
                "### Client machine",
                "",
                "- Hostname:",
                "- OS/version:",
                "- Client IP:",
                "- Network path to host:",
                "",
                "## Preflight commands",
                "",
                "Host readiness:",
                "",
                "- Result:",
                "- Output summary:",
                "",
                "```bash",
                "scripts/run.sh --deployment-readiness-check",
                "```",
                "",
                "Host listener:",
                "",
                "- Result:",
                "- Output summary:",
                "",
                "```bash",
                "scripts/run.sh --host-service",
                "```",
                "",
                "Client endpoint handshake:",
                "",
                "- Result:",
                "- Output summary:",
                "",
                "```bash",
                "scripts/run.sh --direct-connection-test=<host-ip>:21118 --direct-connection-token=<token-if-configured>",
                "```",
                "",
                "Automated Direct IP workflow:",
                "",
                "- Result:",
                "- Output summary:",
                "- Expected success line: `Direct IP workflow client: ok screen=true clipboard=true input=true file=true audio=true`",
                "",
                "```bash",
                "# host machine",
                "scripts/run.sh --direct-workflow-host --direct-access-port=22000 --direct-access-token=<token-if-configured>",
                "",
                "# client machine",
                "scripts/run.sh --direct-workflow-client=<host-ip>:22000 --direct-connection-token=<token-if-configured>",
                "```",
                "",
                "## Workflow evidence",
                "",
                "| Workflow | Evidence to capture | Result | Notes |",
                "| --- | --- | --- | --- |",
                "| Screen rendering | Client displays current host screen and updates after host screen changes |  |  |",
                "| Remote input | Client mouse move/click and keyboard input affect host app |  |  |",
                "| Clipboard | Text copied on one side arrives on the other side |  |  |",
                "| File transfer | File upload/download completes with matching name and content |  |  |",
                "| Audio | Host audio is received and played on client, or limitation is explicitly accepted |  |  |",
                "",
                "## Failure evidence",
                "",
                "- Host service logs:",
                "- Client error output:",
                "- Permission or firewall errors:",
                "- Reproduction steps:",
                "",
                "## Completion decision",
                "",
                "- [ ] Full local verification passed from a clean checkout.",
                "- [ ] Packaged jar configured profiles/settings, ran diagnostics, and started Swing UI.",
                "- [ ] Host service accepted and served a real remote client on another machine.",
                "- [ ] Screen, input, clipboard, file transfer, and audio workflows were verified on a real LAN.",
                "- [ ] Remaining gaps were implemented or explicitly accepted as out of scope.",
                "",
                "Decision:",
                "",
                "") + System.lineSeparator();
    }

    public static void write(Path target) throws IOException {
        if (target == null) {
            throw new IllegalArgumentException("target is required");
        }
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(target, markdown());
    }
}
