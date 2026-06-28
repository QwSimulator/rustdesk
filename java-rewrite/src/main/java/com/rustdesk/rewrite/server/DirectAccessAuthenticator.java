package com.rustdesk.rewrite.server;

import com.rustdesk.rewrite.protocol.DirectSessionClientHello;
import com.rustdesk.rewrite.protocol.DirectSessionHandshake;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

public final class DirectAccessAuthenticator {
    private static final int MAX_ACCEPTED_PROOFS = 1_024;

    private final String expectedAccessToken;
    private final Map<String, Boolean> acceptedProofs = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
            return size() > MAX_ACCEPTED_PROOFS;
        }
    };

    public DirectAccessAuthenticator(String expectedAccessToken) {
        this.expectedAccessToken = normalize(expectedAccessToken);
    }

    public boolean isAuthorized(byte[] clientHello) throws IOException {
        return isAuthorized(DirectSessionHandshake.parseClientHello(clientHello));
    }

    public boolean isAuthorized(DirectSessionClientHello hello) {
        if (expectedAccessToken.isBlank()) {
            return hello.accessTokenNonce().isBlank() && hello.accessTokenProof().isBlank();
        }
        if (!hello.accessTokenProof().isBlank() && !hello.accessTokenNonce().isBlank()) {
            String expectedProof = DirectSessionHandshake.accessTokenProof(
                    expectedAccessToken,
                    hello.profileId(),
                    hello.profileName(),
                    hello.target(),
                    hello.accessTokenNonce());
            boolean proofMatches = MessageDigest.isEqual(
                    expectedProof.getBytes(StandardCharsets.UTF_8),
                    hello.accessTokenProof().getBytes(StandardCharsets.UTF_8));
            return proofMatches && rememberAcceptedProof(hello);
        }
        return false;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private boolean rememberAcceptedProof(DirectSessionClientHello hello) {
        String key = hello.accessTokenNonce() + "\n" + hello.accessTokenProof();
        synchronized (acceptedProofs) {
            if (acceptedProofs.containsKey(key)) {
                return false;
            }
            acceptedProofs.put(key, Boolean.TRUE);
            return true;
        }
    }
}
