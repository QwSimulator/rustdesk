package com.rustdesk.rewrite.audio;

import javax.sound.sampled.AudioFormat;

public final class JavaSoundAudioFormat {
    private static final float DEFAULT_SAMPLE_RATE = 48_000.0f;
    private static final int DEFAULT_SAMPLE_SIZE_BITS = 16;
    private static final int DEFAULT_CHANNELS = 2;

    private JavaSoundAudioFormat() {
    }

    public static AudioFormat defaultPcmFormat() {
        return new AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                DEFAULT_SAMPLE_RATE,
                DEFAULT_SAMPLE_SIZE_BITS,
                DEFAULT_CHANNELS,
                DEFAULT_CHANNELS * (DEFAULT_SAMPLE_SIZE_BITS / 8),
                DEFAULT_SAMPLE_RATE,
                false);
    }

    public static String encoding(AudioFormat format) {
        if (format == null) {
            throw new IllegalArgumentException("format is required");
        }
        if (!AudioFormat.Encoding.PCM_SIGNED.equals(format.getEncoding())
                || format.getSampleSizeInBits() != 16
                || format.isBigEndian()) {
            throw new IllegalArgumentException("only little-endian signed 16-bit PCM is supported");
        }
        return "pcm-s16le; sample-rate=" + (int) format.getSampleRate()
                + "; channels=" + format.getChannels();
    }
}
