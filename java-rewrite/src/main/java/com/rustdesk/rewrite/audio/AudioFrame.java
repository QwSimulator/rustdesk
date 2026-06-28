package com.rustdesk.rewrite.audio;

public record AudioFrame(String encoding, byte[] payload) {
    public AudioFrame {
        if (encoding == null || encoding.isBlank()) {
            throw new IllegalArgumentException("encoding is required");
        }
        if (payload == null) {
            throw new IllegalArgumentException("payload is required");
        }
        payload = payload.clone();
    }

    @Override
    public byte[] payload() {
        return payload.clone();
    }
}
