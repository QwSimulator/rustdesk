package com.rustdesk.rewrite.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

public final class JavaSoundAudioDevices {
    private static final int DEFAULT_FRAME_SIZE_BYTES = 3_840;

    private JavaSoundAudioDevices() {
    }

    public static JavaSoundAudioInput defaultInput() throws LineUnavailableException {
        AudioFormat format = JavaSoundAudioFormat.defaultPcmFormat();
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, format);
        TargetDataLine line = (TargetDataLine) AudioSystem.getLine(info);
        line.open(format);
        return new JavaSoundAudioInput(JavaSoundDataLine.target(line), format, DEFAULT_FRAME_SIZE_BYTES);
    }

    public static JavaSoundAudioOutput defaultOutput() throws LineUnavailableException {
        AudioFormat format = JavaSoundAudioFormat.defaultPcmFormat();
        DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
        SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info);
        line.open(format);
        return new JavaSoundAudioOutput(JavaSoundDataLine.source(line), format);
    }
}
