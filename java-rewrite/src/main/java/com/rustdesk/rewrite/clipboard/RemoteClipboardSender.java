package com.rustdesk.rewrite.clipboard;

import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;

import java.io.IOException;

public final class RemoteClipboardSender {
    private final RemoteDesktopChannel channel;

    public RemoteClipboardSender(RemoteDesktopChannel channel) {
        if (channel == null) {
            throw new IllegalArgumentException("channel is required");
        }
        this.channel = channel;
    }

    public void sendText(String text) throws IOException {
        channel.send(RemoteDesktopMessage.clipboardText(text));
    }
}
