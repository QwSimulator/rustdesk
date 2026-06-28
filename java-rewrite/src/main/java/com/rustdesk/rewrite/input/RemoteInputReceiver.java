package com.rustdesk.rewrite.input;

import com.rustdesk.rewrite.session.RemoteDesktopChannel;

import java.io.IOException;

public final class RemoteInputReceiver {
    private final RemoteDesktopChannel channel;
    private final RemoteInputEventHandler handler;

    public RemoteInputReceiver(RemoteDesktopChannel channel, RemoteInputEventHandler handler) {
        if (channel == null) {
            throw new IllegalArgumentException("channel is required");
        }
        if (handler == null) {
            throw new IllegalArgumentException("handler is required");
        }
        this.channel = channel;
        this.handler = handler;
    }

    public void receiveNext() throws IOException {
        handler.handle(channel.receive());
    }
}
