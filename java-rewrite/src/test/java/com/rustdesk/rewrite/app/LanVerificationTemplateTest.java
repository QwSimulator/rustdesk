package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.net.TestSupport;

import java.nio.file.Files;
import java.nio.file.Path;

public final class LanVerificationTemplateTest {
    public static void main(String[] args) throws Exception {
        templateCapturesProjectCompletionEvidenceWithoutSecrets();
        writesTemplateToRequestedPath();
    }

    private static void templateCapturesProjectCompletionEvidenceWithoutSecrets() {
        String content = LanVerificationTemplate.markdown();

        TestSupport.assertTrue(content.contains("# RustDesk Java LAN Verification"), "title");
        TestSupport.assertTrue(content.contains("Host machine"), "host section");
        TestSupport.assertTrue(content.contains("Client machine"), "client section");
        TestSupport.assertTrue(content.contains("scripts/run.sh --deployment-readiness-check"), "readiness command");
        TestSupport.assertTrue(content.contains("scripts/run.sh --host-service"), "host service command");
        TestSupport.assertTrue(content.contains("--direct-connection-test=<host-ip>:21118"), "connection test command");
        TestSupport.assertTrue(content.contains("--direct-workflow-host"), "workflow host command");
        TestSupport.assertTrue(content.contains("--direct-workflow-client=<host-ip>:22000"), "workflow client command");
        TestSupport.assertTrue(content.contains("Screen rendering"), "screen workflow");
        TestSupport.assertTrue(content.contains("Remote input"), "input workflow");
        TestSupport.assertTrue(content.contains("Clipboard"), "clipboard workflow");
        TestSupport.assertTrue(content.contains("File transfer"), "file workflow");
        TestSupport.assertTrue(content.contains("Audio"), "audio workflow");
        TestSupport.assertTrue(content.contains("Completion decision"), "completion decision");
        TestSupport.assertFalse(content.toLowerCase().contains("secret-code"), "no example secret");
    }

    private static void writesTemplateToRequestedPath() throws Exception {
        Path target = Files.createTempDirectory("rustdesk-java-lan-template").resolve("lan-verification.md");

        LanVerificationTemplate.write(target);

        String content = Files.readString(target);
        TestSupport.assertTrue(content.contains("# RustDesk Java LAN Verification"), "template written");
        TestSupport.assertTrue(content.contains("Evidence owner"), "evidence owner field");
    }
}
