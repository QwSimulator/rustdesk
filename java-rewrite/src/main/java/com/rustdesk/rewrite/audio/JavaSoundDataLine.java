package com.rustdesk.rewrite.audio;

import javax.sound.sampled.DataLine;
import javax.sound.sampled.TargetDataLine;
import javax.sound.sampled.SourceDataLine;

final class JavaSoundDataLine implements AudioDataLine {
    private final DataLine line;

    private JavaSoundDataLine(DataLine line) {
        if (line == null) {
            throw new IllegalArgumentException("line is required");
        }
        this.line = line;
    }

    static JavaSoundDataLine target(TargetDataLine line) {
        return new JavaSoundDataLine(line);
    }

    static JavaSoundDataLine source(SourceDataLine line) {
        return new JavaSoundDataLine(line);
    }

    @Override
    public void start() {
        line.start();
    }

    @Override
    public int read(byte[] buffer, int offset, int length) {
        if (line instanceof TargetDataLine targetLine) {
            return targetLine.read(buffer, offset, length);
        }
        throw new IllegalStateException("audio line is not readable");
    }

    @Override
    public int write(byte[] buffer, int offset, int length) {
        if (line instanceof SourceDataLine sourceLine) {
            return sourceLine.write(buffer, offset, length);
        }
        throw new IllegalStateException("audio line is not writable");
    }

    @Override
    public void close() {
        line.stop();
        line.flush();
        line.close();
    }
}
