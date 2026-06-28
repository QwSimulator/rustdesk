package com.rustdesk.rewrite.input;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;

import java.io.IOException;

public final class RemoteInputSenderTest {
    public static void main(String[] args) throws IOException {
        sendsMouseMoveInputEvent();
        sendsMouseDownInputEvent();
        sendsMouseUpInputEvent();
        sendsKeyDownInputEvent();
        sendsKeyUpInputEvent();
    }

    private static void sendsMouseMoveInputEvent() throws IOException {
        RecordingHandle handle = new RecordingHandle();
        RemoteInputSender sender = new RemoteInputSender(new RemoteDesktopChannel(handle));

        sender.sendMouseMove(12, 34);

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(handle.sentFrame);
        TestSupport.assertEquals(RemoteDesktopMessageType.INPUT_EVENT, message.type(), "message type");
        TestSupport.assertEquals("mouse.move x=12 y=34", message.payloadText(), "payload text");
    }

    private static void sendsKeyDownInputEvent() throws IOException {
        RecordingHandle handle = new RecordingHandle();
        RemoteInputSender sender = new RemoteInputSender(new RemoteDesktopChannel(handle));

        sender.sendKeyDown(65);

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(handle.sentFrame);
        TestSupport.assertEquals(RemoteDesktopMessageType.INPUT_EVENT, message.type(), "message type");
        TestSupport.assertEquals("key.down code=65", message.payloadText(), "payload text");
    }

    private static void sendsMouseDownInputEvent() throws IOException {
        RecordingHandle handle = new RecordingHandle();
        RemoteInputSender sender = new RemoteInputSender(new RemoteDesktopChannel(handle));

        sender.sendMouseDown(1);

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(handle.sentFrame);
        TestSupport.assertEquals("mouse.down button=1", message.payloadText(), "payload text");
    }

    private static void sendsMouseUpInputEvent() throws IOException {
        RecordingHandle handle = new RecordingHandle();
        RemoteInputSender sender = new RemoteInputSender(new RemoteDesktopChannel(handle));

        sender.sendMouseUp(1);

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(handle.sentFrame);
        TestSupport.assertEquals("mouse.up button=1", message.payloadText(), "payload text");
    }

    private static void sendsKeyUpInputEvent() throws IOException {
        RecordingHandle handle = new RecordingHandle();
        RemoteInputSender sender = new RemoteInputSender(new RemoteDesktopChannel(handle));

        sender.sendKeyUp(65);

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(handle.sentFrame);
        TestSupport.assertEquals("key.up code=65", message.payloadText(), "payload text");
    }

    private static final class RecordingHandle implements RemoteSessionHandle {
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
            throw new IOException("read is not needed in this test");
        }
    }
}
