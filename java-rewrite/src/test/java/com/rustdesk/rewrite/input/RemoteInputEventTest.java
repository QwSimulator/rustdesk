package com.rustdesk.rewrite.input;

import com.rustdesk.rewrite.net.TestSupport;

public final class RemoteInputEventTest {
    public static void main(String[] args) {
        parsesMouseMoveEvent();
        parsesMouseDownEvent();
        parsesMouseUpEvent();
        parsesKeyDownEvent();
        parsesKeyUpEvent();
        rejectsUnknownInputEvent();
        rejectsUnsupportedMouseButton();
        rejectsNonPositiveKeyCode();
        rejectsNegativeMouseCoordinate();
        rejectsDuplicateInputField();
        rejectsUnexpectedInputFields();
        constructorRejectsInvalidEventFields();
    }

    private static void parsesMouseMoveEvent() {
        RemoteInputEvent event = RemoteInputEvent.parse("mouse.move x=120 y=340");

        TestSupport.assertEquals(RemoteInputEventType.MOUSE_MOVE, event.type(), "event type");
        TestSupport.assertEquals(120, event.x(), "x");
        TestSupport.assertEquals(340, event.y(), "y");
    }

    private static void parsesKeyDownEvent() {
        RemoteInputEvent event = RemoteInputEvent.parse("key.down code=65");

        TestSupport.assertEquals(RemoteInputEventType.KEY_DOWN, event.type(), "event type");
        TestSupport.assertEquals(65, event.keyCode(), "key code");
    }

    private static void parsesMouseDownEvent() {
        RemoteInputEvent event = RemoteInputEvent.parse("mouse.down button=1");

        TestSupport.assertEquals(RemoteInputEventType.MOUSE_DOWN, event.type(), "event type");
        TestSupport.assertEquals(1, event.button(), "button");
    }

    private static void parsesMouseUpEvent() {
        RemoteInputEvent event = RemoteInputEvent.parse("mouse.up button=1");

        TestSupport.assertEquals(RemoteInputEventType.MOUSE_UP, event.type(), "event type");
        TestSupport.assertEquals(1, event.button(), "button");
    }

    private static void parsesKeyUpEvent() {
        RemoteInputEvent event = RemoteInputEvent.parse("key.up code=65");

        TestSupport.assertEquals(RemoteInputEventType.KEY_UP, event.type(), "event type");
        TestSupport.assertEquals(65, event.keyCode(), "key code");
    }

    private static void rejectsUnknownInputEvent() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> RemoteInputEvent.parse("clipboard.set text=hello"),
                "unknown input event");
    }

    private static void rejectsUnsupportedMouseButton() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> RemoteInputEvent.parse("mouse.down button=9"),
                "unsupported mouse button");
    }

    private static void rejectsNonPositiveKeyCode() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> RemoteInputEvent.parse("key.down code=0"),
                "non positive key code");
    }

    private static void rejectsNegativeMouseCoordinate() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> RemoteInputEvent.parse("mouse.move x=-1 y=20"),
                "negative mouse coordinate");
    }

    private static void rejectsDuplicateInputField() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> RemoteInputEvent.parse("mouse.move x=1 x=2 y=3"),
                "duplicate input field");
    }

    private static void rejectsUnexpectedInputFields() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> RemoteInputEvent.parse("key.down code=65 x=1"),
                "unexpected key field");
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> RemoteInputEvent.parse("mouse.move x=1 y=2 code=65"),
                "unexpected mouse move field");
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> RemoteInputEvent.parse("mouse.down button=1 x=1"),
                "unexpected mouse button field");
    }

    private static void constructorRejectsInvalidEventFields() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> new RemoteInputEvent(RemoteInputEventType.MOUSE_MOVE, -1, 2, 0, 0),
                "constructor negative mouse coordinate");
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> new RemoteInputEvent(RemoteInputEventType.MOUSE_DOWN, 0, 0, 0, 9),
                "constructor unsupported mouse button");
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> new RemoteInputEvent(RemoteInputEventType.KEY_DOWN, 0, 0, 0, 0),
                "constructor non positive key code");
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> new RemoteInputEvent(RemoteInputEventType.KEY_DOWN, 1, 0, 65, 0),
                "constructor unexpected key field");
    }
}
