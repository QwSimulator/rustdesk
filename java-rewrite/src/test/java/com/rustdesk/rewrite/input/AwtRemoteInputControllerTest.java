package com.rustdesk.rewrite.input;

import com.rustdesk.rewrite.net.TestSupport;

import java.util.ArrayList;
import java.util.List;

public final class AwtRemoteInputControllerTest {
    public static void main(String[] args) {
        appliesMouseMoveEventToInputDevice();
        appliesMouseDownEventToInputDevice();
        appliesMouseUpEventToInputDevice();
        appliesKeyDownEventToInputDevice();
        appliesKeyUpEventToInputDevice();
    }

    private static void appliesMouseMoveEventToInputDevice() {
        RecordingInputDevice device = new RecordingInputDevice();
        AwtRemoteInputController controller = new AwtRemoteInputController(device);

        controller.apply(new RemoteInputEvent(RemoteInputEventType.MOUSE_MOVE, 12, 34, 0));

        TestSupport.assertEquals(List.of("mouseMove:12,34"), device.calls, "device calls");
    }

    private static void appliesKeyDownEventToInputDevice() {
        RecordingInputDevice device = new RecordingInputDevice();
        AwtRemoteInputController controller = new AwtRemoteInputController(device);

        controller.apply(new RemoteInputEvent(RemoteInputEventType.KEY_DOWN, 0, 0, 65));

        TestSupport.assertEquals(List.of("keyPress:65"), device.calls, "device calls");
    }

    private static void appliesMouseDownEventToInputDevice() {
        RecordingInputDevice device = new RecordingInputDevice();
        AwtRemoteInputController controller = new AwtRemoteInputController(device);

        controller.apply(new RemoteInputEvent(RemoteInputEventType.MOUSE_DOWN, 0, 0, 0, 1));

        TestSupport.assertEquals(List.of("mousePress:1"), device.calls, "device calls");
    }

    private static void appliesMouseUpEventToInputDevice() {
        RecordingInputDevice device = new RecordingInputDevice();
        AwtRemoteInputController controller = new AwtRemoteInputController(device);

        controller.apply(new RemoteInputEvent(RemoteInputEventType.MOUSE_UP, 0, 0, 0, 1));

        TestSupport.assertEquals(List.of("mouseRelease:1"), device.calls, "device calls");
    }

    private static void appliesKeyUpEventToInputDevice() {
        RecordingInputDevice device = new RecordingInputDevice();
        AwtRemoteInputController controller = new AwtRemoteInputController(device);

        controller.apply(new RemoteInputEvent(RemoteInputEventType.KEY_UP, 0, 0, 65, 0));

        TestSupport.assertEquals(List.of("keyRelease:65"), device.calls, "device calls");
    }

    private static final class RecordingInputDevice implements AwtRemoteInputController.InputDevice {
        private final List<String> calls = new ArrayList<>();

        @Override
        public void mouseMove(int x, int y) {
            calls.add("mouseMove:" + x + "," + y);
        }

        @Override
        public void keyPress(int keyCode) {
            calls.add("keyPress:" + keyCode);
        }

        @Override
        public void keyRelease(int keyCode) {
            calls.add("keyRelease:" + keyCode);
        }

        @Override
        public void mousePress(int button) {
            calls.add("mousePress:" + button);
        }

        @Override
        public void mouseRelease(int button) {
            calls.add("mouseRelease:" + button);
        }
    }
}
