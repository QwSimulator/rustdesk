package com.rustdesk.rewrite.filetransfer;

import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public final class RemoteFileTransferSender {
    private final RemoteDesktopChannel channel;
    private final int chunkSize;

    public RemoteFileTransferSender(RemoteDesktopChannel channel) {
        this(channel, 64 * 1024);
    }

    public RemoteFileTransferSender(RemoteDesktopChannel channel, int chunkSize) {
        if (channel == null) {
            throw new IllegalArgumentException("channel is required");
        }
        if (chunkSize < 1) {
            throw new IllegalArgumentException("chunkSize must be positive");
        }
        this.channel = channel;
        this.chunkSize = chunkSize;
    }

    public void send(Path file) throws IOException {
        if (file == null) {
            throw new IllegalArgumentException("file is required");
        }
        if (!Files.isRegularFile(file)) {
            throw new IOException("file transfer source is not a regular file");
        }
        String fileName = file.getFileName().toString();
        requireSafeFileName(fileName);
        channel.send(RemoteDesktopMessage.fileStart(fileName, Files.size(file)));
        byte[] buffer = new byte[chunkSize];
        try (InputStream input = Files.newInputStream(file)) {
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (read > 0) {
                    channel.send(RemoteDesktopMessage.fileChunk(Arrays.copyOf(buffer, read)));
                }
            }
        }
        channel.send(RemoteDesktopMessage.fileEnd(fileName));
    }

    private static void requireSafeFileName(String fileName) throws IOException {
        FileTransferFileNames.requireSafe(fileName, "file transfer source");
    }
}
