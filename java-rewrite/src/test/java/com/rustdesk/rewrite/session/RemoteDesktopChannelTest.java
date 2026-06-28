package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Queue;

public final class RemoteDesktopChannelTest {
    public static void main(String[] args) throws IOException {
        sendsRemoteDesktopMessageAsSessionFrame();
        receivesRemoteDesktopMessageFromSessionFrame();
    }

    private static void sendsRemoteDesktopMessageAsSessionFrame() throws IOException {
        RecordingHandle handle = new RecordingHandle();
        RemoteDesktopChannel channel = new RemoteDesktopChannel(handle);
        RemoteDesktopMessage message = RemoteDesktopMessage.screenFrame(
                1280,
                720,
                "raw-rgba",
                new byte[] {7, 8, 9});

        channel.send(message);

        RemoteDesktopMessage decoded = RemoteDesktopMessage.decode(handle.sentFrame);
        TestSupport.assertEquals(RemoteDesktopMessageType.SCREEN_FRAME, decoded.type(), "sent message type");
        TestSupport.assertEquals(1280, decoded.width(), "sent width");
        TestSupport.assertTrue(Arrays.equals(new byte[] {7, 8, 9}, decoded.payload()), "sent payload");
    }

    private static void receivesRemoteDesktopMessageFromSessionFrame() throws IOException {
        RecordingHandle handle = new RecordingHandle();
        handle.incoming.add(RemoteDesktopMessage.inputEvent("key.down code=65").encode());
        RemoteDesktopChannel channel = new RemoteDesktopChannel(handle);

        RemoteDesktopMessage message = channel.receive();

        TestSupport.assertEquals(RemoteDesktopMessageType.INPUT_EVENT, message.type(), "received message type");
        TestSupport.assertEquals("key.down code=65", message.payloadText(), "received payload text");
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
