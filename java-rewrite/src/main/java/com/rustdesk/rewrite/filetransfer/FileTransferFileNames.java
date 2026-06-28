package com.rustdesk.rewrite.filetransfer;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;

final class FileTransferFileNames {
    private static final Set<String> WINDOWS_RESERVED_NAMES = Set.of(
            "CON",
            "PRN",
            "AUX",
            "NUL",
            "COM1",
            "COM2",
            "COM3",
            "COM4",
            "COM5",
            "COM6",
            "COM7",
            "COM8",
            "COM9",
            "LPT1",
            "LPT2",
            "LPT3",
            "LPT4",
            "LPT5",
            "LPT6",
            "LPT7",
            "LPT8",
            "LPT9");

    private FileTransferFileNames() {
    }

    static void requireSafe(String fileName, String messagePrefix) throws IOException {
        if (fileName == null || fileName.isBlank()) {
            throw new IOException(messagePrefix + " file name is required");
        }
        if (fileName.equals(".")
                || fileName.equals("..")
                || fileName.endsWith(" ")
                || fileName.endsWith(".")) {
            throw new IOException(messagePrefix + " file name is unsafe");
        }
        for (int index = 0; index < fileName.length(); index++) {
            char character = fileName.charAt(index);
            if (Character.isISOControl(character)) {
                throw new IOException(messagePrefix + " file name contains a control character");
            }
            if (isWindowsReservedCharacter(character)) {
                throw new IOException(messagePrefix + " file name contains a reserved character");
            }
        }
        if (isWindowsReservedName(fileName)) {
            throw new IOException(messagePrefix + " file name is reserved");
        }
    }

    private static boolean isWindowsReservedCharacter(char character) {
        return switch (character) {
            case '<', '>', ':', '"', '/', '\\', '|', '?', '*' -> true;
            default -> false;
        };
    }

    private static boolean isWindowsReservedName(String fileName) {
        String baseName = fileName;
        int dot = baseName.indexOf('.');
        if (dot >= 0) {
            baseName = baseName.substring(0, dot);
        }
        return WINDOWS_RESERVED_NAMES.contains(baseName.toUpperCase(Locale.ROOT));
    }
}
