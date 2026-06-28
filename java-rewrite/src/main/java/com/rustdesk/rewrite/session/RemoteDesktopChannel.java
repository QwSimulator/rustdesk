package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;

import java.io.IOException;

public final class RemoteDesktopChannel {
    private final RemoteSessionHandle handle;

    public RemoteDesktopChannel(RemoteSessionHandle handle) {
        if (handle == null) {
            throw new IllegalArgumentException("handle is required");
        }
        this.handle = handle;
    }

    public void send(RemoteDesktopMessage message) throws IOException {
        if (message == null) {
            throw new IllegalArgumentException("message is required");
        }
        handle.sendFrame(message.encode());
    }

    public RemoteDesktopMessage receive() throws IOException {
        return RemoteDesktopMessage.decode(handle.readFrame());
    }
}
