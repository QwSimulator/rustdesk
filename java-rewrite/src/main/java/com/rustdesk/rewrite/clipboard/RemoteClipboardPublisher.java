package com.rustdesk.rewrite.clipboard;

import java.io.IOException;
import java.util.Optional;

public final class RemoteClipboardPublisher {
    private final LocalClipboardTextSource source;
    private final RemoteClipboardSender sender;
    private String lastSentText;

    public RemoteClipboardPublisher(LocalClipboardTextSource source, RemoteClipboardSender sender) {
        if (source == null) {
            throw new IllegalArgumentException("source is required");
        }
        if (sender == null) {
            throw new IllegalArgumentException("sender is required");
        }
        this.source = source;
        this.sender = sender;
    }

    public synchronized boolean publishIfChanged() throws IOException {
        Optional<String> current = source.text();
        if (current.isEmpty()) {
            return false;
        }
        String text = current.get();
        if (text.equals(lastSentText)) {
            return false;
        }
        sender.sendText(text);
        lastSentText = text;
        return true;
    }

    public synchronized void rememberRemoteText(String text) {
        if (text == null) {
            throw new IllegalArgumentException("text is required");
        }
        lastSentText = text;
    }
}
