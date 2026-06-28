package com.rustdesk.rewrite.config;

import com.rustdesk.rewrite.storage.AtomicPropertiesStore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

public final class FileDirectAccessSettingsRepository implements DirectAccessSettingsRepository {
    public static final String DIRECT_SERVER_KEY = "direct-server";
    public static final String DIRECT_ACCESS_PORT_KEY = "direct-access-port";
    public static final String DIRECT_ACCESS_TOKEN_KEY = "direct-access-token";
    public static final String DIRECT_ACCESS_ALLOWED_PROFILE_IDS_KEY = "direct-access-allowed-profile-ids";

    private final Path storePath;

    public FileDirectAccessSettingsRepository(Path storePath) {
        if (storePath == null) {
            throw new IllegalArgumentException("storePath is required");
        }
        this.storePath = storePath;
    }

    @Override
    public DirectAccessSettings load() throws IOException {
        if (!Files.exists(storePath)) {
            return new DirectAccessSettings(false, DirectAccessSettings.DEFAULT_PORT);
        }

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(storePath)) {
            properties.load(input);
        }
        return new DirectAccessSettings(
                Boolean.parseBoolean(properties.getProperty(DIRECT_SERVER_KEY, "false")),
                parsePort(properties.getProperty(DIRECT_ACCESS_PORT_KEY)),
                properties.getProperty(DIRECT_ACCESS_TOKEN_KEY, ""),
                parseAllowedProfileIds(properties.getProperty(DIRECT_ACCESS_ALLOWED_PROFILE_IDS_KEY, "")));
    }

    @Override
    public void save(DirectAccessSettings settings) throws IOException {
        if (settings == null) {
            throw new IllegalArgumentException("settings is required");
        }

        Properties properties = new Properties();
        properties.setProperty(DIRECT_SERVER_KEY, Boolean.toString(settings.enabled()));
        properties.setProperty(DIRECT_ACCESS_PORT_KEY, Integer.toString(settings.port()));
        properties.setProperty(DIRECT_ACCESS_TOKEN_KEY, settings.accessToken());
        properties.setProperty(
                DIRECT_ACCESS_ALLOWED_PROFILE_IDS_KEY,
                String.join(",", settings.allowedProfileIds()));

        AtomicPropertiesStore.save(storePath, properties, "RustDesk Java direct access settings");
    }

    private static int parsePort(String value) {
        if (value == null || value.isBlank()) {
            return DirectAccessSettings.DEFAULT_PORT;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException error) {
            return DirectAccessSettings.DEFAULT_PORT;
        }
    }

    private static List<String> parseAllowedProfileIds(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(profileId -> !profileId.isBlank())
                .toList();
    }
}
