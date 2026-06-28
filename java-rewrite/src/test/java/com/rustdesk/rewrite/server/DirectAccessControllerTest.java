package com.rustdesk.rewrite.server;

import com.rustdesk.rewrite.config.DirectAccessSettings;
import com.rustdesk.rewrite.config.DirectAccessSettingsRepository;
import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.session.DirectTcpSessionStarter;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

public final class DirectAccessControllerTest {
    public static void main(String[] args) throws Exception {
        disabledSettingsDoNotStartListener();
        enabledSettingsStartsListenerAndAcceptsIncomingSession();
        authorizerCanRejectIncomingSession();
        settingsAllowedProfileIdsRejectUnknownIncomingSession();
        changedPortRestartsListener();
        failedPortChangeKeepsExistingListenerRunning();
    }

    private static void disabledSettingsDoNotStartListener() throws Exception {
        DirectAccessController controller = new DirectAccessController(
                new InMemoryDirectAccessSettingsRepository(new DirectAccessSettings(false, freePort())),
                InetAddress.getLoopbackAddress(),
                session -> {
                });

        controller.applySettings();

        TestSupport.assertFalse(controller.isRunning(), "direct access listener disabled");
        controller.close();
    }

    private static void authorizerCanRejectIncomingSession() throws Exception {
        int port = freePort();
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        DirectAccessController controller = new DirectAccessController(
                new InMemoryDirectAccessSettingsRepository(new DirectAccessSettings(true, port)),
                InetAddress.getLoopbackAddress(),
                clientHello -> false,
                sessions::offer);
        try {
            controller.applySettings();

            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);

            TestSupport.assertThrows(
                    IllegalStateException.class,
                    () -> starter.start(WorkspaceProfile.direct(
                            "controller-reject",
                            "Controller Reject",
                            "127.0.0.1:" + port)),
                    "controller authorizer rejects session");
            TestSupport.assertTrue(sessions.isEmpty(), "rejected controller session is not exposed");
        } finally {
            controller.close();
        }
    }

    private static void enabledSettingsStartsListenerAndAcceptsIncomingSession() throws Exception {
        int port = freePort();
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        DirectAccessController controller = new DirectAccessController(
                new InMemoryDirectAccessSettingsRepository(new DirectAccessSettings(true, port)),
                InetAddress.getLoopbackAddress(),
                sessions::offer);
        try {
            controller.applySettings();

            TestSupport.assertTrue(controller.isRunning(), "direct access listener running");
            TestSupport.assertEquals(port, controller.port(), "direct access listener port");

            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    "controller",
                    "Controller",
                    "127.0.0.1:" + port));
            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

            TestSupport.assertTrue(incoming != null, "incoming session");
            TestSupport.assertTrue(incoming.clientHelloText().contains("profile-id=controller\n"), "incoming profile id");
            client.close();
            incoming.handle().close();
        } finally {
            controller.close();
        }
    }

    private static void settingsAllowedProfileIdsRejectUnknownIncomingSession() throws Exception {
        int port = freePort();
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        DirectAccessController controller = new DirectAccessController(
                new InMemoryDirectAccessSettingsRepository(
                        new DirectAccessSettings(true, port, "", List.of("allowed-host"))),
                InetAddress.getLoopbackAddress(),
                sessions::offer);
        try {
            controller.applySettings();
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);

            TestSupport.assertThrows(
                    IllegalStateException.class,
                    () -> starter.start(WorkspaceProfile.direct(
                            "unknown-host",
                            "Unknown Host",
                            "127.0.0.1:" + port)),
                    "unknown incoming profile rejected by settings allowlist");
            TestSupport.assertTrue(sessions.isEmpty(), "unknown profile session is not exposed");

            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    "allowed-host",
                    "Allowed Host",
                    "127.0.0.1:" + port));
            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

            TestSupport.assertTrue(incoming != null, "allowed profile incoming session");
            TestSupport.assertTrue(incoming.clientHelloText().contains("profile-id=allowed-host\n"), "allowed profile id");
            client.close();
            incoming.handle().close();
        } finally {
            controller.close();
        }
    }

    private static void changedPortRestartsListener() throws Exception {
        InMemoryDirectAccessSettingsRepository repository = new InMemoryDirectAccessSettingsRepository(
                new DirectAccessSettings(true, freePort()));
        DirectAccessController controller = new DirectAccessController(
                repository,
                InetAddress.getLoopbackAddress(),
                session -> {
                });
        try {
            controller.applySettings();
            int firstPort = controller.port();

            repository.settings = new DirectAccessSettings(true, freePortExcept(firstPort));
            controller.applySettings();

            TestSupport.assertTrue(controller.isRunning(), "direct access listener still running");
            TestSupport.assertFalse(firstPort == controller.port(), "listener restarted on new port");
        } finally {
            controller.close();
        }
    }

    private static void failedPortChangeKeepsExistingListenerRunning() throws Exception {
        InMemoryDirectAccessSettingsRepository repository = new InMemoryDirectAccessSettingsRepository(
                new DirectAccessSettings(true, freePort()));
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        DirectAccessController controller = new DirectAccessController(
                repository,
                InetAddress.getLoopbackAddress(),
                sessions::offer);
        try (ServerSocket occupiedSocket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            controller.applySettings();
            int originalPort = controller.port();

            repository.settings = new DirectAccessSettings(true, occupiedSocket.getLocalPort());

            TestSupport.assertThrows(
                    IOException.class,
                    controller::applySettings,
                    "occupied replacement port");
            TestSupport.assertTrue(controller.isRunning(), "original listener still running");
            TestSupport.assertEquals(originalPort, controller.port(), "original listener port retained");

            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    "retained-listener",
                    "Retained Listener",
                    "127.0.0.1:" + originalPort));
            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

            TestSupport.assertTrue(incoming != null, "incoming session on retained listener");
            client.close();
            incoming.handle().close();
        } finally {
            controller.close();
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        }
    }

    private static int freePortExcept(int excludedPort) throws IOException {
        int port = freePort();
        if (port == excludedPort) {
            return freePort();
        }
        return port;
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
}
