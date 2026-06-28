package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.config.DirectAccessSettings;
import com.rustdesk.rewrite.config.DirectAccessSettingsRepository;
import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.ByteFrameCodec;
import com.rustdesk.rewrite.protocol.DirectSessionHandshake;
import com.rustdesk.rewrite.server.IncomingDirectSession;
import com.rustdesk.rewrite.server.IncomingDirectSessionRegistry;
import com.rustdesk.rewrite.session.InMemoryRemoteSessionHandle;
import com.rustdesk.rewrite.session.DirectTcpSessionStarter;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.ui.UiDispatcher;
import com.rustdesk.rewrite.ui.WorkspacePanel;
import com.rustdesk.rewrite.workspace.DefaultWorkspaceProfiles;
import com.rustdesk.rewrite.workspace.FileWorkspaceProfileRepository;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

public final class WorkspaceApplicationTest {
    public static void main(String[] args) throws Exception {
        initializeLoadsDefaultProfilesWhenStoreIsMissing();
        selectingDefaultProfileCanUseInjectedPlaceholderSession();
        defaultApplicationStarterConnectsDirectTcpEndpoint();
        createWithCustomDirectAccessSettingsStoreLoadsSettings();
        initializeStartsConfiguredDirectAccessListener();
        incomingDirectSessionAuthorizerCanRejectConnection();
        incomingDirectSessionPanelRefreshIsDispatchedToUiDispatcher();
        defaultHostSessionHandlerFailsClearlyInHeadlessMode();
        incomingDirectSessionIsRemovedWhenHostHandlerFails();
        incomingDirectSessionIsRemovedWhenHostHandlerThrowsRuntimeException();
        directAccessSettingsSubmissionIsSavedAndApplied();
        failedDirectAccessSettingsSubmissionRestoresPreviousSettings();
        failedDirectAccessSettingsSubmissionReportsRestoreFailure();
        disablingDirectAccessClosesIncomingSessionsAndRefreshesPanel();
        closeStopsActiveOutboundSession();
        closeStopsConfiguredDirectAccessListener();
    }

    private static void incomingDirectSessionAuthorizerCanRejectConnection() throws Exception {
        int port = freePort();
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        WorkspaceApplication application = WorkspaceApplication.create(
                tempStore(),
                profile -> new InMemoryRemoteSessionHandle(),
                new InMemoryDirectAccessSettingsRepository(new DirectAccessSettings(true, port)),
                InetAddress.getLoopbackAddress(),
                sessions::offer,
                clientHello -> false,
                UiDispatcher.immediate());
        try {
            application.initialize();

            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);

            TestSupport.assertThrows(
                    IllegalStateException.class,
                    () -> starter.start(WorkspaceProfile.direct(
                            "app-reject",
                            "App Reject",
                            "127.0.0.1:" + port)),
                    "application authorizer rejects session");
            TestSupport.assertEquals(0, application.incomingDirectSessionCount(), "rejected session count");
            TestSupport.assertTrue(sessions.isEmpty(), "rejected session observer");
        } finally {
            application.close();
        }
    }

    private static void initializeLoadsDefaultProfilesWhenStoreIsMissing() throws IOException {
        WorkspaceApplication application = WorkspaceApplication.create(
                tempStore(),
                profile -> new InMemoryRemoteSessionHandle(),
                disabledDirectAccessSettingsRepository(),
                InetAddress.getLoopbackAddress(),
                session -> {
                });

        application.initialize();

        TestSupport.assertEquals(2, application.panel().profileCount(), "profile count");
        TestSupport.assertEquals("Windows VM 130", application.panel().profileNameAt(0), "first profile");
        TestSupport.assertEquals("Windows VM 131", application.panel().profileNameAt(1), "second profile");
    }

    private static void selectingDefaultProfileCanUseInjectedPlaceholderSession() throws IOException {
        WorkspaceApplication application = WorkspaceApplication.create(
                tempStore(),
                profile -> new InMemoryRemoteSessionHandle(),
                disabledDirectAccessSettingsRepository(),
                InetAddress.getLoopbackAddress(),
                session -> {
                });
        application.initialize();

        application.panel().selectProfile("windows-vm-172-16-192-130");

        TestSupport.assertEquals(
                "已连接 Windows VM 130 (172.16.192.130:21118)",
                application.panel().statusText(),
                "status");
    }

    private static void defaultApplicationStarterConnectsDirectTcpEndpoint() throws Exception {
        try (LoopbackServer server = LoopbackServer.start()) {
            Path store = tempStore();
            new FileWorkspaceProfileRepository(store, DefaultWorkspaceProfiles.enterpriseWechatTargets())
                    .save(List.of(WorkspaceProfile.direct("loopback", "Loopback", "127.0.0.1:" + server.port())));
            WorkspaceApplication application = WorkspaceApplication.create(
                    store,
                    new DirectTcpSessionStarter(3_000),
                    disabledDirectAccessSettingsRepository(),
                    InetAddress.getLoopbackAddress(),
                    session -> {
                    });
            application.initialize();

            application.panel().selectProfile("loopback");

            TestSupport.assertTrue(server.accepted(), "server accepted connection");
            TestSupport.assertEquals(
                    "已连接 Loopback (127.0.0.1:" + server.port() + ")",
                    application.panel().statusText(),
                    "status");
        }
    }

    private static void createWithCustomDirectAccessSettingsStoreLoadsSettings() throws Exception {
        Path directAccessStore = Files.createTempDirectory("rustdesk-java-app-options").resolve("options.properties");
        Files.writeString(directAccessStore, "direct-server=false\ndirect-access-port=22000\ndirect-access-token=secret-code\n");
        WorkspaceApplication application = WorkspaceApplication.create(tempStore(), directAccessStore);

        try {
            application.initialize();

            TestSupport.assertFalse(application.panel().isDirectAccessEnabled(), "custom direct access disabled");
            TestSupport.assertEquals("22000", application.panel().directAccessPortText(), "custom direct access port");
            TestSupport.assertEquals("secret-code", application.panel().directAccessTokenText(), "custom direct access token");
        } finally {
            application.close();
        }
    }

    private static void initializeStartsConfiguredDirectAccessListener() throws Exception {
        int port = freePort();
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        WorkspaceApplication application = createWithNoopHostSessionHandler(
                tempStore(),
                profile -> new InMemoryRemoteSessionHandle(),
                new InMemoryDirectAccessSettingsRepository(new DirectAccessSettings(true, port)),
                InetAddress.getLoopbackAddress(),
                sessions::offer);
        try {
            application.initialize();

            TestSupport.assertTrue(application.isDirectAccessRunning(), "direct access running");
            TestSupport.assertEquals(port, application.directAccessPort(), "direct access port");

            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    "app-direct",
                    "App Direct",
                    "127.0.0.1:" + port));
            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

            TestSupport.assertTrue(incoming != null, "incoming direct session");
            TestSupport.assertTrue(incoming.clientHelloText().contains("profile-id=app-direct\n"), "incoming profile");
            TestSupport.assertEquals(1, application.incomingDirectSessionCount(), "application incoming session count");
            TestSupport.assertEquals("app-direct", application.incomingDirectSessions().get(0).clientHelloData().profileId(), "application incoming profile");
            TestSupport.assertEquals("入站直连: 1", application.panel().incomingDirectSessionText(), "panel incoming direct count");
            client.close();
            incoming.handle().close();
        } finally {
            application.close();
        }
    }

    private static void incomingDirectSessionPanelRefreshIsDispatchedToUiDispatcher() throws Exception {
        int port = freePort();
        RecordingUiDispatcher dispatcher = new RecordingUiDispatcher();
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        WorkspaceApplication application = createWithNoopHostSessionHandler(
                tempStore(),
                profile -> new InMemoryRemoteSessionHandle(),
                new InMemoryDirectAccessSettingsRepository(new DirectAccessSettings(true, port)),
                InetAddress.getLoopbackAddress(),
                sessions::offer,
                dispatcher);
        try {
            application.initialize();
            dispatcher.runPending();

            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    "ui-dispatch",
                    "UI Dispatch",
                    "127.0.0.1:" + port));
            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

            TestSupport.assertTrue(incoming != null, "incoming direct session");
            TestSupport.assertEquals(1, application.incomingDirectSessionCount(), "registry updated before UI flush");
            TestSupport.assertEquals("入站直连: 0", application.panel().incomingDirectSessionText(), "panel not updated before dispatcher flush");

            dispatcher.runPending();

            TestSupport.assertEquals("入站直连: 1", application.panel().incomingDirectSessionText(), "panel updated after dispatcher flush");
            client.close();
            incoming.handle().close();
        } finally {
            application.close();
        }
    }

    private static void defaultHostSessionHandlerFailsClearlyInHeadlessMode() {
        InMemoryRemoteSessionHandle handle = new InMemoryRemoteSessionHandle();
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct(
                        "headless-host",
                        "Headless Host",
                        "127.0.0.1")),
                handle);

        IOException error = null;
        try {
            WorkspaceApplication.defaultHostSessionHandler(Path.of("/tmp/rustdesk-java-downloads")).handle(session);
        } catch (IOException thrown) {
            error = thrown;
        }

        TestSupport.assertTrue(error != null, "headless host handler error");
        TestSupport.assertTrue(error.getMessage().contains("headless"), "headless host handler message");
    }

    private static void incomingDirectSessionIsRemovedWhenHostHandlerFails() {
        IncomingDirectSessionRegistry registry = new IncomingDirectSessionRegistry();
        WorkspacePanel panel = new WorkspacePanel();
        InMemoryRemoteSessionHandle handle = new InMemoryRemoteSessionHandle();
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("host-fails", "Host Fails", "127.0.0.1")),
                handle);

        TestSupport.assertThrows(
                IOException.class,
                () -> WorkspaceApplication.handleIncomingDirectSession(
                        session,
                        registry,
                        panel,
                        incoming -> {
                            throw new IOException("host handler failed");
                        },
                        incoming -> {
                        },
                        UiDispatcher.immediate()),
                "host handler failure");

        TestSupport.assertEquals(0, registry.sessionCount(), "failed incoming session removed");
        TestSupport.assertFalse(handle.isAlive(), "failed incoming session closed");
        TestSupport.assertEquals("入站直连: 0", panel.incomingDirectSessionText(), "panel count after failed host handler");
    }

    private static void incomingDirectSessionIsRemovedWhenHostHandlerThrowsRuntimeException() {
        IncomingDirectSessionRegistry registry = new IncomingDirectSessionRegistry();
        WorkspacePanel panel = new WorkspacePanel();
        InMemoryRemoteSessionHandle handle = new InMemoryRemoteSessionHandle();
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct(
                        "host-runtime-fails",
                        "Host Runtime Fails",
                        "127.0.0.1")),
                handle);

        TestSupport.assertThrows(
                IllegalStateException.class,
                () -> WorkspaceApplication.handleIncomingDirectSession(
                        session,
                        registry,
                        panel,
                        incoming -> {
                            throw new IllegalStateException("host handler failed");
                        },
                        incoming -> {
                        },
                        UiDispatcher.immediate()),
                "runtime host handler failure");

        TestSupport.assertEquals(0, registry.sessionCount(), "runtime failed incoming session removed");
        TestSupport.assertFalse(handle.isAlive(), "runtime failed incoming session closed");
        TestSupport.assertEquals("入站直连: 0", panel.incomingDirectSessionText(), "panel count after runtime failed host handler");
    }

    private static void directAccessSettingsSubmissionIsSavedAndApplied() throws Exception {
        int port = freePort();
        InMemoryDirectAccessSettingsRepository repository = new InMemoryDirectAccessSettingsRepository(
                new DirectAccessSettings(false, port));
        WorkspaceApplication application = WorkspaceApplication.create(
                tempStore(),
                profile -> new InMemoryRemoteSessionHandle(),
                repository,
                InetAddress.getLoopbackAddress(),
                session -> {
                });
        try {
            application.initialize();

            TestSupport.assertFalse(application.isDirectAccessRunning(), "direct access initially stopped");

            application.panel().submitDirectAccessSettings(true, port);

            TestSupport.assertTrue(repository.settings.enabled(), "direct access setting saved enabled");
            TestSupport.assertEquals(port, repository.settings.port(), "direct access setting saved port");
            TestSupport.assertTrue(application.isDirectAccessRunning(), "direct access started after settings submit");
            TestSupport.assertEquals(port, application.directAccessPort(), "direct access started on submitted port");
            TestSupport.assertEquals("Direct IP: 监听 :" + port, application.panel().directAccessStatusText(), "panel direct access runtime");
        } finally {
            application.close();
        }
    }

    private static void failedDirectAccessSettingsSubmissionRestoresPreviousSettings() throws Exception {
        int originalPort = freePort();
        InMemoryDirectAccessSettingsRepository repository = new InMemoryDirectAccessSettingsRepository(
                new DirectAccessSettings(true, originalPort, "old-code"));
        WorkspaceApplication application = WorkspaceApplication.create(
                tempStore(),
                profile -> new InMemoryRemoteSessionHandle(),
                repository,
                InetAddress.getLoopbackAddress(),
                session -> {
                });
        try (ServerSocket occupiedSocket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            application.initialize();

            application.panel().submitDirectAccessSettings(true, occupiedSocket.getLocalPort(), "new-code");

            TestSupport.assertTrue(application.isDirectAccessRunning(), "direct access still running after failed settings");
            TestSupport.assertEquals(originalPort, application.directAccessPort(), "direct access retained old port");
            TestSupport.assertTrue(repository.settings.enabled(), "restored setting enabled");
            TestSupport.assertEquals(originalPort, repository.settings.port(), "restored setting port");
            TestSupport.assertEquals("old-code", repository.settings.accessToken(), "restored setting token");
            TestSupport.assertTrue(application.panel().isDirectAccessEnabled(), "panel restored enabled");
            TestSupport.assertEquals(Integer.toString(originalPort), application.panel().directAccessPortText(), "panel restored port");
            TestSupport.assertEquals("old-code", application.panel().directAccessTokenText(), "panel restored token");
        } finally {
            application.close();
        }
    }

    private static void failedDirectAccessSettingsSubmissionReportsRestoreFailure() throws Exception {
        int originalPort = freePort();
        FailsOnSecondSaveDirectAccessSettingsRepository repository = new FailsOnSecondSaveDirectAccessSettingsRepository(
                new DirectAccessSettings(true, originalPort, "old-code"));
        WorkspaceApplication application = WorkspaceApplication.create(
                tempStore(),
                profile -> new InMemoryRemoteSessionHandle(),
                repository,
                InetAddress.getLoopbackAddress(),
                session -> {
                });
        try (ServerSocket occupiedSocket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            application.initialize();

            application.panel().submitDirectAccessSettings(true, occupiedSocket.getLocalPort(), "new-code");

            String status = application.panel().statusText();
            TestSupport.assertTrue(status.contains("Direct IP 设置失败:"), "original direct access failure shown");
            TestSupport.assertTrue(status.contains("恢复 Direct IP 设置失败: restore failed"), "restore failure shown");
        } finally {
            application.close();
        }
    }

    private static void disablingDirectAccessClosesIncomingSessionsAndRefreshesPanel() throws Exception {
        int port = freePort();
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        WorkspaceApplication application = createWithNoopHostSessionHandler(
                tempStore(),
                profile -> new InMemoryRemoteSessionHandle(),
                new InMemoryDirectAccessSettingsRepository(new DirectAccessSettings(true, port)),
                InetAddress.getLoopbackAddress(),
                sessions::offer);
        RemoteSessionHandle client = null;
        try {
            application.initialize();
            client = new DirectTcpSessionStarter(1_000).start(WorkspaceProfile.direct(
                    "disable-direct",
                    "Disable Direct",
                    "127.0.0.1:" + port));
            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

            TestSupport.assertTrue(incoming != null, "incoming session before disable");
            TestSupport.assertEquals(1, application.incomingDirectSessionCount(), "incoming count before disable");

            application.panel().submitDirectAccessSettings(false, port);

            TestSupport.assertFalse(application.isDirectAccessRunning(), "direct access stopped after disable");
            TestSupport.assertEquals(0, application.incomingDirectSessionCount(), "incoming count after disable");
            TestSupport.assertEquals("入站直连: 0", application.panel().incomingDirectSessionText(), "panel incoming count after disable");
            TestSupport.assertFalse(incoming.handle().isAlive(), "incoming session closed after disable");
        } finally {
            if (client != null) {
                client.close();
            }
            application.close();
        }
    }

    private static void closeStopsActiveOutboundSession() throws Exception {
        CapturingStarter starter = new CapturingStarter();
        WorkspaceApplication application = WorkspaceApplication.create(
                tempStore(),
                starter,
                disabledDirectAccessSettingsRepository(),
                InetAddress.getLoopbackAddress(),
                session -> {
                });

        application.initialize();
        application.panel().selectProfile("windows-vm-172-16-192-130");
        application.close();

        TestSupport.assertTrue(starter.lastHandle != null, "outbound session opened");
        TestSupport.assertFalse(starter.lastHandle.isAlive(), "outbound session closed");
    }

    private static void closeStopsConfiguredDirectAccessListener() throws Exception {
        WorkspaceApplication application = WorkspaceApplication.create(
                tempStore(),
                profile -> new InMemoryRemoteSessionHandle(),
                new InMemoryDirectAccessSettingsRepository(new DirectAccessSettings(true, freePort())),
                InetAddress.getLoopbackAddress(),
                session -> {
                });

        application.initialize();
        application.close();

        TestSupport.assertFalse(application.isDirectAccessRunning(), "direct access stopped");
    }

    private static Path tempStore() throws IOException {
        return Files.createTempDirectory("rustdesk-java-app").resolve("profiles.properties");
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    private static InMemoryDirectAccessSettingsRepository disabledDirectAccessSettingsRepository() throws IOException {
        return new InMemoryDirectAccessSettingsRepository(new DirectAccessSettings(false, freePort()));
    }

    private static WorkspaceApplication createWithNoopHostSessionHandler(
            Path profileStorePath,
            com.rustdesk.rewrite.session.RemoteSessionStarter starter,
            DirectAccessSettingsRepository directAccessSettingsRepository,
            InetAddress bindAddress,
            com.rustdesk.rewrite.server.IncomingDirectSessionHandler incomingSessionHandler) {
        return createWithNoopHostSessionHandler(
                profileStorePath,
                starter,
                directAccessSettingsRepository,
                bindAddress,
                incomingSessionHandler,
                UiDispatcher.immediate());
    }

    private static WorkspaceApplication createWithNoopHostSessionHandler(
            Path profileStorePath,
            com.rustdesk.rewrite.session.RemoteSessionStarter starter,
            DirectAccessSettingsRepository directAccessSettingsRepository,
            InetAddress bindAddress,
            com.rustdesk.rewrite.server.IncomingDirectSessionHandler incomingSessionHandler,
            UiDispatcher uiDispatcher) {
        return WorkspaceApplication.create(
                profileStorePath,
                starter,
                directAccessSettingsRepository,
                bindAddress,
                incomingSessionHandler,
                com.rustdesk.rewrite.server.IncomingDirectSessionAuthorizer.allowAll(),
                uiDispatcher,
                Path.of(System.getProperty("java.io.tmpdir"), "rustdesk-java-test-downloads"),
                session -> {
                });
    }

    private static final class InMemoryDirectAccessSettingsRepository implements DirectAccessSettingsRepository {
        private DirectAccessSettings settings;

        private InMemoryDirectAccessSettingsRepository(DirectAccessSettings settings) {
            this.settings = settings;
        }

        @Override
        public DirectAccessSettings load() {
            return settings;
        }

        @Override
        public void save(DirectAccessSettings settings) {
            this.settings = settings;
        }
    }

    private static final class FailsOnSecondSaveDirectAccessSettingsRepository implements DirectAccessSettingsRepository {
        private DirectAccessSettings settings;
        private int saveCount;

        private FailsOnSecondSaveDirectAccessSettingsRepository(DirectAccessSettings settings) {
            this.settings = settings;
        }

        @Override
        public DirectAccessSettings load() {
            return settings;
        }

        @Override
        public void save(DirectAccessSettings settings) throws IOException {
            saveCount++;
            if (saveCount == 2) {
                throw new IOException("restore failed");
            }
            this.settings = settings;
        }
    }

    private static final class RecordingUiDispatcher implements UiDispatcher {
        private final List<Runnable> pending = new CopyOnWriteArrayList<>();

        @Override
        public void dispatch(Runnable action) {
            pending.add(action);
        }

        private void runPending() {
            List<Runnable> actions = List.copyOf(pending);
            pending.clear();
            for (Runnable action : actions) {
                action.run();
            }
        }
    }

    private static final class CapturingStarter implements com.rustdesk.rewrite.session.RemoteSessionStarter {
        private InMemoryRemoteSessionHandle lastHandle;

        @Override
        public RemoteSessionHandle start(WorkspaceProfile profile) {
            lastHandle = new InMemoryRemoteSessionHandle();
            return lastHandle;
        }
    }

    private static final class LoopbackServer implements AutoCloseable {
        private final ServerSocket serverSocket;
        private final CountDownLatch accepted = new CountDownLatch(1);
        private Socket acceptedSocket;
        private Thread thread;

        private LoopbackServer(ServerSocket serverSocket) {
            this.serverSocket = serverSocket;
        }

        static LoopbackServer start() throws IOException {
            ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
            LoopbackServer server = new LoopbackServer(socket);
            server.thread = new Thread(server::acceptOne, "workspace-app-test-server");
            server.thread.start();
            return server;
        }

        int port() {
            return serverSocket.getLocalPort();
        }

        boolean accepted() throws InterruptedException {
            return accepted.await(1, TimeUnit.SECONDS);
        }

        private void acceptOne() {
            try {
                acceptedSocket = serverSocket.accept();
                ByteFrameCodec.readFrame(acceptedSocket.getInputStream());
                ByteFrameCodec.writeFrame(acceptedSocket.getOutputStream(), DirectSessionHandshake.peerAccepted());
                accepted.countDown();
            } catch (IOException ignored) {
                accepted.countDown();
            }
        }

        @Override
        public void close() throws IOException, InterruptedException {
            serverSocket.close();
            if (acceptedSocket != null) {
                acceptedSocket.close();
            }
            if (thread != null) {
                thread.join(1_000);
            }
        }
    }
}
