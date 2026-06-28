package com.rustdesk.rewrite.platform;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public record LinuxSystemdUserServiceConfig(
        String serviceName,
        Path javaExecutable,
        Path appJar,
        Path profileStorePath,
        Path directAccessSettingsPath,
        Path fileDownloadDirectory) {
    public LinuxSystemdUserServiceConfig {
        serviceName = requireServiceName(serviceName);
        javaExecutable = requirePath(javaExecutable, "javaExecutable");
        appJar = requirePath(appJar, "appJar");
        profileStorePath = requirePath(profileStorePath, "profileStorePath");
        directAccessSettingsPath = requirePath(directAccessSettingsPath, "directAccessSettingsPath");
        fileDownloadDirectory = requirePath(fileDownloadDirectory, "fileDownloadDirectory");
    }

    public List<String> execStartArguments() {
        List<String> arguments = new ArrayList<>(List.of(
                javaExecutable.toString(),
                "-jar",
                appJar.toString(),
                "--profile-store=" + profileStorePath,
                "--direct-access-settings=" + directAccessSettingsPath,
                "--file-download-dir=" + fileDownloadDirectory,
                "--host-service"));
        return List.copyOf(arguments);
    }

    private static String requireServiceName(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("serviceName is required");
        }
        String trimmed = value.trim();
        if (trimmed.indexOf('/') >= 0 || trimmed.indexOf(':') >= 0) {
            throw new IllegalArgumentException("serviceName must not contain path separators");
        }
        if (trimmed.endsWith(".service")) {
            return trimmed.substring(0, trimmed.length() - ".service".length());
        }
        return trimmed;
    }

    private static Path requirePath(Path value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }
}
