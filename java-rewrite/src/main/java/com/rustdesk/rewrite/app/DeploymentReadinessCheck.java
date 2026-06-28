package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.config.DirectAccessSettings;
import com.rustdesk.rewrite.config.FileDirectAccessSettingsRepository;
import com.rustdesk.rewrite.workspace.DefaultWorkspaceProfiles;
import com.rustdesk.rewrite.workspace.FileWorkspaceProfileRepository;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class DeploymentReadinessCheck {
    private final Path profileStorePath;
    private final Path directAccessSettingsPath;
    private final Path fileDownloadDirectory;
    private final UiStartupProbe uiStartupProbe;
    private final LoopbackProbe loopbackProbe;

    public DeploymentReadinessCheck(
            Path profileStorePath,
            Path directAccessSettingsPath,
            Path fileDownloadDirectory) {
        this(
                profileStorePath,
                directAccessSettingsPath,
                fileDownloadDirectory,
                () -> new UiStartupSmokeTest(profileStorePath, directAccessSettingsPath, fileDownloadDirectory)
                        .runStartupSmokeTest(),
                new DirectIpSelfTest()::runLoopback);
    }

    DeploymentReadinessCheck(
            Path profileStorePath,
            Path directAccessSettingsPath,
            Path fileDownloadDirectory,
            UiStartupProbe uiStartupProbe,
            LoopbackProbe loopbackProbe) {
        if (profileStorePath == null) {
            throw new IllegalArgumentException("profileStorePath is required");
        }
        if (directAccessSettingsPath == null) {
            throw new IllegalArgumentException("directAccessSettingsPath is required");
        }
        if (fileDownloadDirectory == null) {
            throw new IllegalArgumentException("fileDownloadDirectory is required");
        }
        if (uiStartupProbe == null) {
            throw new IllegalArgumentException("uiStartupProbe is required");
        }
        if (loopbackProbe == null) {
            throw new IllegalArgumentException("loopbackProbe is required");
        }
        this.profileStorePath = profileStorePath;
        this.directAccessSettingsPath = directAccessSettingsPath;
        this.fileDownloadDirectory = fileDownloadDirectory;
        this.uiStartupProbe = uiStartupProbe;
        this.loopbackProbe = loopbackProbe;
    }

    public Report runReadinessCheck() throws Exception {
        List<String> lines = new ArrayList<>();
        boolean ready = true;
        lines.add("RustDesk Java deployment readiness");
        lines.add("profile-store: " + profileStorePath);
        lines.add("direct-access-settings: " + directAccessSettingsPath);
        lines.add("file-download-dir: " + fileDownloadDirectory);

        try {
            List<WorkspaceProfile> profiles = new FileWorkspaceProfileRepository(
                    profileStorePath,
                    DefaultWorkspaceProfiles.enterpriseWechatTargets())
                    .load();
            lines.add("profiles: " + profiles.size());
        } catch (IOException | RuntimeException error) {
            ready = false;
            lines.add("profiles: failed " + error.getMessage());
        }

        try {
            DirectAccessSettings settings = new FileDirectAccessSettingsRepository(directAccessSettingsPath).load();
            lines.add("direct-access: "
                    + (settings.enabled() ? "enabled" : "disabled")
                    + " port="
                    + settings.port()
                    + " allowlist="
                    + allowlistText(settings.allowedProfileIds())
                    + " token="
                    + (settings.accessToken().isBlank() ? "not-configured" : "configured"));
        } catch (IOException | RuntimeException error) {
            ready = false;
            lines.add("direct-access: failed " + error.getMessage());
        }

        try {
            UiStartupSmokeTest.Result result = uiStartupProbe.run();
            lines.add("ui-startup: ok profiles="
                    + result.profileCount()
                    + " direct-access="
                    + result.directAccessRunning()
                    + " incoming="
                    + result.incomingDirectSessionCount());
        } catch (Exception error) {
            ready = false;
            lines.add("ui-startup: failed " + error.getMessage());
        }

        try {
            DirectIpSelfTest.Result result = loopbackProbe.run();
            boolean loopbackReady = result.clientConnected() && result.hostAccepted();
            ready = ready && loopbackReady;
            lines.add("direct-loopback: "
                    + (loopbackReady ? "ok" : "failed")
                    + " profile="
                    + result.profileId()
                    + " port="
                    + result.port());
        } catch (Exception error) {
            ready = false;
            lines.add("direct-loopback: failed " + error.getMessage());
        }

        return new Report(ready, List.copyOf(lines));
    }

    private static String allowlistText(List<String> allowedProfileIds) {
        if (allowedProfileIds == null || allowedProfileIds.isEmpty()) {
            return "all";
        }
        return String.join(",", allowedProfileIds);
    }

    @FunctionalInterface
    interface UiStartupProbe {
        UiStartupSmokeTest.Result run() throws Exception;
    }

    @FunctionalInterface
    interface LoopbackProbe {
        DirectIpSelfTest.Result run() throws Exception;
    }

    public record Report(boolean ready, List<String> lines) {
        public Report {
            lines = lines == null ? List.of() : List.copyOf(lines);
        }

        public String toText() {
            return String.join(System.lineSeparator(), lines) + System.lineSeparator();
        }
    }
}
