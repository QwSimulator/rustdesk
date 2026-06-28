package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.config.FileDirectAccessSettingsRepository;
import com.rustdesk.rewrite.server.IncomingDirectSessionAuthorizer;
import com.rustdesk.rewrite.session.DirectTcpSessionStarter;
import com.rustdesk.rewrite.ui.UiDispatcher;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Path;

public final class UiStartupSmokeTest implements DirectSelfTestRunner {
    private final Path profileStorePath;
    private final Path directAccessSettingsPath;
    private final Path fileDownloadDirectory;

    public UiStartupSmokeTest(
            Path profileStorePath,
            Path directAccessSettingsPath,
            Path fileDownloadDirectory) {
        if (profileStorePath == null) {
            throw new IllegalArgumentException("profileStorePath is required");
        }
        if (directAccessSettingsPath == null) {
            throw new IllegalArgumentException("directAccessSettingsPath is required");
        }
        if (fileDownloadDirectory == null) {
            throw new IllegalArgumentException("fileDownloadDirectory is required");
        }
        this.profileStorePath = profileStorePath;
        this.directAccessSettingsPath = directAccessSettingsPath;
        this.fileDownloadDirectory = fileDownloadDirectory;
    }

    @Override
    public void run() throws Exception {
        runStartupSmokeTest();
    }

    public Result runStartupSmokeTest() throws Exception {
        WorkspaceApplication application = WorkspaceApplication.create(
                profileStorePath,
                new DirectTcpSessionStarter(1_000),
                new FileDirectAccessSettingsRepository(directAccessSettingsPath),
                anyLocalAddress(),
                session -> {
                },
                IncomingDirectSessionAuthorizer.allowAll(),
                UiDispatcher.immediate(),
                fileDownloadDirectory);
        try {
            application.initialize();
            return new Result(
                    application.panel().profileCount(),
                    application.isDirectAccessRunning(),
                    application.incomingDirectSessionCount());
        } finally {
            application.close();
        }
    }

    private static InetAddress anyLocalAddress() {
        try {
            return InetAddress.getByName("0.0.0.0");
        } catch (IOException error) {
            throw new IllegalStateException("Failed to resolve any local address", error);
        }
    }

    public record Result(int profileCount, boolean directAccessRunning, int incomingDirectSessionCount) {
    }
}
