package com.rustdesk.rewrite.protocol;

import com.rustdesk.rewrite.net.TestSupport;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.util.Arrays;

public final class ByteFrameCodecTest {
    public static void main(String[] args) throws IOException {
        writesLengthPrefixedPayload();
        readsMultipleFramesInOrder();
        truncatedPayloadIsRejected();
        negativePayloadLengthIsRejectedBeforeRead();
        oversizedPayloadIsRejectedBeforeAllocation();
        oversizedPayloadWriteIsRejected();
    }

    private static void writesLengthPrefixedPayload() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ByteFrameCodec.writeFrame(output, new byte[] {1, 2, 3});

        TestSupport.assertTrue(
                Arrays.equals(new byte[] {0, 0, 0, 3, 1, 2, 3}, output.toByteArray()),
                "encoded frame");
    }

    private static void readsMultipleFramesInOrder() throws IOException {
        byte[] stream = new byte[] {
                0, 0, 0, 2, 10, 11,
                0, 0, 0, 1, 12
        };
        ByteArrayInputStream input = new ByteArrayInputStream(stream);

        TestSupport.assertTrue(Arrays.equals(new byte[] {10, 11}, ByteFrameCodec.readFrame(input)), "first frame");
        TestSupport.assertTrue(Arrays.equals(new byte[] {12}, ByteFrameCodec.readFrame(input)), "second frame");
    }

    private static void truncatedPayloadIsRejected() {
        byte[] stream = new byte[] {0, 0, 0, 3, 1, 2};

        TestSupport.assertThrows(
                EOFException.class,
                () -> ByteFrameCodec.readFrame(new ByteArrayInputStream(stream)),
                "truncated payload");
    }

    private static void negativePayloadLengthIsRejectedBeforeRead() {
        byte[] stream = new byte[] {(byte) 0xff, (byte) 0xff, (byte) 0xff, (byte) 0xff};

        try {
            ByteFrameCodec.readFrame(new ByteArrayInputStream(stream));
            throw new AssertionError("negative payload length: expected IOException");
        } catch (IOException error) {
            TestSupport.assertEquals(
                    "frame payload length must not be negative: -1",
                    error.getMessage(),
                    "negative payload length");
        }
    }

    private static void oversizedPayloadIsRejectedBeforeAllocation() {
        int length = ByteFrameCodec.MAX_FRAME_SIZE + 1;
        byte[] stream = new byte[] {
                (byte) ((length >>> 24) & 0xff),
                (byte) ((length >>> 16) & 0xff),
                (byte) ((length >>> 8) & 0xff),
                (byte) (length & 0xff)
        };

        try {
            ByteFrameCodec.readFrame(new ByteArrayInputStream(stream));
            throw new AssertionError("oversized payload: expected IOException");
        } catch (IOException error) {
            TestSupport.assertEquals(
                    "frame payload exceeds maximum size: " + length + " > " + ByteFrameCodec.MAX_FRAME_SIZE,
                    error.getMessage(),
                    "oversized payload");
        }
    }

    private static void oversizedPayloadWriteIsRejected() throws IOException {
        byte[] payload = new byte[ByteFrameCodec.MAX_FRAME_SIZE + 1];
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        try {
            ByteFrameCodec.writeFrame(output, payload);
            throw new AssertionError("oversized payload write: expected IOException");
        } catch (IOException error) {
            TestSupport.assertEquals(
                    "frame payload exceeds maximum size: " + payload.length + " > " + ByteFrameCodec.MAX_FRAME_SIZE,
                    error.getMessage(),
                    "oversized payload write");
            TestSupport.assertEquals(0, output.size(), "oversized payload write does not emit partial frame");
        }
    }
}
