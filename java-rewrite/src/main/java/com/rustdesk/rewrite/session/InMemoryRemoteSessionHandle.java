package com.rustdesk.rewrite.session;

import java.io.IOException;

public final class InMemoryRemoteSessionHandle implements RemoteSessionHandle {
    private boolean alive = true;

    @Override
    public boolean isAlive() {
        return alive;
    }

    @Override
    public void close() {
        alive = false;
    }

    @Override
    public void sendFrame(byte[] payload) throws IOException {
        throw new UnsupportedOperationException("in-memory session does not support frame I/O");
    }

    @Override
    public byte[] readFrame() throws IOException {
        throw new UnsupportedOperationException("in-memory session does not support frame I/O");
    }
}
