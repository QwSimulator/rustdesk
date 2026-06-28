package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.protocol.DirectSessionClientHello;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;

public final class SecureRemoteSessionHandle implements RemoteSessionHandle {
    private static final byte[] MAGIC = "RDJ-ENC/1".getBytes(StandardCharsets.UTF_8);
    private static final int NONCE_LENGTH = 12;
    private static final int GCM_TAG_BITS = 128;

    private final RemoteSessionHandle delegate;
    private final SecretKeySpec key;
    private final SecureRandom secureRandom = new SecureRandom();

    private SecureRemoteSessionHandle(RemoteSessionHandle delegate, SecretKeySpec key) {
        this.delegate = delegate;
        this.key = key;
    }

    public static RemoteSessionHandle wrap(RemoteSessionHandle delegate, String accessToken) {
        if (delegate == null) {
            throw new IllegalArgumentException("delegate is required");
        }
        String token = accessToken == null ? "" : accessToken.trim();
        if (token.isBlank()) {
            return delegate;
        }
        return new SecureRemoteSessionHandle(delegate, keyFrom(token));
    }

    public static RemoteSessionHandle wrap(
            RemoteSessionHandle delegate,
            String accessToken,
            DirectSessionClientHello clientHello) {
        if (delegate == null) {
            throw new IllegalArgumentException("delegate is required");
        }
        if (clientHello == null) {
            throw new IllegalArgumentException("clientHello is required");
        }
        String token = accessToken == null ? "" : accessToken.trim();
        if (token.isBlank()) {
            return delegate;
        }
        return new SecureRemoteSessionHandle(delegate, keyFrom(token, clientHello));
    }

    @Override
    public boolean isAlive() {
        return delegate.isAlive();
    }

    @Override
    public void close() {
        delegate.close();
    }

    @Override
    public void sendFrame(byte[] payload) throws IOException {
        if (payload == null) {
            throw new IllegalArgumentException("payload is required");
        }
        delegate.sendFrame(encrypt(payload));
    }

    @Override
    public byte[] readFrame() throws IOException {
        return decrypt(delegate.readFrame());
    }

    private byte[] encrypt(byte[] payload) throws IOException {
        byte[] nonce = new byte[NONCE_LENGTH];
        secureRandom.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, nonce));
            cipher.updateAAD(MAGIC);
            byte[] cipherText = cipher.doFinal(payload);
            ByteArrayOutputStream output = new ByteArrayOutputStream(MAGIC.length + nonce.length + cipherText.length);
            output.write(MAGIC);
            output.write(nonce);
            output.write(cipherText);
            return output.toByteArray();
        } catch (GeneralSecurityException error) {
            throw new IOException("Failed to encrypt remote session frame", error);
        }
    }

    private byte[] decrypt(byte[] frame) throws IOException {
        if (frame == null || frame.length <= MAGIC.length + NONCE_LENGTH) {
            throw new IOException("encrypted remote session frame is too short");
        }
        byte[] magic = Arrays.copyOfRange(frame, 0, MAGIC.length);
        if (!Arrays.equals(MAGIC, magic)) {
            throw new IOException("encrypted remote session frame header is invalid");
        }
        byte[] nonce = Arrays.copyOfRange(frame, MAGIC.length, MAGIC.length + NONCE_LENGTH);
        byte[] cipherText = Arrays.copyOfRange(frame, MAGIC.length + NONCE_LENGTH, frame.length);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, nonce));
            cipher.updateAAD(MAGIC);
            return cipher.doFinal(cipherText);
        } catch (AEADBadTagException error) {
            throw new IOException("Encrypted remote session frame authentication failed", error);
        } catch (GeneralSecurityException error) {
            throw new IOException("Failed to decrypt remote session frame", error);
        }
    }

    private static SecretKeySpec keyFrom(String accessToken) {
        return keyFrom(accessToken, "");
    }

    private static SecretKeySpec keyFrom(String accessToken, DirectSessionClientHello clientHello) {
        return keyFrom(accessToken, sessionContext(clientHello));
    }

    private static SecretKeySpec keyFrom(String accessToken, String sessionContext) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(accessToken.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) '\n');
            digest.update(sessionContext.getBytes(StandardCharsets.UTF_8));
            byte[] key = digest.digest();
            return new SecretKeySpec(key, "AES");
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 digest is unavailable", error);
        }
    }

    private static String sessionContext(DirectSessionClientHello clientHello) {
        return clientHello.profileId()
                + "\n"
                + clientHello.profileName()
                + "\n"
                + clientHello.target()
                + "\n"
                + clientHello.accessTokenNonce()
                + "\n"
                + clientHello.accessTokenProof();
    }
}
