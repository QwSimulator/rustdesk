package com.rustdesk.rewrite.workspace;

import com.rustdesk.rewrite.storage.AtomicPropertiesStore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public final class FileWorkspaceProfileRepository implements WorkspaceProfileRepository {
    private static final String COUNT_KEY = "profiles.count";

    private final Path storePath;
    private final List<WorkspaceProfile> defaultProfiles;

    public FileWorkspaceProfileRepository(Path storePath, List<WorkspaceProfile> defaultProfiles) {
        if (storePath == null) {
            throw new IllegalArgumentException("storePath is required");
        }
        if (defaultProfiles == null) {
            throw new IllegalArgumentException("defaultProfiles is required");
        }
        this.storePath = storePath;
        this.defaultProfiles = List.copyOf(defaultProfiles);
    }

    @Override
    public List<WorkspaceProfile> load() throws IOException {
        if (!Files.exists(storePath)) {
            return defaultProfiles;
        }

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(storePath)) {
            properties.load(input);
        }

        int count = parseCount(properties.getProperty(COUNT_KEY));
        List<WorkspaceProfile> profiles = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            String prefix = "profiles." + index + ".";
            profiles.add(WorkspaceProfile.direct(
                    required(properties, prefix + "id"),
                    required(properties, prefix + "name"),
                    required(properties, prefix + "target"),
                    properties.getProperty(prefix + "access-token", "")));
        }
        List<WorkspaceProfile> loadedProfiles = List.copyOf(profiles);
        WorkspaceProfiles.requireUniqueIds(loadedProfiles);
        return loadedProfiles;
    }

    @Override
    public void save(List<WorkspaceProfile> profiles) throws IOException {
        if (profiles == null) {
            throw new IllegalArgumentException("profiles is required");
        }
        WorkspaceProfiles.requireUniqueIds(profiles);

        Properties properties = new Properties();
        properties.setProperty(COUNT_KEY, Integer.toString(profiles.size()));
        for (int index = 0; index < profiles.size(); index++) {
            WorkspaceProfile profile = profiles.get(index);
            String prefix = "profiles." + index + ".";
            properties.setProperty(prefix + "id", profile.id());
            properties.setProperty(prefix + "name", profile.name());
            properties.setProperty(prefix + "target", profile.connectionTarget());
            properties.setProperty(prefix + "access-token", profile.accessToken());
        }

        AtomicPropertiesStore.save(storePath, properties, "RustDesk Java workspace profiles");
    }

    private static int parseCount(String countText) {
        if (countText == null) {
            throw new IllegalArgumentException(COUNT_KEY + " is required");
        }
        try {
            int count = Integer.parseInt(countText);
            if (count < 0) {
                throw new IllegalArgumentException(COUNT_KEY + " must not be negative");
            }
            return count;
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(COUNT_KEY + " must be numeric", error);
        }
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(key + " is required");
        }
        return value;
    }
}
