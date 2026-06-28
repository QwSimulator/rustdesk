package com.rustdesk.rewrite.workspace;

import com.rustdesk.rewrite.net.DirectAddress;

public record WorkspaceProfile(String id, String name, DirectAddress address, String accessToken) {
    public WorkspaceProfile(String id, String name, DirectAddress address) {
        this(id, name, address, "");
    }

    public WorkspaceProfile {
        id = requireText(id, "id");
        name = requireText(name, "name");
        if (address == null) {
            throw new IllegalArgumentException("address is required");
        }
        accessToken = optionalLineValue(accessToken, "accessToken");
    }

    public static WorkspaceProfile direct(String id, String name, String address) {
        return new WorkspaceProfile(id, name, DirectAddress.parse(address));
    }

    public static WorkspaceProfile direct(String id, String name, String address, String accessToken) {
        return new WorkspaceProfile(id, name, DirectAddress.parse(address), accessToken);
    }

    public String connectionTarget() {
        return address.endpoint();
    }

    private static String requireText(String value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        String trimmed = value.trim();
        if (trimmed.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        if (containsLineBreak(trimmed)) {
            throw new IllegalArgumentException(field + " must not contain line breaks");
        }
        return trimmed;
    }

    private static String optionalLineValue(String value, String field) {
        String trimmed = value == null ? "" : value.trim();
        if (containsLineBreak(trimmed)) {
            throw new IllegalArgumentException(field + " must not contain line breaks");
        }
        return trimmed;
    }

    private static boolean containsLineBreak(String value) {
        return value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
    }
}
