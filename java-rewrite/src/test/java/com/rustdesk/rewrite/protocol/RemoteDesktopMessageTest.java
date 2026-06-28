package com.rustdesk.rewrite.protocol;

import com.rustdesk.rewrite.net.TestSupport;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public final class RemoteDesktopMessageTest {
    public static void main(String[] args) throws IOException {
        screenFrameRoundTripsThroughWireFormat();
        inputEventRoundTripsThroughWireFormat();
        clipboardTextRoundTripsThroughWireFormat();
        fileTransferMessagesRoundTripThroughWireFormat();
        audioFrameRoundTripsThroughWireFormat();
        unknownMessageTypeIsRejected();
        negativePayloadLengthIsRejected();
        duplicateHeaderFieldIsRejected();
        unknownHeaderFieldIsRejected();
        encodingLineBreaksAreRejected();
        decodedEncodingLineBreaksAreRejected();
        duplicateFileMetadataFieldIsRejected();
        unknownFileStartMetadataFieldIsRejected();
        unknownFileEndMetadataFieldIsRejected();
    }

    private static void screenFrameRoundTripsThroughWireFormat() throws IOException {
        RemoteDesktopMessage message = RemoteDesktopMessage.screenFrame(
                1920,
                1080,
                "raw-rgba",
                new byte[] {1, 2, 3, 4});

        RemoteDesktopMessage decoded = RemoteDesktopMessage.decode(message.encode());

        TestSupport.assertEquals(RemoteDesktopMessageType.SCREEN_FRAME, decoded.type(), "message type");
        TestSupport.assertEquals(1920, decoded.width(), "width");
        TestSupport.assertEquals(1080, decoded.height(), "height");
        TestSupport.assertEquals("raw-rgba", decoded.encoding(), "encoding");
        TestSupport.assertTrue(Arrays.equals(new byte[] {1, 2, 3, 4}, decoded.payload()), "payload");
    }

    private static void inputEventRoundTripsThroughWireFormat() throws IOException {
        RemoteDesktopMessage message = RemoteDesktopMessage.inputEvent("mouse.move x=100 y=250");

        RemoteDesktopMessage decoded = RemoteDesktopMessage.decode(message.encode());

        TestSupport.assertEquals(RemoteDesktopMessageType.INPUT_EVENT, decoded.type(), "message type");
        TestSupport.assertEquals("text/plain", decoded.encoding(), "encoding");
        TestSupport.assertEquals("mouse.move x=100 y=250", decoded.payloadText(), "payload text");
    }

    private static void clipboardTextRoundTripsThroughWireFormat() throws IOException {
        RemoteDesktopMessage message = RemoteDesktopMessage.clipboardText("你好 RustDesk");

        RemoteDesktopMessage decoded = RemoteDesktopMessage.decode(message.encode());

        TestSupport.assertEquals(RemoteDesktopMessageType.CLIPBOARD_TEXT, decoded.type(), "message type");
        TestSupport.assertEquals("text/plain; charset=utf-8", decoded.encoding(), "encoding");
        TestSupport.assertEquals("你好 RustDesk", decoded.payloadText(), "clipboard text");
    }

    private static void fileTransferMessagesRoundTripThroughWireFormat() throws IOException {
        RemoteDesktopMessage start = RemoteDesktopMessage.fileStart("report.txt", 7);
        RemoteDesktopMessage chunk = RemoteDesktopMessage.fileChunk(new byte[] {1, 2, 3});
        RemoteDesktopMessage end = RemoteDesktopMessage.fileEnd("report.txt");

        RemoteDesktopMessage decodedStart = RemoteDesktopMessage.decode(start.encode());
        RemoteDesktopMessage decodedChunk = RemoteDesktopMessage.decode(chunk.encode());
        RemoteDesktopMessage decodedEnd = RemoteDesktopMessage.decode(end.encode());

        TestSupport.assertEquals(RemoteDesktopMessageType.FILE_START, decodedStart.type(), "start message type");
        TestSupport.assertEquals("report.txt", decodedStart.fileName(), "start file name");
        TestSupport.assertEquals(7L, decodedStart.fileSize(), "start file size");
        TestSupport.assertEquals(RemoteDesktopMessageType.FILE_CHUNK, decodedChunk.type(), "chunk message type");
        TestSupport.assertBytesEquals(new byte[] {1, 2, 3}, decodedChunk.payload(), "chunk payload");
        TestSupport.assertEquals(RemoteDesktopMessageType.FILE_END, decodedEnd.type(), "end message type");
        TestSupport.assertEquals("report.txt", decodedEnd.fileName(), "end file name");
    }

    private static void audioFrameRoundTripsThroughWireFormat() throws IOException {
        RemoteDesktopMessage message = RemoteDesktopMessage.audioFrame(
                "pcm-s16le; sample-rate=48000; channels=2",
                new byte[] {1, 2, 3, 4});

        RemoteDesktopMessage decoded = RemoteDesktopMessage.decode(message.encode());

        TestSupport.assertEquals(RemoteDesktopMessageType.AUDIO_FRAME, decoded.type(), "message type");
        TestSupport.assertEquals("pcm-s16le; sample-rate=48000; channels=2", decoded.encoding(), "encoding");
        TestSupport.assertBytesEquals(new byte[] {1, 2, 3, 4}, decoded.payload(), "payload");
    }

    private static void unknownMessageTypeIsRejected() {
        byte[] wire = "RDJ-MSG/1\ntype=missing\nencoding=text/plain\npayload-length=0\n\n"
                .getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> RemoteDesktopMessage.decode(wire),
                "unknown message type");
    }

    private static void negativePayloadLengthIsRejected() {
        byte[] wire = "RDJ-MSG/1\ntype=input-event\nencoding=text/plain\npayload-length=-1\n\n"
                .getBytes(StandardCharsets.UTF_8);

        try {
            RemoteDesktopMessage.decode(wire);
            throw new AssertionError("negative payload length: expected IOException");
        } catch (IOException error) {
            TestSupport.assertEquals(
                    "remote desktop message payload-length must not be negative",
                    error.getMessage(),
                    "negative payload length");
        }
    }

    private static void duplicateHeaderFieldIsRejected() {
        byte[] wire = "RDJ-MSG/1\ntype=input-event\ntype=clipboard-text\nencoding=text/plain\npayload-length=0\n\n"
                .getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> RemoteDesktopMessage.decode(wire),
                "duplicate header field");
    }

    private static void unknownHeaderFieldIsRejected() {
        byte[] wire = "RDJ-MSG/1\ntype=input-event\nencoding=text/plain\npayload-length=0\npriority=high\n\n"
                .getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> RemoteDesktopMessage.decode(wire),
                "unknown header field");
    }

    private static void encodingLineBreaksAreRejected() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> RemoteDesktopMessage.audioFrame("pcm-s16le\npayload-length=0", new byte[] {1}),
                "encoding line break");
    }

    private static void decodedEncodingLineBreaksAreRejected() {
        byte[] wire = "RDJ-MSG/1\ntype=input-event\nencoding=text/plain\r\npayload-length=0\n\n"
                .getBytes(StandardCharsets.UTF_8);

        TestSupport.assertThrows(
                IOException.class,
                () -> RemoteDesktopMessage.decode(wire),
                "decoded encoding line break");
    }

    private static void duplicateFileMetadataFieldIsRejected() throws IOException {
        byte[] payload = "name-base64=cmVwb3J0LnR4dA==\nname-base64=b3RoZXIudHh0\nsize=7\n"
                .getBytes(StandardCharsets.UTF_8);
        byte[] header = ("RDJ-MSG/1\ntype=file-start\nencoding=text/plain; charset=utf-8\npayload-length="
                + payload.length + "\n\n").getBytes(StandardCharsets.UTF_8);
        byte[] wire = new byte[header.length + payload.length];
        System.arraycopy(header, 0, wire, 0, header.length);
        System.arraycopy(payload, 0, wire, header.length, payload.length);

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(wire);

        TestSupport.assertThrows(
                IOException.class,
                message::fileName,
                "duplicate file metadata field");
    }

    private static void unknownFileStartMetadataFieldIsRejected() throws IOException {
        byte[] payload = "name-base64=cmVwb3J0LnR4dA==\nsize=7\nchecksum=abc\n"
                .getBytes(StandardCharsets.UTF_8);
        byte[] header = ("RDJ-MSG/1\ntype=file-start\nencoding=text/plain; charset=utf-8\npayload-length="
                + payload.length + "\n\n").getBytes(StandardCharsets.UTF_8);
        byte[] wire = new byte[header.length + payload.length];
        System.arraycopy(header, 0, wire, 0, header.length);
        System.arraycopy(payload, 0, wire, header.length, payload.length);

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(wire);

        TestSupport.assertThrows(
                IOException.class,
                message::fileSize,
                "unknown file start metadata field");
    }

    private static void unknownFileEndMetadataFieldIsRejected() throws IOException {
        byte[] payload = "name-base64=cmVwb3J0LnR4dA==\nsize=7\n"
                .getBytes(StandardCharsets.UTF_8);
        byte[] header = ("RDJ-MSG/1\ntype=file-end\nencoding=text/plain; charset=utf-8\npayload-length="
                + payload.length + "\n\n").getBytes(StandardCharsets.UTF_8);
        byte[] wire = new byte[header.length + payload.length];
        System.arraycopy(header, 0, wire, 0, header.length);
        System.arraycopy(payload, 0, wire, header.length, payload.length);

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(wire);

        TestSupport.assertThrows(
                IOException.class,
                message::fileName,
                "unknown file end metadata field");
    }
}
