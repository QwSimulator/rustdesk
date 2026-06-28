package com.rustdesk.rewrite.server;

import com.rustdesk.rewrite.protocol.ByteFrameCodec;
import com.rustdesk.rewrite.protocol.DirectSessionClientHello;
import com.rustdesk.rewrite.protocol.DirectSessionHandshake;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.session.SecureRemoteSessionHandle;
import com.rustdesk.rewrite.session.SocketRemoteSessionHandle;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class DirectAccessServer implements AutoCloseable {
    private static final int DEFAULT_HANDSHAKE_READ_TIMEOUT_MILLIS = 5_000;

    private final ServerSocket serverSocket;
    private final DirectAccessAuthenticator authenticator;
    private final String accessToken;
    private final IncomingDirectSessionAuthorizer authorizer;
    private final IncomingDirectSessionHandler handler;
    private final int handshakeReadTimeoutMillis;
    private final Thread thread;
    private final List<Socket> handshakingSockets = new CopyOnWriteArrayList<>();
    private final List<RemoteSessionHandle> activeSessions = new CopyOnWriteArrayList<>();
    private volatile boolean running = true;

    private DirectAccessServer(
            ServerSocket serverSocket,
            DirectAccessAuthenticator authenticator,
            String accessToken,
            IncomingDirectSessionAuthorizer authorizer,
            IncomingDirectSessionHandler handler,
            int handshakeReadTimeoutMillis) {
        this.serverSocket = serverSocket;
        this.authenticator = authenticator;
        this.accessToken = accessToken == null ? "" : accessToken.trim();
        this.authorizer = authorizer;
        this.handler = handler;
        this.handshakeReadTimeoutMillis = handshakeReadTimeoutMillis;
        thread = new Thread(this::acceptLoop, "direct-access-server");
        thread.start();
    }

    public static DirectAccessServer start(
            InetAddress bindAddress,
            int port,
            IncomingDirectSessionHandler handler) throws IOException {
        return start(bindAddress, port, "", handler);
    }

    public static DirectAccessServer start(
            InetAddress bindAddress,
            int port,
            String accessToken,
            IncomingDirectSessionHandler handler) throws IOException {
        return start(bindAddress, port, accessToken, IncomingDirectSessionAuthorizer.allowAll(), handler);
    }

    public static DirectAccessServer start(
            InetAddress bindAddress,
            int port,
            String accessToken,
            IncomingDirectSessionAuthorizer authorizer,
            IncomingDirectSessionHandler handler) throws IOException {
        return start(
                bindAddress,
                port,
                accessToken,
                authorizer,
                handler,
                DEFAULT_HANDSHAKE_READ_TIMEOUT_MILLIS);
    }

    public static DirectAccessServer start(
            InetAddress bindAddress,
            int port,
            String accessToken,
            IncomingDirectSessionAuthorizer authorizer,
            IncomingDirectSessionHandler handler,
            int handshakeReadTimeoutMillis) throws IOException {
        if (bindAddress == null) {
            throw new IllegalArgumentException("bindAddress is required");
        }
        if (authorizer == null) {
            throw new IllegalArgumentException("authorizer is required");
        }
        if (handler == null) {
            throw new IllegalArgumentException("handler is required");
        }
        if (handshakeReadTimeoutMillis < 1) {
            throw new IllegalArgumentException("handshakeReadTimeoutMillis must be positive");
        }
        return new DirectAccessServer(
                new ServerSocket(port, 50, bindAddress),
                new DirectAccessAuthenticator(accessToken),
                accessToken,
                authorizer,
                handler,
                handshakeReadTimeoutMillis);
    }

    public int port() {
        return serverSocket.getLocalPort();
    }

    public boolean isRunning() {
        return running && !serverSocket.isClosed();
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                socket.setTcpNoDelay(true);
                startSessionThread(socket);
            } catch (IOException error) {
                if (running) {
                    running = false;
                }
            }
        }
    }

    private void startSessionThread(Socket socket) {
        handshakingSockets.add(socket);
        Thread sessionThread = new Thread(() -> {
            try {
                acceptSession(socket);
            } catch (IOException | RuntimeException error) {
                try {
                    socket.close();
                } catch (IOException closeError) {
                    error.addSuppressed(closeError);
                }
            } finally {
                handshakingSockets.remove(socket);
            }
        }, "direct-access-session");
        sessionThread.setDaemon(true);
        sessionThread.start();
    }

    private void acceptSession(Socket socket) throws IOException {
        socket.setSoTimeout(handshakeReadTimeoutMillis);
        byte[] clientHello = ByteFrameCodec.readFrame(socket.getInputStream());
        DirectSessionClientHello parsedHello = DirectSessionHandshake.parseClientHello(clientHello);
        if (!authenticator.isAuthorized(parsedHello)) {
            rejectSession(socket, "access token rejected");
            throw new IOException("direct access token was rejected");
        }
        if (!authorizer.authorize(parsedHello)) {
            rejectSession(socket, "authorization rejected");
            throw new IOException("direct access session was rejected");
        }
        socket.setSoTimeout(0);
        SocketRemoteSessionHandle handle = new SocketRemoteSessionHandle(socket);
        ByteFrameCodec.writeFrame(socket.getOutputStream(), DirectSessionHandshake.peerAccepted());
        RemoteSessionHandle securedHandle = new TrackedSessionHandle(
                SecureRemoteSessionHandle.wrap(handle, accessToken, parsedHello));
        handshakingSockets.remove(socket);
        activeSessions.add(securedHandle);
        try {
            handler.handle(new IncomingDirectSession(clientHello, securedHandle));
        } catch (IOException | RuntimeException error) {
            securedHandle.close();
            throw error;
        }
    }

    private static void rejectSession(Socket socket, String reason) throws IOException {
        ByteFrameCodec.writeFrame(socket.getOutputStream(), DirectSessionHandshake.peerRejected(reason));
    }

    @Override
    public void close() throws IOException, InterruptedException {
        running = false;
        serverSocket.close();
        closeHandshakingSockets();
        closeActiveSessions();
        thread.join(1_000);
    }

    private void closeHandshakingSockets() {
        for (Socket socket : handshakingSockets) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
        handshakingSockets.clear();
    }

    private void closeActiveSessions() throws IOException {
        IOException closeError = null;
        for (RemoteSessionHandle handle : activeSessions) {
            if (handle.isAlive()) {
                try {
                    handle.close();
                } catch (IllegalStateException error) {
                    IOException wrapped = new IOException("Failed to close active direct session", error);
                    if (closeError == null) {
                        closeError = wrapped;
                    } else {
                        closeError.addSuppressed(wrapped);
                    }
                }
            }
        }
        activeSessions.clear();
        if (closeError != null) {
            throw closeError;
        }
    }

    private final class TrackedSessionHandle implements RemoteSessionHandle {
        private final RemoteSessionHandle delegate;

        private TrackedSessionHandle(RemoteSessionHandle delegate) {
            this.delegate = delegate;
        }

        @Override
        public boolean isAlive() {
            return delegate.isAlive();
        }

        @Override
        public void close() {
            try {
                delegate.close();
            } finally {
                activeSessions.remove(this);
            }
        }

        @Override
        public void sendFrame(byte[] payload) throws IOException {
            try {
                delegate.sendFrame(payload);
            } catch (IOException error) {
                closeAfterIoFailure(error);
                throw error;
            }
        }

        @Override
        public byte[] readFrame() throws IOException {
            try {
                return delegate.readFrame();
            } catch (IOException error) {
                closeAfterIoFailure(error);
                throw error;
            }
        }

        private void closeAfterIoFailure(IOException error) {
            try {
                delegate.close();
            } catch (RuntimeException closeError) {
                error.addSuppressed(closeError);
            } finally {
                activeSessions.remove(this);
            }
        }
    }
}
