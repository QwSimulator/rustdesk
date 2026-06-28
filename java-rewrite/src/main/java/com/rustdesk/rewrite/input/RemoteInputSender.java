package com.rustdesk.rewrite.input;

import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;

import java.io.IOException;

public final class RemoteInputSender {
    private final RemoteDesktopChannel channel;

    public RemoteInputSender(RemoteDesktopChannel channel) {
        if (channel == null) {
            throw new IllegalArgumentException("channel is required");
        }
        this.channel = channel;
    }

    public void sendMouseMove(int x, int y) throws IOException {
        send("mouse.move x=" + x + " y=" + y);
    }

    public void sendKeyDown(int keyCode) throws IOException {
        send("key.down code=" + keyCode);
    }

    public void sendMouseDown(int button) throws IOException {
        send("mouse.down button=" + button);
    }

    public void sendMouseUp(int button) throws IOException {
        send("mouse.up button=" + button);
    }

    public void sendKeyUp(int keyCode) throws IOException {
        send("key.up code=" + keyCode);
    }

    public void send(String eventText) throws IOException {
        channel.send(RemoteDesktopMessage.inputEvent(eventText));
    }
}
