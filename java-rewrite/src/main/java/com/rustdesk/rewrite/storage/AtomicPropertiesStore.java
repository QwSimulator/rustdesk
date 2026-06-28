package com.rustdesk.rewrite.storage;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

public final class AtomicPropertiesStore {
    private AtomicPropertiesStore() {
    }

    public static void save(Path storePath, Properties properties, String comment) throws IOException {
        if (storePath == null) {
            throw new IllegalArgumentException("storePath is required");
        }
        if (properties == null) {
            throw new IllegalArgumentException("properties is required");
        }

        Path parent = storePath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Path temporaryPath = storePath.resolveSibling(storePath.getFileName() + ".tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temporaryPath)) {
                properties.store(output, comment);
            }
            moveIntoPlace(temporaryPath, storePath);
        } finally {
            Files.deleteIfExists(temporaryPath);
        }
    }

    private static void moveIntoPlace(Path temporaryPath, Path storePath) throws IOException {
        try {
            Files.move(
                    temporaryPath,
                    storePath,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException error) {
            Files.move(temporaryPath, storePath, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
