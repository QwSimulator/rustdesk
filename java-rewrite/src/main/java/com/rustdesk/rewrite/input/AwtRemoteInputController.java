package com.rustdesk.rewrite.input;

import java.awt.AWTException;
import java.awt.Robot;
import java.awt.event.InputEvent;

public final class AwtRemoteInputController implements RemoteInputController {
    private final InputDevice device;

    public AwtRemoteInputController(InputDevice device) {
        if (device == null) {
            throw new IllegalArgumentException("device is required");
        }
        this.device = device;
    }

    public static AwtRemoteInputController createDefault() throws AWTException {
        return new AwtRemoteInputController(new RobotInputDevice(new Robot()));
    }

    @Override
    public void apply(RemoteInputEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("event is required");
        }
        switch (event.type()) {
            case MOUSE_MOVE -> device.mouseMove(event.x(), event.y());
            case MOUSE_DOWN -> device.mousePress(event.button());
            case MOUSE_UP -> device.mouseRelease(event.button());
            case KEY_DOWN -> device.keyPress(event.keyCode());
            case KEY_UP -> device.keyRelease(event.keyCode());
        }
    }

    public interface InputDevice {
        void mouseMove(int x, int y);

        void keyPress(int keyCode);

        void keyRelease(int keyCode);

        void mousePress(int button);

        void mouseRelease(int button);
    }

    private record RobotInputDevice(Robot robot) implements InputDevice {
        private RobotInputDevice {
            if (robot == null) {
                throw new IllegalArgumentException("robot is required");
            }
        }

        @Override
        public void mouseMove(int x, int y) {
            robot.mouseMove(x, y);
        }

        @Override
        public void keyPress(int keyCode) {
            robot.keyPress(keyCode);
        }

        @Override
        public void keyRelease(int keyCode) {
            robot.keyRelease(keyCode);
        }

        @Override
        public void mousePress(int button) {
            robot.mousePress(buttonMask(button));
        }

        @Override
        public void mouseRelease(int button) {
            robot.mouseRelease(buttonMask(button));
        }

        private static int buttonMask(int button) {
            return switch (button) {
                case 1 -> InputEvent.BUTTON1_DOWN_MASK;
                case 2 -> InputEvent.BUTTON2_DOWN_MASK;
                case 3 -> InputEvent.BUTTON3_DOWN_MASK;
                default -> throw new IllegalArgumentException("unsupported mouse button: " + button);
            };
        }
    }
}
