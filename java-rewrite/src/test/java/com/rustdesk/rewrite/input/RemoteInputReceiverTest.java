package com.rustdesk.rewrite.input;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

public final class RemoteInputReceiverTest {
    public static void main(String[] args) throws IOException {
        receivesNextInputMessageFromChannel();
    }

    private static void receivesNextInputMessageFromChannel() throws IOException {
        RecordingHandle handle = new RecordingHandle();
        handle.incoming.add(RemoteDesktopMessage.inputEvent("key.down code=66").encode());
        RecordingController controller = new RecordingController();
        RemoteInputReceiver receiver = new RemoteInputReceiver(
                new RemoteDesktopChannel(handle),
                new RemoteInputEventHandler(controller));

        receiver.receiveNext();

        TestSupport.assertEquals(1, controller.events.size(), "event count");
        TestSupport.assertEquals(RemoteInputEventType.KEY_DOWN, controller.events.get(0).type(), "event type");
        TestSupport.assertEquals(66, controller.events.get(0).keyCode(), "key code");
    }

    private static final class RecordingController implements RemoteInputController {
        private final List<RemoteInputEvent> events = new ArrayList<>();

        @Override
        public void apply(RemoteInputEvent event) {
            events.add(event);
        }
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
