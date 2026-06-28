package com.rustdesk.rewrite.platform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class MacLaunchAgentAutostart {
    private final Path launchAgentsDirectory;

    public MacLaunchAgentAutostart(Path launchAgentsDirectory) {
        if (launchAgentsDirectory == null) {
            throw new IllegalArgumentException("launchAgentsDirectory is required");
        }
        this.launchAgentsDirectory = launchAgentsDirectory;
    }

    public static Path defaultLaunchAgentsDirectory() {
        return Path.of(System.getProperty("user.home"), "Library", "LaunchAgents");
    }

    public Path install(MacLaunchAgentConfig config) throws IOException {
        if (config == null) {
            throw new IllegalArgumentException("config is required");
        }
        Files.createDirectories(launchAgentsDirectory);
        Path plist = plistPath(config.label());
        Path temp = Files.createTempFile(launchAgentsDirectory, config.label() + "-", ".tmp");
        try {
            Files.writeString(temp, plistContent(config), StandardCharsets.UTF_8);
            moveReplacing(temp, plist);
        } finally {
            Files.deleteIfExists(temp);
        }
        return plist;
    }

    public void uninstall(String label) throws IOException {
        Files.deleteIfExists(plistPath(requireLabel(label)));
    }

    public boolean isInstalled(String label) {
        return Files.exists(plistPath(requireLabel(label)));
    }

    private Path plistPath(String label) {
        return launchAgentsDirectory.resolve(label + ".plist");
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException error) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String plistContent(MacLaunchAgentConfig config) {
        StringBuilder builder = new StringBuilder();
        builder.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        builder.append("<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" ");
        builder.append("\"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n");
        builder.append("<plist version=\"1.0\">\n");
        builder.append("<dict>\n");
        builder.append("  <key>Label</key>\n");
        builder.append("  <string>").append(escape(config.label())).append("</string>\n");
        builder.append("  <key>ProgramArguments</key>\n");
        builder.append("  <array>\n");
        for (String argument : config.programArguments()) {
            builder.append("    <string>").append(escape(argument)).append("</string>\n");
        }
        builder.append("  </array>\n");
        builder.append("  <key>RunAtLoad</key>\n");
        builder.append("  <true/>\n");
        builder.append("  <key>KeepAlive</key>\n");
        builder.append("  <false/>\n");
        builder.append("</dict>\n");
        builder.append("</plist>\n");
        return builder.toString();
    }

    private static String escape(String value) {
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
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
}
