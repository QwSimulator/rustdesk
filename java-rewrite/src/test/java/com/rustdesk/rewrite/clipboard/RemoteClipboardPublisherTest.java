package com.rustdesk.rewrite.clipboard;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;

public final class RemoteClipboardPublisherTest {
    public static void main(String[] args) throws Exception {
        publishesChangedClipboardTextOnce();
        doesNotRepublishRememberedRemoteText();
    }

    private static void publishesChangedClipboardTextOnce() throws Exception {
        MutableClipboardSource source = new MutableClipboardSource("copy one");
        RecordingHandle handle = new RecordingHandle();
        RemoteClipboardPublisher publisher = new RemoteClipboardPublisher(
                source,
                new RemoteClipboardSender(new RemoteDesktopChannel(handle)));

        TestSupport.assertTrue(publisher.publishIfChanged(), "first publish");
        TestSupport.assertFalse(publisher.publishIfChanged(), "unchanged publish");
        source.text = "copy two";
        TestSupport.assertTrue(publisher.publishIfChanged(), "changed publish");

        TestSupport.assertEquals(2, handle.sentFrames.size(), "sent frame count");
        RemoteDesktopMessage first = RemoteDesktopMessage.decode(handle.sentFrames.get(0));
        RemoteDesktopMessage second = RemoteDesktopMessage.decode(handle.sentFrames.get(1));
        TestSupport.assertEquals(RemoteDesktopMessageType.CLIPBOARD_TEXT, first.type(), "first message type");
        TestSupport.assertEquals("copy one", first.payloadText(), "first clipboard text");
        TestSupport.assertEquals("copy two", second.payloadText(), "second clipboard text");
    }

    private static void doesNotRepublishRememberedRemoteText() throws Exception {
        MutableClipboardSource source = new MutableClipboardSource("remote copy");
        RecordingHandle handle = new RecordingHandle();
        RemoteClipboardPublisher publisher = new RemoteClipboardPublisher(
                source,
                new RemoteClipboardSender(new RemoteDesktopChannel(handle)));

        publisher.rememberRemoteText("remote copy");

        TestSupport.assertFalse(publisher.publishIfChanged(), "remembered remote text");
        TestSupport.assertEquals(0, handle.sentFrames.size(), "sent frame count");
    }

    private static final class MutableClipboardSource implements LocalClipboardTextSource {
        private String text;

        private MutableClipboardSource(String text) {
            this.text = text;
        }

        @Override
        public Optional<String> text() {
            return Optional.ofNullable(text);
        }
    }

    private static final class RecordingHandle implements RemoteSessionHandle {
        private final Queue<byte[]> incoming = new ArrayDeque<>();
        private final List<byte[]> sentFrames = new ArrayList<>();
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
            sentFrames.add(payload.clone());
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
