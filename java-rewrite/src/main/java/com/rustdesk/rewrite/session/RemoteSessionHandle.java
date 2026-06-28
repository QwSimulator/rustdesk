package com.rustdesk.rewrite.session;

import java.io.IOException;

public interface RemoteSessionHandle {
    boolean isAlive();

    void close();

    void sendFrame(byte[] payload) throws IOException;

    byte[] readFrame() throws IOException;
}
