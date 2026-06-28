package com.rustdesk.rewrite.server;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.ByteFrameCodec;
import com.rustdesk.rewrite.protocol.DirectSessionHandshake;
import com.rustdesk.rewrite.session.DirectTcpSessionStarter;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.lang.reflect.Field;
import java.net.InetAddress;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class DirectAccessServerTest {
    public static void main(String[] args) throws Exception {
        acceptsDirectTcpHandshakeAndExposesSession();
        acceptsAccessTokenAndDecryptsSessionFrames();
        rejectsAccessTokenProofWhenServerHasNoAccessToken();
        rejectsSessionWhenAuthorizerDeniesClientHello();
        closesSilentClientWhenHandshakeReadTimesOut();
        acceptsAnotherConnectionWhileHandlerIsBusy();
        removesClosedAcceptedSessionFromActiveSessions();
        closeClosesHandshakingClient();
        removesAcceptedSessionWhenHandlerFails();
        removesAcceptedSessionWhenHandlerThrowsRuntimeException();
        closesAcceptedSessionAfterRemoteReadFailure();
        closeClosesAcceptedSessions();
        closeAttemptsAllActiveSessionsWhenOneCloseFails();
        closeStopsTheListener();
    }

    private static void closesSilentClientWhenHandshakeReadTimesOut() throws Exception {
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        try (DirectAccessServer server = DirectAccessServer.start(
                InetAddress.getLoopbackAddress(),
                0,
                "",
                IncomingDirectSessionAuthorizer.allowAll(),
                sessions::offer,
                100);
             Socket socket = new Socket(InetAddress.getLoopbackAddress(), server.port())) {
            socket.setSoTimeout(1_000);

            int read = socket.getInputStream().read();

            TestSupport.assertEquals(-1, read, "silent client socket is closed");
            TestSupport.assertTrue(sessions.isEmpty(), "silent client is not exposed");
        }
    }

    private static void rejectsSessionWhenAuthorizerDeniesClientHello() throws Exception {
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        try (DirectAccessServer server = DirectAccessServer.start(
                InetAddress.getLoopbackAddress(),
                0,
                "",
                clientHello -> false,
                sessions::offer);
             Socket socket = new Socket(InetAddress.getLoopbackAddress(), server.port())) {
            socket.setSoTimeout(1_000);
            WorkspaceProfile profile = WorkspaceProfile.direct(
                    "rejected",
                    "Rejected",
                    "127.0.0.1:" + server.port());

            ByteFrameCodec.writeFrame(socket.getOutputStream(), DirectSessionHandshake.clientHello(profile));

            byte[] rejection = ByteFrameCodec.readFrame(socket.getInputStream());
            try {
                DirectSessionHandshake.requirePeerAccepted(rejection);
                throw new AssertionError("rejected client hello: expected IOException");
            } catch (IOException error) {
                TestSupport.assertEquals(
                        "direct session handshake was rejected: authorization rejected",
                        error.getMessage(),
                        "rejected client hello reason");
            }
            TestSupport.assertTrue(sessions.isEmpty(), "rejected session is not exposed");
        }
    }

    private static void acceptsAccessTokenAndDecryptsSessionFrames() throws Exception {
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        try (DirectAccessServer server = DirectAccessServer.start(
                InetAddress.getLoopbackAddress(),
                0,
                "secret-code",
                sessions::offer)) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000, "secret-code");
            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    "secure-incoming",
                    "Secure Incoming",
                    "127.0.0.1:" + server.port()));

            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

            TestSupport.assertTrue(incoming != null, "secure incoming session");
            client.sendFrame(new byte[] {8, 6, 7, 5});
            TestSupport.assertBytesEquals(new byte[] {8, 6, 7, 5}, incoming.handle().readFrame(), "decrypted incoming frame");
            client.close();
            incoming.handle().close();
        }
    }

    private static void rejectsAccessTokenProofWhenServerHasNoAccessToken() throws Exception {
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        try (DirectAccessServer server = DirectAccessServer.start(
                InetAddress.getLoopbackAddress(),
                0,
                "",
                sessions::offer)) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);

            TestSupport.assertThrows(
                    IllegalStateException.class,
                    () -> starter.start(WorkspaceProfile.direct(
                            "unexpected-token",
                            "Unexpected Token",
                            "127.0.0.1:" + server.port(),
                            "secret-code")),
                    "unexpected access token proof");
            TestSupport.assertTrue(sessions.isEmpty(), "unexpected token session is not exposed");
        }
    }

    private static void acceptsDirectTcpHandshakeAndExposesSession() throws Exception {
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        try (DirectAccessServer server = DirectAccessServer.start(InetAddress.getLoopbackAddress(), 0, sessions::offer)) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    "incoming",
                    "Incoming",
                    "127.0.0.1:" + server.port()));

            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

            TestSupport.assertTrue(incoming != null, "incoming session");
            TestSupport.assertTrue(incoming.clientHelloText().contains("profile-id=incoming\n"), "client hello profile id");
            TestSupport.assertTrue(incoming.clientHelloText().contains("target=127.0.0.1:" + server.port() + "\n"), "client hello target");
            TestSupport.assertEquals("incoming", incoming.clientHelloData().profileId(), "structured profile id");
            TestSupport.assertEquals("127.0.0.1:" + server.port(), incoming.clientHelloData().target(), "structured target");
            client.sendFrame(new byte[] {4, 5, 6});
            TestSupport.assertBytesEquals(new byte[] {4, 5, 6}, incoming.handle().readFrame(), "incoming session frame");
            client.close();
            incoming.handle().close();
        }
    }

    private static void acceptsAnotherConnectionWhileHandlerIsBusy() throws Exception {
        CountDownLatch firstHandlerEntered = new CountDownLatch(1);
        CountDownLatch releaseFirstHandler = new CountDownLatch(1);
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(2);
        try (DirectAccessServer server = DirectAccessServer.start(InetAddress.getLoopbackAddress(), 0, session -> {
            sessions.offer(session);
            if (session.clientHelloText().contains("profile-id=first\n")) {
                firstHandlerEntered.countDown();
                try {
                    releaseFirstHandler.await(1, TimeUnit.SECONDS);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Interrupted while blocking test handler", error);
                }
            }
        })) {
            HandshakeClient first = HandshakeClient.connect(server.port(), "first");
            TestSupport.assertTrue(firstHandlerEntered.await(1, TimeUnit.SECONDS), "first handler entered");

            HandshakeClient second = HandshakeClient.connect(server.port(), "second");

            TestSupport.assertTrue(second.accepted(), "second client handshake accepted");
            TestSupport.assertEquals(2, sessions.size(), "accepted session count");
            first.close();
            second.close();
            releaseFirstHandler.countDown();
        } finally {
            releaseFirstHandler.countDown();
        }
    }

    private static void closeStopsTheListener() throws Exception {
        DirectAccessServer server = DirectAccessServer.start(
                InetAddress.getLoopbackAddress(),
                0,
                session -> {
                });

        server.close();

        TestSupport.assertFalse(server.isRunning(), "server stopped");
    }

    private static void removesClosedAcceptedSessionFromActiveSessions() throws Exception {
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        try (DirectAccessServer server = DirectAccessServer.start(InetAddress.getLoopbackAddress(), 0, sessions::offer)) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    "prune-session",
                    "Prune Session",
                    "127.0.0.1:" + server.port()));
            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

            TestSupport.assertTrue(incoming != null, "incoming session");
            TestSupport.assertEquals(1, activeSessionCount(server), "active session count before close");

            incoming.handle().close();

            TestSupport.assertEquals(0, activeSessionCount(server), "active session count after close");
            client.close();
        }
    }

    private static void closeClosesHandshakingClient() throws Exception {
        DirectAccessServer server = DirectAccessServer.start(
                InetAddress.getLoopbackAddress(),
                0,
                "",
                IncomingDirectSessionAuthorizer.allowAll(),
                session -> {
                },
                5_000);
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), server.port())) {
            socket.setSoTimeout(1_000);
            Thread.sleep(100);

            server.close();

            TestSupport.assertEquals(-1, socket.getInputStream().read(), "handshaking client closed by server close");
        }
    }

    private static void removesAcceptedSessionWhenHandlerFails() throws Exception {
        CountDownLatch handlerEntered = new CountDownLatch(1);
        try (DirectAccessServer server = DirectAccessServer.start(InetAddress.getLoopbackAddress(), 0, session -> {
            handlerEntered.countDown();
            throw new IOException("handler failed");
        })) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    "handler-fails",
                    "Handler Fails",
                    "127.0.0.1:" + server.port()));

            TestSupport.assertTrue(handlerEntered.await(1, TimeUnit.SECONDS), "handler entered");
            waitForActiveSessionCount(server, 0);
            TestSupport.assertEquals(0, activeSessionCount(server), "active session count after handler failure");
            client.close();
        }
    }

    private static void removesAcceptedSessionWhenHandlerThrowsRuntimeException() throws Exception {
        CountDownLatch handlerEntered = new CountDownLatch(1);
        RemoteSessionHandle client = null;
        try (DirectAccessServer server = DirectAccessServer.start(InetAddress.getLoopbackAddress(), 0, session -> {
            handlerEntered.countDown();
            throw new IllegalStateException("handler failed");
        })) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            client = starter.start(WorkspaceProfile.direct(
                    "handler-runtime-fails",
                    "Handler Runtime Fails",
                    "127.0.0.1:" + server.port()));

            TestSupport.assertTrue(handlerEntered.await(1, TimeUnit.SECONDS), "runtime handler entered");
            waitForActiveSessionCount(server, 0);
            TestSupport.assertEquals(0, activeSessionCount(server), "active session count after runtime handler failure");
            TestSupport.assertThrows(
                    IOException.class,
                    client::readFrame,
                    "client read after runtime handler failure");
            TestSupport.assertFalse(client.isAlive(), "client session closed after runtime handler failure");
        } finally {
            if (client != null) {
                client.close();
            }
        }
    }

    private static void closesAcceptedSessionAfterRemoteReadFailure() throws Exception {
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        try (DirectAccessServer server = DirectAccessServer.start(InetAddress.getLoopbackAddress(), 0, sessions::offer)) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    "remote-disconnect",
                    "Remote Disconnect",
                    "127.0.0.1:" + server.port()));
            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

            TestSupport.assertTrue(incoming != null, "incoming session");
            client.close();

            TestSupport.assertThrows(
                    IOException.class,
                    incoming.handle()::readFrame,
                    "remote disconnect read failure");
            TestSupport.assertEquals(0, activeSessionCount(server), "active session count after read failure");
            TestSupport.assertFalse(incoming.handle().isAlive(), "incoming session closed after read failure");
        }
    }

    private static void closeClosesAcceptedSessions() throws Exception {
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        DirectAccessServer server = DirectAccessServer.start(InetAddress.getLoopbackAddress(), 0, sessions::offer);
        DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
        RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                "close-session",
                "Close Session",
                "127.0.0.1:" + server.port()));
        IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);

        TestSupport.assertTrue(incoming != null, "incoming session");
        TestSupport.assertTrue(incoming.handle().isAlive(), "incoming session alive before server close");

        server.close();

        TestSupport.assertFalse(incoming.handle().isAlive(), "incoming session closed by server close");
        client.close();
    }

    private static void closeAttemptsAllActiveSessionsWhenOneCloseFails() throws Exception {
        DirectAccessServer server = DirectAccessServer.start(
                InetAddress.getLoopbackAddress(),
                0,
                session -> {
                });
        ThrowingCloseHandle failing = new ThrowingCloseHandle();
        RecordingCloseHandle second = new RecordingCloseHandle();
        activeSessions(server).add(failing);
        activeSessions(server).add(second);

        try {
            server.close();
            throw new AssertionError("server close active session failure: expected IOException");
        } catch (IOException error) {
            TestSupport.assertTrue(error.getMessage().contains("Failed to close active direct session"), "close failure message");
        }

        TestSupport.assertTrue(failing.closeAttempted, "failing session close attempted");
        TestSupport.assertTrue(second.closed, "second session closed after first close failed");
        TestSupport.assertEquals(0, activeSessionCount(server), "active sessions cleared after close failure");
    }

    private static int activeSessionCount(DirectAccessServer server) throws ReflectiveOperationException {
        return activeSessions(server).size();
    }

    @SuppressWarnings("unchecked")
    private static List<RemoteSessionHandle> activeSessions(DirectAccessServer server) throws ReflectiveOperationException {
        Field field = DirectAccessServer.class.getDeclaredField("activeSessions");
        field.setAccessible(true);
        return (List<RemoteSessionHandle>) field.get(server);
    }

    private static void waitForActiveSessionCount(DirectAccessServer server, int expected) throws Exception {
        long deadline = System.currentTimeMillis() + 1_000;
        while (System.currentTimeMillis() < deadline && activeSessionCount(server) != expected) {
            Thread.sleep(10);
        }
    }

    private static final class HandshakeClient implements AutoCloseable {
        private final Socket socket;
        private final byte[] responseFrame;

        private HandshakeClient(Socket socket, byte[] responseFrame) {
            this.socket = socket;
            this.responseFrame = responseFrame;
        }

        static HandshakeClient connect(int port, String profileId) throws IOException {
            Socket socket = new Socket(InetAddress.getLoopbackAddress(), port);
            socket.setSoTimeout(1_000);
            WorkspaceProfile profile = WorkspaceProfile.direct(
                    profileId,
                    profileId,
                    "127.0.0.1:" + port);
            ByteFrameCodec.writeFrame(socket.getOutputStream(), DirectSessionHandshake.clientHello(profile));
            return new HandshakeClient(socket, ByteFrameCodec.readFrame(socket.getInputStream()));
        }

        boolean accepted() throws IOException {
            DirectSessionHandshake.requirePeerAccepted(responseFrame);
            return true;
        }

        @Override
        public void close() throws IOException {
            socket.close();
        }
    }

    private static final class ThrowingCloseHandle implements RemoteSessionHandle {
        private boolean closeAttempted;

        @Override
        public boolean isAlive() {
            return true;
        }

        @Override
        public void close() {
            closeAttempted = true;
            throw new IllegalStateException("close failed");
        }

        @Override
        public void sendFrame(byte[] payload) {
        }

        @Override
        public byte[] readFrame() throws IOException {
            throw new IOException("no incoming frame");
        }
    }

    private static final class RecordingCloseHandle implements RemoteSessionHandle {
        private boolean closed;

        @Override
        public boolean isAlive() {
            return !closed;
        }

        @Override
        public void close() {
            closed = true;
        }

        @Override
        public void sendFrame(byte[] payload) {
        }

        @Override
        public byte[] readFrame() throws IOException {
            throw new IOException("no incoming frame");
        }
    }
}
