package com.rustdesk.rewrite.screen;

public record ScreenFrame(int width, int height, String encoding, byte[] pixels) {
    public ScreenFrame {
        if (width <= 0) {
            throw new IllegalArgumentException("width must be positive");
        }
        if (height <= 0) {
            throw new IllegalArgumentException("height must be positive");
        }
        if (encoding == null || encoding.isBlank()) {
            throw new IllegalArgumentException("encoding is required");
        }
        if (pixels == null) {
            throw new IllegalArgumentException("pixels is required");
        }
        if ("raw-rgba".equals(encoding)) {
            long expectedLength = (long) width * height * 4L;
            if (pixels.length != expectedLength) {
                throw new IllegalArgumentException("raw-rgba pixel length does not match dimensions");
            }
        }
        pixels = pixels.clone();
    }

    @Override
    public byte[] pixels() {
        return pixels.clone();
    }
}
