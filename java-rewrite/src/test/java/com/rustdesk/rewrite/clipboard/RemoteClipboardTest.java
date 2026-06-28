package com.rustdesk.rewrite.clipboard;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Queue;

public final class RemoteClipboardTest {
    public static void main(String[] args) throws IOException {
        sendsClipboardTextMessage();
        receivesClipboardTextMessageIntoLocalClipboard();
        rejectsNonClipboardMessages();
    }

    private static void sendsClipboardTextMessage() throws IOException {
        RecordingHandle handle = new RecordingHandle();
        RemoteClipboardSender sender = new RemoteClipboardSender(new RemoteDesktopChannel(handle));

        sender.sendText("copy me");

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(handle.sentFrame);
        TestSupport.assertEquals(RemoteDesktopMessageType.CLIPBOARD_TEXT, message.type(), "message type");
        TestSupport.assertEquals("copy me", message.payloadText(), "clipboard text");
    }

    private static void receivesClipboardTextMessageIntoLocalClipboard() throws IOException {
        RecordingClipboard clipboard = new RecordingClipboard();
        RemoteClipboardReceiver receiver = new RemoteClipboardReceiver(clipboard);

        receiver.handle(RemoteDesktopMessage.clipboardText("paste me"));

        TestSupport.assertEquals("paste me", clipboard.text, "clipboard text");
    }

    private static void rejectsNonClipboardMessages() {
        RemoteClipboardReceiver receiver = new RemoteClipboardReceiver(text -> {
        });

        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.inputEvent("key.down code=65")),
                "non clipboard message");
    }

    private static final class RecordingClipboard implements LocalClipboard {
        private String text;

        @Override
        public void setText(String text) {
            this.text = text;
        }
    }

    private static final class RecordingHandle implements RemoteSessionHandle {
        private final Queue<byte[]> incoming = new ArrayDeque<>();
        private byte[] sentFrame;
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
        public void sendFrame(byte[] payload) {
            sentFrame = payload.clone();
        }

        @Override
        public byte[] readFrame() throws IOException {
            byte[] frame = incoming.poll();
            if (frame == null) {
                throw new IOException("no incoming frame");
            }
            return frame;
        }
    }
}
