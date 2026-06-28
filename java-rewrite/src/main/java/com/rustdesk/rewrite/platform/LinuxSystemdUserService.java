package com.rustdesk.rewrite.platform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class LinuxSystemdUserService {
    private final Path userServiceDirectory;

    public LinuxSystemdUserService(Path userServiceDirectory) {
        if (userServiceDirectory == null) {
            throw new IllegalArgumentException("userServiceDirectory is required");
        }
        this.userServiceDirectory = userServiceDirectory;
    }

    public static Path defaultUserServiceDirectory() {
        return Path.of(System.getProperty("user.home"), ".config", "systemd", "user");
    }

    public Path install(LinuxSystemdUserServiceConfig config) throws IOException {
        if (config == null) {
            throw new IllegalArgumentException("config is required");
        }
        Files.createDirectories(userServiceDirectory);
        Path unit = unitPath(config.serviceName());
        Path temp = Files.createTempFile(userServiceDirectory, config.serviceName() + "-", ".tmp");
        try {
            Files.writeString(temp, unitContent(config), StandardCharsets.UTF_8);
            moveReplacing(temp, unit);
        } finally {
            Files.deleteIfExists(temp);
        }
        return unit;
    }

    public void uninstall(String serviceName) throws IOException {
        Files.deleteIfExists(unitPath(requireServiceName(serviceName)));
    }

    public boolean isInstalled(String serviceName) {
        return Files.exists(unitPath(requireServiceName(serviceName)));
    }

    private Path unitPath(String serviceName) {
        return userServiceDirectory.resolve(serviceName + ".service");
    }

    private static String unitContent(LinuxSystemdUserServiceConfig config) {
        StringBuilder builder = new StringBuilder();
        builder.append("[Unit]\n");
        builder.append("Description=RustDesk Java Rewrite host service\n");
        builder.append("After=graphical-session.target\n\n");
        builder.append("[Service]\n");
        builder.append("Type=simple\n");
        builder.append("ExecStart=");
        boolean first = true;
        for (String argument : config.execStartArguments()) {
            if (!first) {
                builder.append(' ');
            }
            builder.append(quote(argument));
            first = false;
        }
        builder.append('\n');
        builder.append("Restart=on-failure\n\n");
        builder.append("[Install]\n");
        builder.append("WantedBy=default.target\n");
        return builder.toString();
    }

    private static String quote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException error) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String requireServiceName(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("serviceName is required");
        }
        String trimmed = value.trim();
        if (trimmed.endsWith(".service")) {
            trimmed = trimmed.substring(0, trimmed.length() - ".service".length());
        }
        if (trimmed.indexOf('/') >= 0 || trimmed.indexOf(':') >= 0) {
            throw new IllegalArgumentException("serviceName must not contain path separators");
        }
        return trimmed;
    }
}
