package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.net.TestSupport;

import java.nio.file.Files;
import java.nio.file.Path;

public final class LanVerificationRecordValidatorTest {
    public static void main(String[] args) throws Exception {
        emptyTemplateDoesNotPassCompletionValidation();
        recordWithoutPreflightEvidenceDoesNotPassCompletionValidation();
        recordWithoutAutomatedWorkflowEvidenceDoesNotPassCompletionValidation();
        completedRecordPassesCompletionValidation();
        validatesRecordFromPath();
    }

    private static void emptyTemplateDoesNotPassCompletionValidation() {
        LanVerificationRecordValidator.Result result = LanVerificationRecordValidator.validate(
                LanVerificationTemplate.markdown());

        TestSupport.assertFalse(result.valid(), "empty template invalid");
        TestSupport.assertTrue(result.toText().contains("missing host machine details"), "host details issue");
        TestSupport.assertTrue(result.toText().contains("workflow Screen rendering is not PASS or ACCEPTED"), "screen issue");
    }

    private static void recordWithoutPreflightEvidenceDoesNotPassCompletionValidation() {
        String record = completedRecord()
                .replace("Host readiness: passed", "Host readiness:")
                .replace("Host listener: started", "Host listener:")
                .replace("Client endpoint handshake: passed", "Client endpoint handshake:");

        LanVerificationRecordValidator.Result result = LanVerificationRecordValidator.validate(record);

        TestSupport.assertFalse(result.valid(), "missing preflight record invalid");
        TestSupport.assertTrue(result.toText().contains("missing host readiness output"), "readiness issue");
        TestSupport.assertTrue(result.toText().contains("missing host listener output"), "listener issue");
        TestSupport.assertTrue(result.toText().contains("missing client endpoint handshake output"), "handshake issue");
    }

    private static void recordWithoutAutomatedWorkflowEvidenceDoesNotPassCompletionValidation() {
        String record = completedRecord()
                .replace("Automated Direct IP workflow: passed", "Automated Direct IP workflow:");

        LanVerificationRecordValidator.Result result = LanVerificationRecordValidator.validate(record);

        TestSupport.assertFalse(result.valid(), "missing automated workflow record invalid");
        TestSupport.assertTrue(
                result.toText().contains("missing automated Direct IP workflow output"),
                "automated workflow issue");
    }

    private static void completedRecordPassesCompletionValidation() {
        LanVerificationRecordValidator.Result result = LanVerificationRecordValidator.validate(completedRecord());

        TestSupport.assertTrue(result.valid(), "completed record valid");
        TestSupport.assertTrue(result.toText().contains("LAN verification record: valid"), "valid text");
    }

    private static void validatesRecordFromPath() throws Exception {
        Path record = Files.createTempDirectory("rustdesk-java-lan-record").resolve("lan-verification.md");
        Files.writeString(record, completedRecord());

        LanVerificationRecordValidator.Result result = LanVerificationRecordValidator.validate(record);

        TestSupport.assertTrue(result.valid(), "path record valid");
    }

    private static String completedRecord() {
        return LanVerificationTemplate.markdown()
                .replace("- Owner:", "- Owner: QA")
                .replace("- Date:", "- Date: 2026-06-28")
                .replace("- Java version:", "- Java version: OpenJDK 26")
                .replace("- Git revision:", "- Git revision: abc123")
                .replace("- Packaged jar path:", "- Packaged jar path: build/dist/rustdesk-java-rewrite.jar")
                .replace("- Hostname:", "- Hostname: host-lan")
                .replace("- OS/version:", "- OS/version: macOS")
                .replace("- Host IP:", "- Host IP: 192.168.1.50")
                .replace("- Direct IP port:", "- Direct IP port: 21118")
                .replace("- Client IP:", "- Client IP: 192.168.1.51")
                .replace("- Network path to host:", "- Network path to host: same subnet")
                .replace("Host readiness:", "Host readiness: passed")
                .replace("Host listener:", "Host listener: started")
                .replace("Client endpoint handshake:", "Client endpoint handshake: passed")
                .replace("Automated Direct IP workflow:", "Automated Direct IP workflow: passed")
                .replace("| Screen rendering | Client displays current host screen and updates after host screen changes |  |  |",
                        "| Screen rendering | Client displays current host screen and updates after host screen changes | PASS | screenshot reviewed |")
                .replace("| Remote input | Client mouse move/click and keyboard input affect host app |  |  |",
                        "| Remote input | Client mouse move/click and keyboard input affect host app | PASS | host app changed |")
                .replace("| Clipboard | Text copied on one side arrives on the other side |  |  |",
                        "| Clipboard | Text copied on one side arrives on the other side | PASS | text matched |")
                .replace("| File transfer | File upload/download completes with matching name and content |  |  |",
                        "| File transfer | File upload/download completes with matching name and content | PASS | checksum matched |")
                .replace("| Audio | Host audio is received and played on client, or limitation is explicitly accepted |  |  |",
                        "| Audio | Host audio is received and played on client, or limitation is explicitly accepted | ACCEPTED | no audio device on host |")
                .replace("- [ ] Full local verification passed from a clean checkout.",
                        "- [x] Full local verification passed from a clean checkout.")
                .replace("- [ ] Packaged jar configured profiles/settings, ran diagnostics, and started Swing UI.",
                        "- [x] Packaged jar configured profiles/settings, ran diagnostics, and started Swing UI.")
                .replace("- [ ] Host service accepted and served a real remote client on another machine.",
                        "- [x] Host service accepted and served a real remote client on another machine.")
                .replace("- [ ] Screen, input, clipboard, file transfer, and audio workflows were verified on a real LAN.",
                        "- [x] Screen, input, clipboard, file transfer, and audio workflows were verified on a real LAN.")
                .replace("- [ ] Remaining gaps were implemented or explicitly accepted as out of scope.",
                        "- [x] Remaining gaps were implemented or explicitly accepted as out of scope.")
                .replace("Decision:", "Decision: ACCEPTED");
    }
}
