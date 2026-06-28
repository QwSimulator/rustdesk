package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.protocol.ByteFrameCodec;

import java.io.IOException;
import java.net.Socket;

public final class SocketRemoteSessionHandle implements RemoteSessionHandle {
    private final Socket socket;
    private final Object sendLock = new Object();
    private volatile boolean alive = true;

    public SocketRemoteSessionHandle(Socket socket) {
        if (socket == null) {
            throw new IllegalArgumentException("socket is required");
        }
        this.socket = socket;
    }

    @Override
    public boolean isAlive() {
        return alive && socket.isConnected() && !socket.isClosed();
    }

    @Override
    public void close() {
        alive = false;
        try {
            socket.close();
        } catch (IOException error) {
            throw new IllegalStateException("Failed to close remote session socket", error);
        }
    }

    @Override
    public void sendFrame(byte[] payload) throws IOException {
        synchronized (sendLock) {
            try {
                ByteFrameCodec.writeFrame(socket.getOutputStream(), payload);
            } catch (IOException error) {
                closeAfterIoFailure();
                throw error;
            }
        }
    }

    @Override
    public byte[] readFrame() throws IOException {
        try {
            return ByteFrameCodec.readFrame(socket.getInputStream());
        } catch (IOException error) {
            closeAfterIoFailure();
            throw error;
        }
    }

    private void closeAfterIoFailure() {
        alive = false;
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }
}
