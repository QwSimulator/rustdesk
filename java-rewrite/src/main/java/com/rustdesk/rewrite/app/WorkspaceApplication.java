package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.audio.AudioInput;
import com.rustdesk.rewrite.audio.AudioOutput;
import com.rustdesk.rewrite.audio.JavaSoundAudioDevices;
import com.rustdesk.rewrite.config.DirectAccessSettingsRepository;
import com.rustdesk.rewrite.config.FileDirectAccessSettingsRepository;
import com.rustdesk.rewrite.clipboard.AwtClipboard;
import com.rustdesk.rewrite.clipboard.LocalClipboard;
import com.rustdesk.rewrite.clipboard.RemoteClipboardSyncRunner;
import com.rustdesk.rewrite.filetransfer.RemoteFileTransferSender;
import com.rustdesk.rewrite.input.AwtRemoteInputController;
import com.rustdesk.rewrite.input.RemoteInputController;
import com.rustdesk.rewrite.input.RemoteInputSender;
import com.rustdesk.rewrite.screen.AwtScreenCaptureSource;
import com.rustdesk.rewrite.screen.ScreenCaptureSource;
import com.rustdesk.rewrite.server.DirectAccessController;
import com.rustdesk.rewrite.server.IncomingDirectSession;
import com.rustdesk.rewrite.server.IncomingDirectSessionAuthorizer;
import com.rustdesk.rewrite.server.IncomingDirectSessionHandler;
import com.rustdesk.rewrite.server.IncomingDirectSessionRegistry;
import com.rustdesk.rewrite.server.RemoteHostSessionRunner;
import com.rustdesk.rewrite.session.DirectTcpSessionStarter;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionStarter;
import com.rustdesk.rewrite.ui.WorkspaceController;
import com.rustdesk.rewrite.ui.WorkspacePanel;
import com.rustdesk.rewrite.ui.RemoteScreenSessionRunner;
import com.rustdesk.rewrite.ui.SwingIncomingDirectSessionAuthorizer;
import com.rustdesk.rewrite.ui.UiDispatcher;
import com.rustdesk.rewrite.workspace.DefaultWorkspaceProfiles;
import com.rustdesk.rewrite.workspace.FileWorkspaceProfileRepository;
import com.rustdesk.rewrite.workspace.WorkspaceApplicationService;
import com.rustdesk.rewrite.workspace.WorkspaceProfileRepository;

import javax.sound.sampled.LineUnavailableException;
import java.awt.AWTException;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Path;
import java.util.List;

public final class WorkspaceApplication implements AutoCloseable {
    private final WorkspacePanel panel;
    private final WorkspaceController controller;
    private final WorkspaceApplicationService service;
    private final DirectAccessController directAccessController;
    private final IncomingDirectSessionRegistry incomingSessionRegistry;
    private final DirectAccessSettingsRepository directAccessSettingsRepository;
    private final UiDispatcher uiDispatcher;

    private WorkspaceApplication(
            WorkspacePanel panel,
            WorkspaceController controller,
            WorkspaceApplicationService service,
            DirectAccessController directAccessController,
            IncomingDirectSessionRegistry incomingSessionRegistry,
            DirectAccessSettingsRepository directAccessSettingsRepository,
            UiDispatcher uiDispatcher) {
        this.panel = panel;
        this.controller = controller;
        this.service = service;
        this.directAccessController = directAccessController;
        this.incomingSessionRegistry = incomingSessionRegistry;
        this.directAccessSettingsRepository = directAccessSettingsRepository;
        this.uiDispatcher = uiDispatcher;
    }

    public static WorkspaceApplication create(Path profileStorePath) {
        return create(profileStorePath, defaultDirectAccessSettingsPath());
    }

    public static WorkspaceApplication create(Path profileStorePath, Path directAccessSettingsPath) {
        return create(profileStorePath, directAccessSettingsPath, defaultFileDownloadPath());
    }

    public static WorkspaceApplication create(
            Path profileStorePath,
            Path directAccessSettingsPath,
            Path fileDownloadDirectory) {
        return create(
                profileStorePath,
                new DirectTcpSessionStarter(3_000),
                new FileDirectAccessSettingsRepository(directAccessSettingsPath),
                anyLocalAddress(),
                session -> {
                },
                null,
                UiDispatcher.swing(),
                fileDownloadDirectory);
    }

    public static WorkspaceApplication create(Path profileStorePath, RemoteSessionStarter starter) {
        return create(
                profileStorePath,
                starter,
                new FileDirectAccessSettingsRepository(defaultDirectAccessSettingsPath()),
                anyLocalAddress(),
                session -> {
                },
                IncomingDirectSessionAuthorizer.allowAll(),
                UiDispatcher.immediate());
    }

    public static WorkspaceApplication create(
            Path profileStorePath,
            RemoteSessionStarter starter,
            DirectAccessSettingsRepository directAccessSettingsRepository,
            InetAddress bindAddress,
            IncomingDirectSessionHandler incomingSessionHandler) {
        return create(
                profileStorePath,
                starter,
                directAccessSettingsRepository,
                bindAddress,
                incomingSessionHandler,
                IncomingDirectSessionAuthorizer.allowAll(),
                UiDispatcher.immediate(),
                defaultFileDownloadPath());
    }

    public static WorkspaceApplication create(
            Path profileStorePath,
            RemoteSessionStarter starter,
            DirectAccessSettingsRepository directAccessSettingsRepository,
            InetAddress bindAddress,
            IncomingDirectSessionHandler incomingSessionHandler,
            UiDispatcher uiDispatcher) {
        return create(
                profileStorePath,
                starter,
                directAccessSettingsRepository,
                bindAddress,
                incomingSessionHandler,
                IncomingDirectSessionAuthorizer.allowAll(),
                uiDispatcher,
                defaultFileDownloadPath());
    }

    public static WorkspaceApplication create(
            Path profileStorePath,
            RemoteSessionStarter starter,
            DirectAccessSettingsRepository directAccessSettingsRepository,
            InetAddress bindAddress,
            IncomingDirectSessionHandler incomingSessionHandler,
            IncomingDirectSessionAuthorizer incomingSessionAuthorizer,
            UiDispatcher uiDispatcher) {
        return create(
                profileStorePath,
                starter,
                directAccessSettingsRepository,
                bindAddress,
                incomingSessionHandler,
                incomingSessionAuthorizer,
                uiDispatcher,
                defaultFileDownloadPath());
    }

    public static WorkspaceApplication create(
            Path profileStorePath,
            RemoteSessionStarter starter,
            DirectAccessSettingsRepository directAccessSettingsRepository,
            InetAddress bindAddress,
            IncomingDirectSessionHandler incomingSessionHandler,
            IncomingDirectSessionAuthorizer incomingSessionAuthorizer,
            UiDispatcher uiDispatcher,
            Path fileDownloadDirectory) {
        return create(
                profileStorePath,
                starter,
                directAccessSettingsRepository,
                bindAddress,
                incomingSessionHandler,
                incomingSessionAuthorizer,
                uiDispatcher,
                fileDownloadDirectory,
                null);
    }

    static WorkspaceApplication create(
            Path profileStorePath,
            RemoteSessionStarter starter,
            DirectAccessSettingsRepository directAccessSettingsRepository,
            InetAddress bindAddress,
            IncomingDirectSessionHandler incomingSessionHandler,
            IncomingDirectSessionAuthorizer incomingSessionAuthorizer,
            UiDispatcher uiDispatcher,
            Path fileDownloadDirectory,
            IncomingDirectSessionHandler hostSessionHandler) {
        if (uiDispatcher == null) {
            throw new IllegalArgumentException("uiDispatcher is required");
        }
        if (fileDownloadDirectory == null) {
            throw new IllegalArgumentException("fileDownloadDirectory is required");
        }
        WorkspaceProfileRepository repository = new FileWorkspaceProfileRepository(
                profileStorePath,
                DefaultWorkspaceProfiles.enterpriseWechatTargets());
        WorkspaceApplicationService service = new WorkspaceApplicationService(repository, starter);
        WorkspacePanel panel = new WorkspacePanel();
        IncomingDirectSessionAuthorizer authorizer = incomingSessionAuthorizer == null
                ? defaultIncomingDirectSessionAuthorizer(panel)
                : incomingSessionAuthorizer;
        IncomingDirectSessionHandler effectiveHostSessionHandler = hostSessionHandler == null
                ? defaultHostSessionHandler(fileDownloadDirectory)
                : hostSessionHandler;
        RemoteScreenSessionRunner screenSessionRunner = createRemoteScreenSessionRunner(
                panel,
                uiDispatcher,
                fileDownloadDirectory);
        WorkspaceController controller = new WorkspaceController(panel, service, session -> {
            screenSessionRunner.start(session);
            bindRemoteInputSender(panel, session.handle());
            bindRemoteFileSender(panel, session.handle());
        });
        IncomingDirectSessionRegistry incomingSessionRegistry = new IncomingDirectSessionRegistry();
        DirectAccessController directAccessController = new DirectAccessController(
                directAccessSettingsRepository,
                bindAddress,
                authorizer,
                session -> handleIncomingDirectSession(
                        session,
                        incomingSessionRegistry,
                        panel,
                        effectiveHostSessionHandler,
                        incomingSessionHandler,
                        uiDispatcher));
        panel.setIncomingDirectSessionCloseAction(index -> closeIncomingDirectSessionAt(
                index,
                incomingSessionRegistry,
                panel,
                uiDispatcher));
        panel.setDirectAccessSettingsAction(settings -> {
            com.rustdesk.rewrite.config.DirectAccessSettings previousSettings = null;
            try {
                previousSettings = directAccessSettingsRepository.load();
                directAccessSettingsRepository.save(settings);
                boolean listenerChanged = directAccessController.applySettings();
                if (listenerChanged) {
                    closeIncomingDirectSessions(incomingSessionRegistry, panel, uiDispatcher);
                }
                refreshDirectAccessRuntime(panel, directAccessController, uiDispatcher);
            } catch (IOException error) {
                String restoreError = restoreDirectAccessSettings(
                        previousSettings,
                        directAccessSettingsRepository,
                        panel,
                        uiDispatcher);
                panel.showError("Direct IP 设置失败: " + error.getMessage() + restoreError);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                String restoreError = restoreDirectAccessSettings(
                        previousSettings,
                        directAccessSettingsRepository,
                        panel,
                        uiDispatcher);
                panel.showError("Direct IP 设置被中断" + restoreError);
            }
        });
        return new WorkspaceApplication(
                panel,
                controller,
                service,
                directAccessController,
                incomingSessionRegistry,
                directAccessSettingsRepository,
                uiDispatcher);
    }

    public void initialize() throws IOException {
        controller.initialize();
        uiDispatcher.dispatch(() -> panel.showIncomingDirectSessionCount(incomingSessionRegistry.sessionCount()));
        panel.showDirectAccessSettings(directAccessSettingsRepository.load());
        try {
            directAccessController.applySettings();
            refreshDirectAccessRuntime(panel, directAccessController, uiDispatcher);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while applying direct access settings", error);
        }
    }

    public WorkspacePanel panel() {
        return panel;
    }

    public boolean isDirectAccessRunning() {
        return directAccessController.isRunning();
    }

    public int directAccessPort() {
        return directAccessController.port();
    }

    public int incomingDirectSessionCount() {
        return incomingSessionRegistry.sessionCount();
    }

    public List<IncomingDirectSession> incomingDirectSessions() {
        return incomingSessionRegistry.sessions();
    }

    @Override
    public void close() throws IOException, InterruptedException {
        service.close();
        directAccessController.close();
        incomingSessionRegistry.closeAll();
        refreshDirectAccessRuntime();
    }

    private void refreshDirectAccessRuntime() {
        refreshDirectAccessRuntime(panel, directAccessController, uiDispatcher);
    }

    private static void refreshDirectAccessRuntime(
            WorkspacePanel panel,
            DirectAccessController directAccessController,
            UiDispatcher uiDispatcher) {
        uiDispatcher.dispatch(() -> panel.showDirectAccessRuntime(
                directAccessController.isRunning(),
                directAccessController.port()));
    }

    static void handleIncomingDirectSession(
            IncomingDirectSession session,
            IncomingDirectSessionRegistry incomingSessionRegistry,
            WorkspacePanel panel,
            IncomingDirectSessionHandler hostSessionHandler,
            IncomingDirectSessionHandler incomingSessionHandler,
            UiDispatcher uiDispatcher) throws IOException {
        incomingSessionRegistry.handle(session);
        uiDispatcher.dispatch(() -> panel.showIncomingDirectSessionCount(incomingSessionRegistry.sessionCount()));
        try {
            hostSessionHandler.handle(session);
            incomingSessionHandler.handle(session);
        } catch (IOException | RuntimeException error) {
            try {
                incomingSessionRegistry.close(session);
            } catch (IOException closeError) {
                error.addSuppressed(closeError);
            }
            uiDispatcher.dispatch(() -> panel.showIncomingDirectSessionCount(incomingSessionRegistry.sessionCount()));
            throw error;
        }
    }

    static void closeIncomingDirectSessionAt(
            int index,
            IncomingDirectSessionRegistry incomingSessionRegistry,
            WorkspacePanel panel,
            UiDispatcher uiDispatcher) {
        try {
            IncomingDirectSession session = incomingSessionRegistry.closeAt(index);
            String profileId = session.clientHelloData().profileId();
            uiDispatcher.dispatch(() -> {
                panel.showIncomingDirectSessionCount(incomingSessionRegistry.sessionCount());
                panel.showIncomingDirectSessionClosed(profileId);
            });
        } catch (IOException error) {
            uiDispatcher.dispatch(() -> panel.showError("关闭入站直连失败: " + error.getMessage()));
        } catch (IndexOutOfBoundsException error) {
            uiDispatcher.dispatch(() -> panel.showError("入站直连会话不存在"));
        }
    }

    private static void closeIncomingDirectSessions(
            IncomingDirectSessionRegistry incomingSessionRegistry,
            WorkspacePanel panel,
            UiDispatcher uiDispatcher) throws IOException {
        incomingSessionRegistry.closeAll();
        uiDispatcher.dispatch(() -> panel.showIncomingDirectSessionCount(incomingSessionRegistry.sessionCount()));
    }

    private static String restoreDirectAccessSettings(
            com.rustdesk.rewrite.config.DirectAccessSettings previousSettings,
            DirectAccessSettingsRepository directAccessSettingsRepository,
            WorkspacePanel panel,
            UiDispatcher uiDispatcher) {
        if (previousSettings == null) {
            return "";
        }
        try {
            directAccessSettingsRepository.save(previousSettings);
            uiDispatcher.dispatch(() -> panel.showDirectAccessSettings(previousSettings));
            return "";
        } catch (IOException error) {
            return "；恢复 Direct IP 设置失败: " + error.getMessage();
        }
    }

    static IncomingDirectSessionHandler hostSessionHandler(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController) {
        return hostSessionHandler(screenCaptureSource, inputController, text -> {
        });
    }

    static IncomingDirectSessionHandler hostSessionHandler(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            LocalClipboard clipboard) {
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(screenCaptureSource, inputController, clipboard);
        return runner::start;
    }

    static IncomingDirectSessionHandler hostSessionHandler(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            AwtClipboard clipboard) {
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                screenCaptureSource,
                inputController,
                clipboard,
                clipboard);
        return runner::start;
    }

    private static void bindRemoteInputSender(WorkspacePanel panel, com.rustdesk.rewrite.session.RemoteSessionHandle handle) {
        RemoteInputSender sender = new RemoteInputSender(new RemoteDesktopChannel(handle));
        panel.setRemoteInputEventAction(eventText -> {
            try {
                sender.send(eventText);
            } catch (IOException error) {
                panel.showError("发送远程输入失败: " + error.getMessage());
            }
        });
    }

    private static void bindRemoteFileSender(WorkspacePanel panel, com.rustdesk.rewrite.session.RemoteSessionHandle handle) {
        RemoteFileTransferSender sender = new RemoteFileTransferSender(new RemoteDesktopChannel(handle));
        panel.setRemoteFileSendAction(file -> {
            try {
                sender.send(file);
            } catch (IOException error) {
                panel.showError("发送远程文件失败: " + error.getMessage());
            }
        });
    }

    static IncomingDirectSessionHandler defaultHostSessionHandler(Path fileDownloadDirectory) {
        if (GraphicsEnvironment.isHeadless()) {
            return session -> {
                throw new IOException("Host remote session is unavailable in headless mode");
            };
        }
        return session -> {
            try {
                AwtClipboard clipboard = AwtClipboard.systemClipboard();
                hostSessionHandler(
                        AwtScreenCaptureSource.fullScreen(),
                        AwtRemoteInputController.createDefault(),
                        clipboard,
                        fileDownloadDirectory,
                        defaultAudioInput())
                        .handle(session);
            } catch (AWTException error) {
                throw new IOException("Failed to start host remote session", error);
            }
        };
    }

    private static IncomingDirectSessionAuthorizer defaultIncomingDirectSessionAuthorizer(WorkspacePanel panel) {
        if (GraphicsEnvironment.isHeadless()) {
            return IncomingDirectSessionAuthorizer.allowAll();
        }
        return new SwingIncomingDirectSessionAuthorizer(panel);
    }

    private static RemoteScreenSessionRunner createRemoteScreenSessionRunner(
            WorkspacePanel panel,
            UiDispatcher uiDispatcher,
            Path fileDownloadDirectory) {
        if (GraphicsEnvironment.isHeadless()) {
            return new RemoteScreenSessionRunner(panel, uiDispatcher, text -> {
            });
        }
        AwtClipboard clipboard = AwtClipboard.systemClipboard();
        return new RemoteScreenSessionRunner(
                panel,
                uiDispatcher,
                clipboard,
                clipboard,
                RemoteClipboardSyncRunner.DEFAULT_POLL_INTERVAL_MILLIS,
                fileDownloadDirectory,
                defaultAudioOutput());
    }

    static IncomingDirectSessionHandler hostSessionHandler(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            AwtClipboard clipboard,
            Path fileDownloadDirectory) {
        return hostSessionHandler(screenCaptureSource, inputController, clipboard, fileDownloadDirectory, null);
    }

    static IncomingDirectSessionHandler hostSessionHandler(
            ScreenCaptureSource screenCaptureSource,
            RemoteInputController inputController,
            AwtClipboard clipboard,
            Path fileDownloadDirectory,
            AudioInput audioInput) {
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                screenCaptureSource,
                inputController,
                clipboard,
                clipboard,
                fileDownloadDirectory,
                audioInput,
                100,
                RemoteClipboardSyncRunner.DEFAULT_POLL_INTERVAL_MILLIS,
                20);
        return runner::start;
    }

    private static Path defaultDirectAccessSettingsPath() {
        return Path.of(System.getProperty("user.home"), ".rustdesk-java", "options.properties");
    }

    private static Path defaultFileDownloadPath() {
        return Path.of(System.getProperty("user.home"), ".rustdesk-java", "downloads");
    }

    private static AudioInput defaultAudioInput() {
        try {
            return JavaSoundAudioDevices.defaultInput();
        } catch (LineUnavailableException | IllegalArgumentException error) {
            return null;
        }
    }

    private static AudioOutput defaultAudioOutput() {
        try {
            return JavaSoundAudioDevices.defaultOutput();
        } catch (LineUnavailableException | IllegalArgumentException error) {
            return null;
        }
    }

    private static InetAddress anyLocalAddress() {
        try {
            return InetAddress.getByName("0.0.0.0");
        } catch (IOException error) {
            throw new IllegalStateException("Failed to resolve any local address", error);
        }
    }
}
