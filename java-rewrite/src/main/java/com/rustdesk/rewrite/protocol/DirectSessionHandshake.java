package com.rustdesk.rewrite.protocol;

import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class DirectSessionHandshake {
    private static final String CLIENT_HELLO_VERSION = "RDJ-DIRECT/1";
    private static final String PEER_HELLO_VERSION = "RDJ-DIRECT-PEER/1";
    private static final byte[] PEER_ACCEPTED = "RDJ-DIRECT-PEER/1\naccepted=true\n".getBytes(StandardCharsets.UTF_8);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Set<String> CLIENT_HELLO_FIELDS = Set.of(
            "profile-id",
            "profile-name",
            "target",
            "access-token-nonce",
            "access-token-proof");
    private static final Set<String> PEER_HELLO_FIELDS = Set.of("accepted", "reason");

    private DirectSessionHandshake() {
    }

    public static byte[] clientHello(WorkspaceProfile profile) {
        return clientHello(profile, "");
    }

    public static byte[] clientHello(WorkspaceProfile profile, String accessToken) {
        if (profile == null) {
            throw new IllegalArgumentException("profile is required");
        }
        String token = accessToken == null ? "" : accessToken.trim();
        String nonce = token.isBlank() ? "" : randomHex(16);
        StringBuilder hello = new StringBuilder()
                .append(CLIENT_HELLO_VERSION).append('\n')
                .append("profile-id=").append(profile.id()).append('\n')
                .append("profile-name=").append(profile.name()).append('\n')
                .append("target=").append(profile.connectionTarget()).append('\n');
        if (!token.isBlank()) {
            hello.append("access-token-nonce=").append(nonce).append('\n')
                    .append("access-token-proof=")
                    .append(accessTokenProof(token, profile.id(), profile.name(), profile.connectionTarget(), nonce))
                    .append('\n');
        }
        return hello.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static DirectSessionClientHello parseClientHello(byte[] frame) throws IOException {
        if (frame == null) {
            throw new IllegalArgumentException("frame is required");
        }
        String text = new String(frame, StandardCharsets.UTF_8);
        String[] lines = text.split("\\n");
        if (lines.length == 0 || !CLIENT_HELLO_VERSION.equals(lines[0])) {
            throw new IOException("direct session client hello version is invalid");
        }

        Map<String, String> values = new LinkedHashMap<>();
        for (int index = 1; index < lines.length; index++) {
            String line = lines[index];
            if (line.isBlank()) {
                continue;
            }
            int separator = line.indexOf('=');
            if (separator <= 0) {
                throw new IOException("direct session client hello field is invalid");
            }
            String key = line.substring(0, separator);
            requireKnownField(key, CLIENT_HELLO_FIELDS, "direct session client hello");
            putUnique(
                    values,
                    key,
                    requireLineValue(line.substring(separator + 1), key, "direct session client hello"),
                    "direct session client hello");
        }
        requireAccessTokenProofPair(values);
        return new DirectSessionClientHello(
                required(values, "profile-id"),
                required(values, "profile-name"),
                required(values, "target"),
                "",
                values.getOrDefault("access-token-nonce", ""),
                values.getOrDefault("access-token-proof", ""));
    }

    public static byte[] peerAccepted() {
        return PEER_ACCEPTED.clone();
    }

    public static byte[] peerRejected(String reason) {
        String safeReason = reason == null || reason.isBlank() ? "rejected" : reason.trim();
        safeReason = safeReason.replace('\n', ' ').replace('\r', ' ');
        return (PEER_HELLO_VERSION + "\naccepted=false\nreason=" + safeReason + "\n").getBytes(StandardCharsets.UTF_8);
    }

    public static void requirePeerAccepted(byte[] frame) throws IOException {
        if (Arrays.equals(PEER_ACCEPTED, frame)) {
            return;
        }
        String reason = peerRejectedReason(frame);
        if (reason.isBlank()) {
            throw new IOException("direct session handshake was rejected");
        }
        throw new IOException("direct session handshake was rejected: " + reason);
    }

    private static String peerRejectedReason(byte[] frame) throws IOException {
        if (frame == null) {
            return "";
        }
        String text = new String(frame, StandardCharsets.UTF_8);
        String[] lines = text.split("\\n");
        if (lines.length == 0 || !PEER_HELLO_VERSION.equals(lines[0])) {
            return "";
        }
        Map<String, String> values = new LinkedHashMap<>();
        for (int index = 1; index < lines.length; index++) {
            String line = lines[index];
            if (line.isBlank()) {
                continue;
            }
            int separator = line.indexOf('=');
            if (separator <= 0) {
                throw new IOException("direct session peer hello field is invalid");
            }
            String key = line.substring(0, separator);
            requireKnownField(key, PEER_HELLO_FIELDS, "direct session peer hello");
            putUnique(
                    values,
                    key,
                    requireLineValue(line.substring(separator + 1), key, "direct session peer hello"),
                    "direct session peer hello");
        }
        if (!"false".equals(values.get("accepted"))) {
            return "";
        }
        return values.getOrDefault("reason", "").trim();
    }

    private static String required(Map<String, String> values, String key) throws IOException {
        String value = values.get(key);
        if (value == null || value.isBlank()) {
            throw new IOException("direct session client hello " + key + " is required");
        }
        return value;
    }

    private static void putUnique(Map<String, String> values, String key, String value, String context)
            throws IOException {
        if (values.containsKey(key)) {
            throw new IOException(context + " field is duplicated: " + key);
        }
        values.put(key, value);
    }

    private static void requireKnownField(String key, Set<String> allowedFields, String context) throws IOException {
        if (!allowedFields.contains(key)) {
            throw new IOException(context + " field is unknown: " + key);
        }
    }

    private static String requireLineValue(String value, String key, String context) throws IOException {
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new IOException(context + " field contains a line break: " + key);
        }
        return value;
    }

    private static void requireAccessTokenProofPair(Map<String, String> values) throws IOException {
        String nonce = values.getOrDefault("access-token-nonce", "");
        String proof = values.getOrDefault("access-token-proof", "");
        boolean hasNonce = !nonce.isBlank();
        boolean hasProof = !proof.isBlank();
        if (hasNonce != hasProof) {
            throw new IOException("direct session client hello access-token nonce and proof are required together");
        }
        if (hasNonce) {
            requireHex(nonce, 32, "access-token-nonce");
            requireHex(proof, 64, "access-token-proof");
        }
    }

    private static void requireHex(String value, int expectedLength, String key) throws IOException {
        if (value.length() != expectedLength) {
            throw new IOException("direct session client hello " + key + " length is invalid");
        }
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            boolean isHex = character >= '0' && character <= '9'
                    || character >= 'a' && character <= 'f'
                    || character >= 'A' && character <= 'F';
            if (!isHex) {
                throw new IOException("direct session client hello " + key + " format is invalid");
            }
        }
    }

    public static String accessTokenProof(
            String accessToken,
            String profileId,
            String profileName,
            String target,
            String nonce) {
        String token = accessToken == null ? "" : accessToken.trim();
        String value = profileId + "\n" + profileName + "\n" + target + "\n" + nonce;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(token.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return toHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("HmacSHA256 is unavailable", error);
        }
    }

    private static String randomHex(int byteCount) {
        byte[] bytes = new byte[byteCount];
        SECURE_RANDOM.nextBytes(bytes);
        return toHex(bytes);
    }

    private static String toHex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            builder.append(Character.forDigit((value >>> 4) & 0x0f, 16));
            builder.append(Character.forDigit(value & 0x0f, 16));
        }
        return builder.toString();
    }
}
