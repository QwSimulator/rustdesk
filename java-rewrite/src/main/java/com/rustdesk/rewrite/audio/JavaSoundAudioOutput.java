package com.rustdesk.rewrite.audio;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;

public final class JavaSoundAudioOutput implements AudioOutput, AutoCloseable {
    private final AudioDataLine line;
    private final String encoding;
    private final int frameSizeBytes;
    private boolean started;

    public JavaSoundAudioOutput(AudioDataLine line, AudioFormat format) {
        if (line == null) {
            throw new IllegalArgumentException("line is required");
        }
        this.line = line;
        this.encoding = JavaSoundAudioFormat.encoding(format);
        this.frameSizeBytes = format.getFrameSize();
        if (frameSizeBytes < 1) {
            throw new IllegalArgumentException("format frame size must be positive");
        }
    }

    @Override
    public void play(AudioFrame frame) throws IOException {
        if (frame == null) {
            throw new IllegalArgumentException("frame is required");
        }
        if (!encoding.equals(frame.encoding())) {
            throw new IOException("audio frame encoding does not match output format");
        }
        byte[] payload = frame.payload();
        if (payload.length % frameSizeBytes != 0) {
            throw new IOException("audio frame payload is not aligned to output format");
        }
        if (!started) {
            line.start();
            started = true;
        }
        int written = line.write(payload, 0, payload.length);
        if (written != payload.length) {
            throw new IOException("audio output did not write full frame");
        }
    }

    @Override
    public void close() {
        line.close();
    }
}
