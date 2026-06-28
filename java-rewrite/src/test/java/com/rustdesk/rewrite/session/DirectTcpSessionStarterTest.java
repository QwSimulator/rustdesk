package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.ByteFrameCodec;
import com.rustdesk.rewrite.protocol.DirectSessionHandshake;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class DirectTcpSessionStarterTest {
    public static void main(String[] args) throws Exception {
        connectsToDirectTcpEndpoint();
        closeTerminatesSocketSession();
        socketSessionExchangesLengthPrefixedFrames();
        performsDirectHandshakeBeforeReturningSession();
        performsDirectHandshakeWithProfileAccessToken();
        rejectedDirectHandshakeIncludesReason();
        handshakeReadTimesOutWhenPeerDoesNotAccept();
    }

    private static void connectsToDirectTcpEndpoint() throws Exception {
        try (LoopbackServer server = LoopbackServer.startWithHandshake()) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            WorkspaceProfile profile = WorkspaceProfile.direct(
                    "loopback",
                    "Loopback",
                    "127.0.0.1:" + server.port());

            RemoteSessionHandle handle = starter.start(profile);

            TestSupport.assertTrue(handle.isAlive(), "handle is alive");
            TestSupport.assertTrue(server.accepted(), "server accepted connection");
            handle.close();
        }
    }

    private static void handshakeReadTimesOutWhenPeerDoesNotAccept() throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try (LoopbackServer server = LoopbackServer.start()) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(100);
            Future<?> future = executor.submit(() -> starter.start(WorkspaceProfile.direct(
                    "silent",
                    "Silent",
                    "127.0.0.1:" + server.port())));

            TestSupport.assertThrows(
                    IllegalStateException.class,
                    () -> getWithin(future, 1, TimeUnit.SECONDS),
                    "silent peer handshake timeout");
        } finally {
            executor.shutdownNow();
        }
    }

    private static void rejectedDirectHandshakeIncludesReason() throws Exception {
        try (LoopbackServer server = LoopbackServer.startWithRejectedHandshake("access token rejected")) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            try {
                starter.start(WorkspaceProfile.direct(
                        "rejected",
                        "Rejected",
                        "127.0.0.1:" + server.port()));
                throw new AssertionError("rejected direct handshake: expected IllegalStateException");
            } catch (IllegalStateException error) {
                Throwable cause = error.getCause();
                TestSupport.assertTrue(cause instanceof IOException, "rejected direct handshake cause");
                TestSupport.assertEquals(
                        "direct session handshake was rejected: access token rejected",
                        cause.getMessage(),
                        "rejected direct handshake reason");
            }
        }
    }

    private static void performsDirectHandshakeWithProfileAccessToken() throws Exception {
        try (LoopbackServer server = LoopbackServer.startWithHandshake()) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            WorkspaceProfile profile = WorkspaceProfile.direct(
                    "secure-handshake",
                    "Secure Handshake",
                    "127.0.0.1:" + server.port(),
                    "secret-code");

            RemoteSessionHandle handle = starter.start(profile);

            String clientHello = server.handshakeFrameText();
            TestSupport.assertFalse(clientHello.contains("access-token=secret-code\n"), "client hello does not leak token");
            TestSupport.assertTrue(clientHello.contains("access-token-proof="), "client hello access token proof");
            handle.close();
        }
    }

    private static void closeTerminatesSocketSession() throws Exception {
        try (LoopbackServer server = LoopbackServer.startWithHandshake()) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle handle = starter.start(WorkspaceProfile.direct(
                    "loopback",
                    "Loopback",
                    "127.0.0.1:" + server.port()));

            handle.close();

            TestSupport.assertFalse(handle.isAlive(), "handle is closed");
        }
    }

    private static void socketSessionExchangesLengthPrefixedFrames() throws Exception {
        try (LoopbackServer server = LoopbackServer.startWithHandshakeThenFrameEcho(new byte[] {9, 8, 7})) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle handle = starter.start(WorkspaceProfile.direct(
                    "loopback",
                    "Loopback",
                    "127.0.0.1:" + server.port()));

            handle.sendFrame(new byte[] {1, 2, 3});

            TestSupport.assertTrue(server.accepted(), "server accepted connection");
            TestSupport.assertBytesEquals(new byte[] {1, 2, 3}, server.receivedFrame(), "server received data frame");
            TestSupport.assertBytesEquals(new byte[] {9, 8, 7}, handle.readFrame(), "client received frame");
            handle.close();
        }
    }

    private static void performsDirectHandshakeBeforeReturningSession() throws Exception {
        try (LoopbackServer server = LoopbackServer.startWithHandshake()) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            WorkspaceProfile profile = WorkspaceProfile.direct(
                    "handshake",
                    "Handshake",
                    "127.0.0.1:" + server.port());

            RemoteSessionHandle handle = starter.start(profile);

            TestSupport.assertTrue(server.accepted(), "server accepted connection");
            String clientHello = server.handshakeFrameText();
            TestSupport.assertTrue(clientHello.contains("profile-id=handshake\n"), "client hello profile id");
            TestSupport.assertTrue(clientHello.contains("target=127.0.0.1:" + server.port() + "\n"), "client hello target");
            TestSupport.assertTrue(handle.isAlive(), "handshaken handle is alive");
            handle.close();
        }
    }

    private static final class LoopbackServer implements AutoCloseable {
        private final ServerSocket serverSocket;
        private final CountDownLatch accepted = new CountDownLatch(1);
        private Socket acceptedSocket;
        private boolean handshake;
        private String rejectionReason;
        private byte[] responseFrame;
        private byte[] handshakeFrame;
        private byte[] receivedFrame;
        private IOException readError;
        private Thread thread;

        private LoopbackServer(ServerSocket serverSocket) {
            this.serverSocket = serverSocket;
        }

        static LoopbackServer start() throws IOException {
            ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
            LoopbackServer server = new LoopbackServer(socket);
            server.thread = new Thread(server::acceptOne, "direct-tcp-test-server");
            server.thread.start();
            return server;
        }

        static LoopbackServer startWithHandshake() throws IOException {
            ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
            LoopbackServer server = new LoopbackServer(socket);
            server.handshake = true;
            server.thread = new Thread(server::acceptOne, "direct-tcp-test-server");
            server.thread.start();
            return server;
        }

        static LoopbackServer startWithRejectedHandshake(String reason) throws IOException {
            ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
            LoopbackServer server = new LoopbackServer(socket);
            server.handshake = true;
            server.rejectionReason = reason;
            server.thread = new Thread(server::acceptOne, "direct-tcp-test-server");
            server.thread.start();
            return server;
        }

        static LoopbackServer startWithHandshakeThenFrameEcho(byte[] responseFrame) throws IOException {
            ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
            LoopbackServer server = new LoopbackServer(socket);
            server.handshake = true;
            server.responseFrame = responseFrame.clone();
            server.thread = new Thread(server::acceptOne, "direct-tcp-test-server");
            server.thread.start();
            return server;
        }

        int port() {
            return serverSocket.getLocalPort();
        }

        boolean accepted() throws InterruptedException {
            return accepted.await(1, TimeUnit.SECONDS);
        }

        byte[] receivedFrame() {
            return receivedFrame;
        }

        String handshakeFrameText() throws IOException {
            if (readError != null) {
                throw readError;
            }
            if (handshakeFrame == null) {
                throw new IOException("server did not receive a handshake frame");
            }
            return new String(handshakeFrame, java.nio.charset.StandardCharsets.UTF_8);
        }

        private void acceptOne() {
            try {
                acceptedSocket = serverSocket.accept();
                if (handshake) {
                    acceptedSocket.setSoTimeout(1_000);
                    handshakeFrame = ByteFrameCodec.readFrame(acceptedSocket.getInputStream());
                    if (rejectionReason == null) {
                        ByteFrameCodec.writeFrame(acceptedSocket.getOutputStream(), DirectSessionHandshake.peerAccepted());
                    } else {
                        ByteFrameCodec.writeFrame(acceptedSocket.getOutputStream(), DirectSessionHandshake.peerRejected(rejectionReason));
                    }
                }
                if (responseFrame != null) {
                    receivedFrame = ByteFrameCodec.readFrame(acceptedSocket.getInputStream());
                    ByteFrameCodec.writeFrame(acceptedSocket.getOutputStream(), responseFrame);
                }
                accepted.countDown();
            } catch (SocketTimeoutException error) {
                readError = error;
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

    private static void getWithin(Future<?> future, long timeout, TimeUnit unit) throws Exception {
        try {
            future.get(timeout, unit);
        } catch (TimeoutException error) {
            future.cancel(true);
            throw new AssertionError("direct handshake read did not time out", error);
        } catch (ExecutionException error) {
            Throwable cause = error.getCause();
            if (cause instanceof Exception exception) {
                throw exception;
            }
            throw new AssertionError("direct handshake failed with non-exception", cause);
        }
    }
}
