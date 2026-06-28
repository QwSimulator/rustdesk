package com.rustdesk.rewrite.platform;

import java.nio.file.Path;
import java.util.List;

public record MacLaunchAgentConfig(
        String label,
        Path javaExecutable,
        Path appJar,
        Path profileStorePath,
        Path directAccessSettingsPath,
        Path fileDownloadDirectory,
        boolean hostService) {
    public MacLaunchAgentConfig(
            String label,
            Path javaExecutable,
            Path appJar,
            Path profileStorePath,
            Path directAccessSettingsPath,
            Path fileDownloadDirectory) {
        this(label, javaExecutable, appJar, profileStorePath, directAccessSettingsPath, fileDownloadDirectory, false);
    }

    public MacLaunchAgentConfig {
        label = requireLabel(label);
        javaExecutable = requirePath(javaExecutable, "javaExecutable");
        appJar = requirePath(appJar, "appJar");
        profileStorePath = requirePath(profileStorePath, "profileStorePath");
        directAccessSettingsPath = requirePath(directAccessSettingsPath, "directAccessSettingsPath");
        fileDownloadDirectory = requirePath(fileDownloadDirectory, "fileDownloadDirectory");
    }

    public List<String> programArguments() {
        List<String> arguments = new java.util.ArrayList<>(List.of(
                javaExecutable.toString(),
                "-jar",
                appJar.toString(),
                "--profile-store=" + profileStorePath,
                "--direct-access-settings=" + directAccessSettingsPath,
                "--file-download-dir=" + fileDownloadDirectory));
        if (hostService) {
            arguments.add("--host-service");
        }
        return List.copyOf(arguments);
    }

    private static String requireLabel(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("label is required");
        }
        String trimmed = value.trim();
        if (trimmed.indexOf('/') >= 0 || trimmed.indexOf(':') >= 0) {
            throw new IllegalArgumentException("label must not contain path separators");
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
