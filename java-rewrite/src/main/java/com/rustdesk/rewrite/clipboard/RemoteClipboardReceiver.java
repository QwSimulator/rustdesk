package com.rustdesk.rewrite.clipboard;

import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;

import java.io.IOException;

public final class RemoteClipboardReceiver {
    private final LocalClipboard clipboard;

    public RemoteClipboardReceiver(LocalClipboard clipboard) {
        if (clipboard == null) {
            throw new IllegalArgumentException("clipboard is required");
        }
        this.clipboard = clipboard;
    }

    public void handle(RemoteDesktopMessage message) throws IOException {
        if (message == null) {
            throw new IllegalArgumentException("message is required");
        }
        if (message.type() != RemoteDesktopMessageType.CLIPBOARD_TEXT) {
            throw new IOException("remote desktop message is not clipboard text");
        }
        clipboard.setText(message.payloadText());
    }
}
