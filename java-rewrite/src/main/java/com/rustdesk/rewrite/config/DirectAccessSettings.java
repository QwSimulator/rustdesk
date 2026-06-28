package com.rustdesk.rewrite.config;

import java.util.ArrayList;
import java.util.List;

public record DirectAccessSettings(boolean enabled, int port, String accessToken, List<String> allowedProfileIds) {
    public static final int DEFAULT_PORT = 21118;

    public DirectAccessSettings(boolean enabled, int port) {
        this(enabled, port, "");
    }

    public DirectAccessSettings(boolean enabled, int port, String accessToken) {
        this(enabled, port, accessToken, List.of());
    }

    public DirectAccessSettings {
        if (port < 1 || port > 65535) {
            port = DEFAULT_PORT;
        }
        accessToken = accessToken == null ? "" : accessToken.trim();
        if (accessToken.indexOf('\n') >= 0 || accessToken.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("accessToken must not contain line breaks");
        }
        allowedProfileIds = normalizeAllowedProfileIds(allowedProfileIds);
    }

    private static List<String> normalizeAllowedProfileIds(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        List<String> normalized = new ArrayList<>();
        for (String value : values) {
            if (value == null || value.isBlank()) {
                continue;
            }
            String profileId = value.trim();
            if (profileId.indexOf('\n') >= 0 || profileId.indexOf('\r') >= 0) {
                throw new IllegalArgumentException("allowedProfileIds must not contain line breaks");
            }
            if (profileId.indexOf(',') >= 0) {
                throw new IllegalArgumentException("allowedProfileIds must not contain commas");
            }
            if (!normalized.contains(profileId)) {
                normalized.add(profileId);
            }
        }
        return List.copyOf(normalized);
    }
}
