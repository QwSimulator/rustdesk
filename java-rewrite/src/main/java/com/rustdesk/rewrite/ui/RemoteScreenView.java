package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.protocol.ByteFrameCodec;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Image;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.function.Consumer;

public final class RemoteScreenView extends JPanel {
    private BufferedImage latestImage;
    private Consumer<String> inputEventAction = event -> {
    };

    public RemoteScreenView() {
        setBackground(new Color(22, 24, 28));
        setFocusable(true);
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent event) {
                dispatchMouseMove(event.getX(), event.getY());
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                dispatchMouseMove(event.getX(), event.getY());
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                requestFocusInWindow();
                dispatchMouseDown(event.getButton());
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                dispatchMouseUp(event.getButton());
            }
        });
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                dispatchKeyDown(event.getKeyCode());
            }

            @Override
            public void keyReleased(KeyEvent event) {
                dispatchKeyUp(event.getKeyCode());
            }
        });
    }

    public void showFrame(RemoteDesktopMessage message) throws IOException {
        if (message == null) {
            throw new IllegalArgumentException("message is required");
        }
        if (message.type() != RemoteDesktopMessageType.SCREEN_FRAME) {
            throw new IOException("remote desktop message is not a screen frame");
        }
        if (!"raw-rgba".equals(message.encoding())) {
            throw new IOException("unsupported screen frame encoding: " + message.encoding());
        }
        latestImage = toImage(message);
        repaint();
    }

    public BufferedImage latestImage() {
        return latestImage;
    }

    public void setInputEventAction(Consumer<String> inputEventAction) {
        if (inputEventAction == null) {
            throw new IllegalArgumentException("inputEventAction is required");
        }
        this.inputEventAction = inputEventAction;
    }

    public void dispatchMouseMove(int x, int y) {
        inputEventAction.accept("mouse.move x=" + x + " y=" + y);
    }

    public void dispatchKeyDown(int keyCode) {
        inputEventAction.accept("key.down code=" + keyCode);
    }

    public void dispatchMouseDown(int button) {
        inputEventAction.accept("mouse.down button=" + button);
    }

    public void dispatchMouseUp(int button) {
        inputEventAction.accept("mouse.up button=" + button);
    }

    public void dispatchKeyUp(int keyCode) {
        inputEventAction.accept("key.up code=" + keyCode);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (latestImage == null) {
            return;
        }
        Image scaled = latestImage.getScaledInstance(getWidth(), getHeight(), Image.SCALE_FAST);
        graphics.drawImage(scaled, 0, 0, this);
    }

    private static BufferedImage toImage(RemoteDesktopMessage message) throws IOException {
        byte[] payload = message.payload();
        long expectedLength = (long) message.width() * message.height() * 4L;
        if (expectedLength > ByteFrameCodec.MAX_FRAME_SIZE) {
            throw new IOException("screen frame payload exceeds maximum size");
        }
        if (payload.length != expectedLength) {
            throw new IOException("screen frame payload size does not match dimensions");
        }
        BufferedImage image = new BufferedImage(message.width(), message.height(), BufferedImage.TYPE_INT_ARGB);
        int offset = 0;
        for (int y = 0; y < message.height(); y++) {
            for (int x = 0; x < message.width(); x++) {
                int red = payload[offset++] & 0xff;
                int green = payload[offset++] & 0xff;
                int blue = payload[offset++] & 0xff;
                int alpha = payload[offset++] & 0xff;
                image.setRGB(x, y, (alpha << 24) | (red << 16) | (green << 8) | blue);
            }
        }
        return image;
    }
}
