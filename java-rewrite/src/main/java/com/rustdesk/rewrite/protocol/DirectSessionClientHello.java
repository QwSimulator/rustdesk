package com.rustdesk.rewrite.protocol;

public record DirectSessionClientHello(
        String profileId,
        String profileName,
        String target,
        String accessToken,
        String accessTokenNonce,
        String accessTokenProof) {
    public DirectSessionClientHello(String profileId, String profileName, String target) {
        this(profileId, profileName, target, "");
    }

    public DirectSessionClientHello(String profileId, String profileName, String target, String accessToken) {
        this(profileId, profileName, target, accessToken, "", "");
    }

    public DirectSessionClientHello {
        profileId = requireText(profileId, "profileId");
        profileName = requireText(profileName, "profileName");
        target = requireText(target, "target");
        accessToken = accessToken == null ? "" : accessToken.trim();
        accessTokenNonce = accessTokenNonce == null ? "" : accessTokenNonce.trim();
        accessTokenProof = accessTokenProof == null ? "" : accessTokenProof.trim();
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.trim();
    }
}
