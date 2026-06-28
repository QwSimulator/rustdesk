package com.rustdesk.rewrite.screen;

import java.awt.AWTException;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;

public final class AwtScreenCaptureSource implements ScreenCaptureSource {
    private final Robot robot;
    private final Rectangle captureBounds;

    public AwtScreenCaptureSource(Robot robot, Rectangle captureBounds) {
        if (robot == null) {
            throw new IllegalArgumentException("robot is required");
        }
        if (captureBounds == null || captureBounds.width <= 0 || captureBounds.height <= 0) {
            throw new IllegalArgumentException("captureBounds must be positive");
        }
        this.robot = robot;
        this.captureBounds = new Rectangle(captureBounds);
    }

    public static AwtScreenCaptureSource fullScreen() throws AWTException {
        return new AwtScreenCaptureSource(new Robot(), fullScreenBounds());
    }

    @Override
    public ScreenFrame capture() {
        return toRawRgbaFrame(robot.createScreenCapture(captureBounds));
    }

    public static ScreenFrame toRawRgbaFrame(BufferedImage image) {
        if (image == null) {
            throw new IllegalArgumentException("image is required");
        }
        byte[] pixels = new byte[image.getWidth() * image.getHeight() * 4];
        int offset = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                pixels[offset++] = (byte) ((argb >>> 16) & 0xff);
                pixels[offset++] = (byte) ((argb >>> 8) & 0xff);
                pixels[offset++] = (byte) (argb & 0xff);
                pixels[offset++] = (byte) ((argb >>> 24) & 0xff);
            }
        }
        return new ScreenFrame(image.getWidth(), image.getHeight(), "raw-rgba", pixels);
    }

    private static Rectangle fullScreenBounds() {
        if (GraphicsEnvironment.isHeadless()) {
            throw new IllegalStateException("screen capture is unavailable in headless mode");
        }
        return new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
    }
}
