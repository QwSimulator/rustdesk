package com.rustdesk.rewrite.protocol;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class ByteFrameCodec {
    public static final int MAX_FRAME_SIZE = 128 * 1024 * 1024;

    private static final int HEADER_SIZE = 4;

    private ByteFrameCodec() {
    }

    public static void writeFrame(OutputStream output, byte[] payload) throws IOException {
        if (output == null) {
            throw new IllegalArgumentException("output is required");
        }
        if (payload == null) {
            throw new IllegalArgumentException("payload is required");
        }
        requireFrameSize(payload.length);
        output.write((payload.length >>> 24) & 0xff);
        output.write((payload.length >>> 16) & 0xff);
        output.write((payload.length >>> 8) & 0xff);
        output.write(payload.length & 0xff);
        output.write(payload);
        output.flush();
    }

    public static byte[] readFrame(InputStream input) throws IOException {
        if (input == null) {
            throw new IllegalArgumentException("input is required");
        }
        byte[] header = input.readNBytes(HEADER_SIZE);
        if (header.length != HEADER_SIZE) {
            throw new EOFException("frame header is incomplete");
        }
        int length = ((header[0] & 0xff) << 24)
                | ((header[1] & 0xff) << 16)
                | ((header[2] & 0xff) << 8)
                | (header[3] & 0xff);
        requireFrameSize(length);
        byte[] payload = input.readNBytes(length);
        if (payload.length != length) {
            throw new EOFException("frame payload is incomplete");
        }
        return payload;
    }

    private static void requireFrameSize(int length) throws IOException {
        if (length < 0) {
            throw new IOException("frame payload length must not be negative: " + length);
        }
        if (length > MAX_FRAME_SIZE) {
            throw new IOException("frame payload exceeds maximum size: " + length + " > " + MAX_FRAME_SIZE);
        }
    }
}
