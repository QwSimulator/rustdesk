package com.rustdesk.rewrite.audio;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.util.Arrays;

public final class JavaSoundAudioInput implements AudioInput, AutoCloseable {
    private final AudioDataLine line;
    private final String encoding;
    private final int frameSizeBytes;
    private boolean started;

    public JavaSoundAudioInput(AudioDataLine line, AudioFormat format, int frameSizeBytes) {
        if (line == null) {
            throw new IllegalArgumentException("line is required");
        }
        if (frameSizeBytes < 1) {
            throw new IllegalArgumentException("frameSizeBytes must be positive");
        }
        this.line = line;
        this.encoding = JavaSoundAudioFormat.encoding(format);
        this.frameSizeBytes = frameSizeBytes;
    }

    @Override
    public AudioFrame capture() throws IOException {
        if (!started) {
            line.start();
            started = true;
        }
        byte[] buffer = new byte[frameSizeBytes];
        int read = line.read(buffer, 0, buffer.length);
        if (read <= 0) {
            return null;
        }
        return new AudioFrame(encoding, Arrays.copyOf(buffer, read));
    }

    @Override
    public void close() {
        line.close();
    }
}
