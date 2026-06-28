package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;

import java.io.IOException;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

public final class RemoteScreenViewTest {
    public static void main(String[] args) throws IOException {
        rendersRawRgbaScreenFrame();
        rejectsNonScreenFrameMessage();
        rejectsScreenFrameWithOverflowingDimensions();
        dispatchesMouseMoveInputEvent();
        dispatchesMouseButtonInputEvents();
        dispatchesKeyDownInputEvent();
        dispatchesKeyUpInputEvent();
    }

    private static void rendersRawRgbaScreenFrame() throws IOException {
        RemoteScreenView view = new RemoteScreenView();
        RemoteDesktopMessage message = RemoteDesktopMessage.screenFrame(
                2,
                1,
                "raw-rgba",
                new byte[] {
                        (byte) 0xff, 0, 0, (byte) 0xff,
                        0, (byte) 0xff, 0, (byte) 0x80
                });

        view.showFrame(message);

        BufferedImage image = view.latestImage();
        TestSupport.assertEquals(2, image.getWidth(), "image width");
        TestSupport.assertEquals(1, image.getHeight(), "image height");
        TestSupport.assertEquals(0xffff0000, image.getRGB(0, 0), "first pixel");
        TestSupport.assertEquals(0x8000ff00, image.getRGB(1, 0), "second pixel");
    }

    private static void rejectsNonScreenFrameMessage() {
        RemoteScreenView view = new RemoteScreenView();

        TestSupport.assertThrows(
                IOException.class,
                () -> view.showFrame(RemoteDesktopMessage.inputEvent("key.down code=65")),
                "non screen frame");
    }

    private static void rejectsScreenFrameWithOverflowingDimensions() {
        RemoteScreenView view = new RemoteScreenView();

        TestSupport.assertThrows(
                IOException.class,
                () -> view.showFrame(RemoteDesktopMessage.screenFrame(
                        65_536,
                        65_536,
                        "raw-rgba",
                        new byte[0])),
                "overflowing screen frame dimensions");
    }

    private static void dispatchesMouseMoveInputEvent() throws IOException {
        List<String> events = new ArrayList<>();
        RemoteScreenView view = new RemoteScreenView();
        view.setInputEventAction(events::add);

        view.dispatchMouseMove(10, 20);

        TestSupport.assertEquals(List.of("mouse.move x=10 y=20"), events, "input events");
    }

    private static void dispatchesKeyDownInputEvent() throws IOException {
        List<String> events = new ArrayList<>();
        RemoteScreenView view = new RemoteScreenView();
        view.setInputEventAction(events::add);

        view.dispatchKeyDown(66);

        TestSupport.assertEquals(List.of("key.down code=66"), events, "input events");
    }

    private static void dispatchesMouseButtonInputEvents() throws IOException {
        List<String> events = new ArrayList<>();
        RemoteScreenView view = new RemoteScreenView();
        view.setInputEventAction(events::add);

        view.dispatchMouseDown(1);
        view.dispatchMouseUp(1);

        TestSupport.assertEquals(List.of("mouse.down button=1", "mouse.up button=1"), events, "input events");
    }

    private static void dispatchesKeyUpInputEvent() throws IOException {
        List<String> events = new ArrayList<>();
        RemoteScreenView view = new RemoteScreenView();
        view.setInputEventAction(events::add);

        view.dispatchKeyUp(66);

        TestSupport.assertEquals(List.of("key.up code=66"), events, "input events");
    }
}
