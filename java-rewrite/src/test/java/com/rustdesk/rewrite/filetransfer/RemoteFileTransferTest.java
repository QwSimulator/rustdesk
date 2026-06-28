package com.rustdesk.rewrite.filetransfer;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

public final class RemoteFileTransferTest {
    public static void main(String[] args) throws Exception {
        sendsFileAsStartChunksAndEndMessages();
        receivesFileMessagesIntoTargetDirectory();
        rejectsUnsafeFileName();
        rejectsFileNameControlCharacters();
        rejectsWindowsReservedFileNames();
        rejectsFileNamesWithTrailingSpaceOrDot();
        senderRejectsFileNameControlCharacters();
        senderRejectsWindowsReservedFileNames();
        rejectsExistingTargetFileWithoutOverwriting();
        incompleteTransferDoesNotExposeFinalFile();
        invalidStartMetadataAbortsAndCleansTransfer();
        oversizedChunkAbortsAndCleansTransfer();
        mismatchedEndFileNameAbortsAndCleansTransfer();
        shortTransferEndAbortsAndCleansTransfer();
    }

    private static void sendsFileAsStartChunksAndEndMessages() throws Exception {
        Path directory = Files.createTempDirectory("rustdesk-java-file-send");
        Path file = directory.resolve("note.txt");
        Files.writeString(file, "hello remote");
        RecordingHandle handle = new RecordingHandle();
        RemoteFileTransferSender sender = new RemoteFileTransferSender(
                new RemoteDesktopChannel(handle),
                5);

        sender.send(file);

        TestSupport.assertEquals(5, handle.sentFrames.size(), "message count");
        RemoteDesktopMessage start = RemoteDesktopMessage.decode(handle.sentFrames.get(0));
        RemoteDesktopMessage firstChunk = RemoteDesktopMessage.decode(handle.sentFrames.get(1));
        RemoteDesktopMessage last = RemoteDesktopMessage.decode(handle.sentFrames.get(4));
        TestSupport.assertEquals(RemoteDesktopMessageType.FILE_START, start.type(), "start type");
        TestSupport.assertEquals("note.txt", start.fileName(), "file name");
        TestSupport.assertEquals(12L, start.fileSize(), "file size");
        TestSupport.assertEquals(RemoteDesktopMessageType.FILE_CHUNK, firstChunk.type(), "chunk type");
        TestSupport.assertBytesEquals("hello".getBytes(java.nio.charset.StandardCharsets.UTF_8), firstChunk.payload(), "first chunk");
        TestSupport.assertEquals(RemoteDesktopMessageType.FILE_END, last.type(), "end type");
        TestSupport.assertEquals("note.txt", last.fileName(), "end file name");
    }

    private static void receivesFileMessagesIntoTargetDirectory() throws Exception {
        Path targetDirectory = Files.createTempDirectory("rustdesk-java-file-receive");
        RemoteFileTransferReceiver receiver = new RemoteFileTransferReceiver(targetDirectory);

        receiver.handle(RemoteDesktopMessage.fileStart("received.txt", 11));
        receiver.handle(RemoteDesktopMessage.fileChunk("hello ".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        receiver.handle(RemoteDesktopMessage.fileChunk("world".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        receiver.handle(RemoteDesktopMessage.fileEnd("received.txt"));

        TestSupport.assertEquals("hello world", Files.readString(targetDirectory.resolve("received.txt")), "received content");
    }

    private static void rejectsUnsafeFileName() throws IOException {
        Path targetDirectory = Files.createTempDirectory("rustdesk-java-file-reject");
        RemoteFileTransferReceiver receiver = new RemoteFileTransferReceiver(targetDirectory);

        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.fileStart("../escape.txt", 1)),
                "unsafe file name");
    }

    private static void rejectsFileNameControlCharacters() throws IOException {
        Path targetDirectory = Files.createTempDirectory("rustdesk-java-file-control-char");
        RemoteFileTransferReceiver receiver = new RemoteFileTransferReceiver(targetDirectory);

        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.fileStart("bad\nname.txt", 1)),
                "control character file name");
    }

    private static void rejectsWindowsReservedFileNames() throws IOException {
        Path targetDirectory = Files.createTempDirectory("rustdesk-java-file-windows-reserved");
        RemoteFileTransferReceiver receiver = new RemoteFileTransferReceiver(targetDirectory);

        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.fileStart("bad:name.txt", 1)),
                "windows reserved character file name");
        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.fileStart("CON.txt", 1)),
                "windows reserved device file name");
    }

    private static void rejectsFileNamesWithTrailingSpaceOrDot() throws IOException {
        Path targetDirectory = Files.createTempDirectory("rustdesk-java-file-trailing");
        RemoteFileTransferReceiver receiver = new RemoteFileTransferReceiver(targetDirectory);

        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.fileStart("bad.txt ", 1)),
                "trailing space file name");
        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.fileStart("bad.txt.", 1)),
                "trailing dot file name");
    }

    private static void senderRejectsFileNameControlCharacters() throws IOException {
        Path directory = Files.createTempDirectory("rustdesk-java-file-send-control-char");
        Path file = directory.resolve("bad\nname.txt");
        Files.writeString(file, "bad");
        RemoteFileTransferSender sender = new RemoteFileTransferSender(
                new RemoteDesktopChannel(new RecordingHandle()),
                5);

        TestSupport.assertThrows(
                IOException.class,
                () -> sender.send(file),
                "sender control character file name");
    }

    private static void senderRejectsWindowsReservedFileNames() throws IOException {
        Path directory = Files.createTempDirectory("rustdesk-java-file-send-windows-reserved");
        Path file = directory.resolve("bad:name.txt");
        Files.writeString(file, "bad");
        RemoteFileTransferSender sender = new RemoteFileTransferSender(
                new RemoteDesktopChannel(new RecordingHandle()),
                5);

        TestSupport.assertThrows(
                IOException.class,
                () -> sender.send(file),
                "sender windows reserved character file name");
    }

    private static void rejectsExistingTargetFileWithoutOverwriting() throws IOException {
        Path targetDirectory = Files.createTempDirectory("rustdesk-java-file-existing");
        Path existing = targetDirectory.resolve("received.txt");
        Files.writeString(existing, "keep me");
        RemoteFileTransferReceiver receiver = new RemoteFileTransferReceiver(targetDirectory);

        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.fileStart("received.txt", 7)),
                "existing target file");
        TestSupport.assertEquals("keep me", Files.readString(existing), "existing target file content");
    }

    private static void incompleteTransferDoesNotExposeFinalFile() throws IOException {
        Path targetDirectory = Files.createTempDirectory("rustdesk-java-file-partial");
        RemoteFileTransferReceiver receiver = new RemoteFileTransferReceiver(targetDirectory);

        receiver.handle(RemoteDesktopMessage.fileStart("partial.txt", 12));
        receiver.handle(RemoteDesktopMessage.fileChunk("hello ".getBytes(java.nio.charset.StandardCharsets.UTF_8)));

        TestSupport.assertFalse(Files.exists(targetDirectory.resolve("partial.txt")), "partial final file is hidden");
        receiver.close();
        TestSupport.assertEquals(0L, Files.list(targetDirectory).count(), "partial transfer is cleaned up");
    }

    private static void invalidStartMetadataAbortsAndCleansTransfer() throws IOException {
        Path targetDirectory = Files.createTempDirectory("rustdesk-java-file-invalid-start");
        RemoteFileTransferReceiver receiver = new RemoteFileTransferReceiver(targetDirectory);
        RemoteDesktopMessage invalidStart = new RemoteDesktopMessage(
                RemoteDesktopMessageType.FILE_START,
                0,
                0,
                "text/plain; charset=utf-8",
                "name-base64=YmFkLnR4dA==\nsize=not-a-number\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));

        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(invalidStart),
                "invalid start metadata");
        TestSupport.assertEquals(0L, Files.list(targetDirectory).count(), "invalid start temp file is cleaned up");

        receiveNextFile(receiver, targetDirectory);
    }

    private static void oversizedChunkAbortsAndCleansTransfer() throws IOException {
        Path targetDirectory = Files.createTempDirectory("rustdesk-java-file-oversized-chunk");
        RemoteFileTransferReceiver receiver = new RemoteFileTransferReceiver(targetDirectory);

        receiver.handle(RemoteDesktopMessage.fileStart("bad.txt", 3));
        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.fileChunk("toolong".getBytes(java.nio.charset.StandardCharsets.UTF_8))),
                "oversized file chunk");
        TestSupport.assertFalse(Files.exists(targetDirectory.resolve("bad.txt")), "oversized chunk final file is hidden");
        TestSupport.assertEquals(0L, Files.list(targetDirectory).count(), "oversized chunk temp file is cleaned up");

        receiveNextFile(receiver, targetDirectory);
    }

    private static void mismatchedEndFileNameAbortsAndCleansTransfer() throws IOException {
        Path targetDirectory = Files.createTempDirectory("rustdesk-java-file-end-name");
        RemoteFileTransferReceiver receiver = new RemoteFileTransferReceiver(targetDirectory);

        receiver.handle(RemoteDesktopMessage.fileStart("bad.txt", 3));
        receiver.handle(RemoteDesktopMessage.fileChunk("bad".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.fileEnd("other.txt")),
                "mismatched end file name");
        TestSupport.assertFalse(Files.exists(targetDirectory.resolve("bad.txt")), "mismatched end final file is hidden");
        TestSupport.assertEquals(0L, Files.list(targetDirectory).count(), "mismatched end temp file is cleaned up");

        receiveNextFile(receiver, targetDirectory);
    }

    private static void shortTransferEndAbortsAndCleansTransfer() throws IOException {
        Path targetDirectory = Files.createTempDirectory("rustdesk-java-file-end-short");
        RemoteFileTransferReceiver receiver = new RemoteFileTransferReceiver(targetDirectory);

        receiver.handle(RemoteDesktopMessage.fileStart("bad.txt", 4));
        receiver.handle(RemoteDesktopMessage.fileChunk("bad".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.fileEnd("bad.txt")),
                "short file transfer end");
        TestSupport.assertFalse(Files.exists(targetDirectory.resolve("bad.txt")), "short end final file is hidden");
        TestSupport.assertEquals(0L, Files.list(targetDirectory).count(), "short end temp file is cleaned up");

        receiveNextFile(receiver, targetDirectory);
    }

    private static void receiveNextFile(RemoteFileTransferReceiver receiver, Path targetDirectory) throws IOException {
        receiver.handle(RemoteDesktopMessage.fileStart("next.txt", 4));
        receiver.handle(RemoteDesktopMessage.fileChunk("next".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        receiver.handle(RemoteDesktopMessage.fileEnd("next.txt"));
        TestSupport.assertEquals("next", Files.readString(targetDirectory.resolve("next.txt")), "receiver accepts next transfer");
    }

    private static final class RecordingHandle implements RemoteSessionHandle {
        private final Queue<byte[]> incoming = new ArrayDeque<>();
        private final List<byte[]> sentFrames = new ArrayList<>();
        private boolean alive = true;

        @Override
        public boolean isAlive() {
            return alive;
        }

        @Override
        public void close() {
            alive = false;
        }

        @Override
        public void sendFrame(byte[] payload) {
            sentFrames.add(payload.clone());
        }

        @Override
        public byte[] readFrame() throws IOException {
            byte[] frame = incoming.poll();
            if (frame == null) {
                throw new IOException("no incoming frame");
            }
            return frame;
        }
    }
}
