package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.config.DirectAccessSettings;
import com.rustdesk.rewrite.config.FileDirectAccessSettingsRepository;
import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.workspace.FileWorkspaceProfileRepository;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class DeploymentReadinessCheckTest {
    public static void main(String[] args) throws Exception {
        readinessReportSummarizesLocalDeploymentWithoutLeakingTokens();
    }

    private static void readinessReportSummarizesLocalDeploymentWithoutLeakingTokens() throws Exception {
        Path directory = Files.createTempDirectory("rustdesk-java-readiness");
        Path profileStore = directory.resolve("profiles.properties");
        Path directAccessStore = directory.resolve("options.properties");
        new FileWorkspaceProfileRepository(profileStore, List.of()).save(List.of(
                WorkspaceProfile.direct("office-host", "Office Host", "192.168.1.50:21118", "profile-secret")));
        new FileDirectAccessSettingsRepository(directAccessStore).save(new DirectAccessSettings(
                true,
                22000,
                "host-secret",
                List.of("office-host")));

        DeploymentReadinessCheck.Report report = new DeploymentReadinessCheck(
                profileStore,
                directAccessStore,
                directory.resolve("downloads"),
                () -> new UiStartupSmokeTest.Result(1, true, 0),
                () -> new DirectIpSelfTest.Result("direct-self-test", 21118, true, true))
                .runReadinessCheck();
        String text = report.toText();

        TestSupport.assertTrue(report.ready(), "deployment readiness");
        TestSupport.assertTrue(text.contains("profiles: 1"), "profile count");
        TestSupport.assertTrue(text.contains("direct-access: enabled port=22000 allowlist=office-host token=configured"), "direct access summary");
        TestSupport.assertTrue(text.contains("ui-startup: ok profiles=1 direct-access=true incoming=0"), "ui startup summary");
        TestSupport.assertTrue(text.contains("direct-loopback: ok profile=direct-self-test"), "direct loopback summary");
        TestSupport.assertFalse(text.contains("profile-secret"), "profile token hidden");
        TestSupport.assertFalse(text.contains("host-secret"), "host token hidden");
    }
}
