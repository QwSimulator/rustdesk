package com.rustdesk.rewrite.filetransfer;

import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

public final class RemoteFileTransferReceiver implements AutoCloseable {
    private final Path targetDirectory;
    private OutputStream output;
    private Path currentTarget;
    private Path currentTemporaryFile;
    private String currentFileName;
    private long expectedSize;
    private long receivedSize;

    public RemoteFileTransferReceiver(Path targetDirectory) throws IOException {
        if (targetDirectory == null) {
            throw new IllegalArgumentException("targetDirectory is required");
        }
        Files.createDirectories(targetDirectory);
        this.targetDirectory = targetDirectory.toAbsolutePath().normalize();
    }

    public void handle(RemoteDesktopMessage message) throws IOException {
        if (message == null) {
            throw new IllegalArgumentException("message is required");
        }
        if (message.type() == RemoteDesktopMessageType.FILE_START) {
            start(message);
        } else if (message.type() == RemoteDesktopMessageType.FILE_CHUNK) {
            chunk(message);
        } else if (message.type() == RemoteDesktopMessageType.FILE_END) {
            end(message);
        } else {
            throw new IOException("remote desktop message is not a file transfer message");
        }
    }

    private void start(RemoteDesktopMessage message) throws IOException {
        if (output != null) {
            throw new IOException("file transfer is already active");
        }
        String fileName = safeFileName(message.fileName());
        long fileSize = message.fileSize();
        Path target = targetDirectory.resolve(fileName).normalize();
        if (!target.startsWith(targetDirectory)) {
            throw new IOException("unsafe file transfer target");
        }
        if (Files.exists(target)) {
            throw new IOException("file transfer target already exists");
        }
        Path temporaryFile = Files.createTempFile(targetDirectory, "." + fileName + ".", ".part");
        output = Files.newOutputStream(
                temporaryFile,
                StandardOpenOption.WRITE);
        currentTarget = target;
        currentTemporaryFile = temporaryFile;
        currentFileName = fileName;
        expectedSize = fileSize;
        receivedSize = 0;
    }

    private void chunk(RemoteDesktopMessage message) throws IOException {
        if (output == null) {
            throw new IOException("file transfer has not started");
        }
        byte[] payload = message.payload();
        if (receivedSize + payload.length > expectedSize) {
            closeCurrentFile();
            throw new IOException("file transfer received more bytes than expected");
        }
        output.write(payload);
        receivedSize += payload.length;
    }

    private void end(RemoteDesktopMessage message) throws IOException {
        if (output == null) {
            throw new IOException("file transfer has not started");
        }
        String fileName = message.fileName();
        if (!currentFileName.equals(fileName)) {
            closeCurrentFile();
            throw new IOException("file transfer end file name does not match");
        }
        if (receivedSize != expectedSize) {
            closeCurrentFile();
            throw new IOException("file transfer received byte count does not match");
        }
        output.close();
        output = null;
        try {
            moveCompletedFile();
        } finally {
            deleteTemporaryFile();
            clearCurrentTransfer();
        }
    }

    @Override
    public void close() throws IOException {
        closeCurrentFile();
    }

    private void closeCurrentFile() throws IOException {
        if (output != null) {
            output.close();
            output = null;
        }
        deleteTemporaryFile();
        clearCurrentTransfer();
    }

    private void deleteTemporaryFile() throws IOException {
        if (currentTemporaryFile != null) {
            Files.deleteIfExists(currentTemporaryFile);
        }
    }

    private void moveCompletedFile() throws IOException {
        try {
            Files.move(currentTemporaryFile, currentTarget, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException error) {
            Files.move(currentTemporaryFile, currentTarget);
        }
    }

    private void clearCurrentTransfer() {
        currentTarget = null;
        currentTemporaryFile = null;
        currentFileName = null;
        expectedSize = 0;
        receivedSize = 0;
    }

    private static String safeFileName(String fileName) throws IOException {
        FileTransferFileNames.requireSafe(fileName, "file transfer");
        return fileName;
    }
}
