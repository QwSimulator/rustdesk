package com.rustdesk.rewrite.input;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class RemoteInputEventHandlerTest {
    public static void main(String[] args) throws IOException {
        dispatchesInputEventMessageToController();
        rejectsNonInputMessages();
    }

    private static void dispatchesInputEventMessageToController() throws IOException {
        RecordingController controller = new RecordingController();
        RemoteInputEventHandler handler = new RemoteInputEventHandler(controller);

        handler.handle(RemoteDesktopMessage.inputEvent("mouse.move x=5 y=9"));

        TestSupport.assertEquals(1, controller.events.size(), "dispatched event count");
        TestSupport.assertEquals(RemoteInputEventType.MOUSE_MOVE, controller.events.get(0).type(), "event type");
        TestSupport.assertEquals(5, controller.events.get(0).x(), "x");
        TestSupport.assertEquals(9, controller.events.get(0).y(), "y");
    }

    private static void rejectsNonInputMessages() {
        RemoteInputEventHandler handler = new RemoteInputEventHandler(event -> {
        });

        TestSupport.assertThrows(
                IOException.class,
                () -> handler.handle(RemoteDesktopMessage.screenFrame(1, 1, "raw-rgba", new byte[] {0, 0, 0, 0})),
                "non input message");
    }

    private static final class RecordingController implements RemoteInputController {
        private final List<RemoteInputEvent> events = new ArrayList<>();

        @Override
        public void apply(RemoteInputEvent event) {
            events.add(event);
        }
    }
}
