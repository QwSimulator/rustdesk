package com.rustdesk.rewrite.screen;

import com.rustdesk.rewrite.net.TestSupport;

import java.awt.image.BufferedImage;

public final class AwtScreenCaptureSourceTest {
    public static void main(String[] args) {
        convertsBufferedImageToRawRgbaScreenFrame();
    }

    private static void convertsBufferedImageToRawRgbaScreenFrame() {
        BufferedImage image = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 0x80ff0000);
        image.setRGB(1, 0, 0xff00ff00);

        ScreenFrame frame = AwtScreenCaptureSource.toRawRgbaFrame(image);

        TestSupport.assertEquals(2, frame.width(), "width");
        TestSupport.assertEquals(1, frame.height(), "height");
        TestSupport.assertEquals("raw-rgba", frame.encoding(), "encoding");
        TestSupport.assertBytesEquals(
                new byte[] {
                        (byte) 0xff, 0, 0, (byte) 0x80,
                        0, (byte) 0xff, 0, (byte) 0xff
                },
                frame.pixels(),
                "raw rgba pixels");
    }
}
