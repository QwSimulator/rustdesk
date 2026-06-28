package com.rustdesk.rewrite.screen;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Queue;

public final class ScreenFramePublisherTest {
    public static void main(String[] args) throws IOException {
        publishesCapturedFrameAsRemoteDesktopMessage();
        rejectsRawRgbaFrameWithMismatchedPixelLength();
    }

    private static void publishesCapturedFrameAsRemoteDesktopMessage() throws IOException {
        RecordingHandle handle = new RecordingHandle();
        ScreenFramePublisher publisher = new ScreenFramePublisher(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {10, 20, 30, 40}),
                new RemoteDesktopChannel(handle));

        publisher.publishNextFrame();

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(handle.sentFrame);
        TestSupport.assertEquals(RemoteDesktopMessageType.SCREEN_FRAME, message.type(), "message type");
        TestSupport.assertEquals(1, message.width(), "width");
        TestSupport.assertEquals(1, message.height(), "height");
        TestSupport.assertEquals("raw-rgba", message.encoding(), "encoding");
        TestSupport.assertBytesEquals(new byte[] {10, 20, 30, 40}, message.payload(), "payload");
    }

    private static void rejectsRawRgbaFrameWithMismatchedPixelLength() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> new ScreenFrame(2, 2, "raw-rgba", new byte[] {10, 20, 30, 40}),
                "raw rgba pixel length");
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
