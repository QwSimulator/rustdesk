package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Queue;

public final class RemoteScreenReceiverTest {
    public static void main(String[] args) throws IOException {
        receivesNextScreenFrameFromChannel();
    }

    private static void receivesNextScreenFrameFromChannel() throws IOException {
        RecordingHandle handle = new RecordingHandle();
        handle.incoming.add(RemoteDesktopMessage.screenFrame(
                2,
                1,
                "raw-rgba",
                new byte[] {
                        (byte) 0xff, 0, 0, (byte) 0xff,
                        0, (byte) 0xff, 0, (byte) 0xff
                }).encode());
        WorkspacePanel panel = new WorkspacePanel();
        RemoteScreenReceiver receiver = new RemoteScreenReceiver(new RemoteDesktopChannel(handle), panel);

        receiver.receiveNext();

        TestSupport.assertEquals(2, panel.remoteScreenWidth(), "remote screen width");
        TestSupport.assertEquals(1, panel.remoteScreenHeight(), "remote screen height");
    }

    private static final class RecordingHandle implements RemoteSessionHandle {
        private final Queue<byte[]> incoming = new ArrayDeque<>();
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
