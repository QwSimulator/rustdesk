package com.rustdesk.rewrite.audio;

import com.rustdesk.rewrite.net.TestSupport;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.util.Arrays;

public final class JavaSoundAudioTest {
    public static void main(String[] args) throws Exception {
        inputCapturesPcmFrameFromLine();
        outputWritesPcmFrameToLine();
        outputRejectsPartialPcmFrame();
        defaultFormatMatchesEncoding();
    }

    private static void inputCapturesPcmFrameFromLine() throws Exception {
        RecordingAudioDataLine line = RecordingAudioDataLine.withReadData(new byte[] {1, 2, 3, 4});
        JavaSoundAudioInput input = new JavaSoundAudioInput(
                line,
                JavaSoundAudioFormat.defaultPcmFormat(),
                4);

        AudioFrame frame = input.capture();

        TestSupport.assertTrue(line.started, "line started");
        TestSupport.assertEquals("pcm-s16le; sample-rate=48000; channels=2", frame.encoding(), "encoding");
        TestSupport.assertBytesEquals(new byte[] {1, 2, 3, 4}, frame.payload(), "payload");
    }

    private static void outputWritesPcmFrameToLine() throws Exception {
        RecordingAudioDataLine line = RecordingAudioDataLine.withReadData(new byte[0]);
        JavaSoundAudioOutput output = new JavaSoundAudioOutput(line, JavaSoundAudioFormat.defaultPcmFormat());

        output.play(new AudioFrame(
                "pcm-s16le; sample-rate=48000; channels=2",
                new byte[] {5, 6, 7, 8}));

        TestSupport.assertTrue(line.started, "line started");
        TestSupport.assertBytesEquals(new byte[] {5, 6, 7, 8}, line.written, "written audio");
    }

    private static void outputRejectsPartialPcmFrame() {
        RecordingAudioDataLine line = RecordingAudioDataLine.withReadData(new byte[0]);
        JavaSoundAudioOutput output = new JavaSoundAudioOutput(line, JavaSoundAudioFormat.defaultPcmFormat());

        TestSupport.assertThrows(
                IOException.class,
                () -> output.play(new AudioFrame(
                        "pcm-s16le; sample-rate=48000; channels=2",
                        new byte[] {5, 6, 7})),
                "partial pcm frame");
        TestSupport.assertFalse(line.started, "line not started");
        TestSupport.assertBytesEquals(new byte[0], line.written, "no audio written");
    }

    private static void defaultFormatMatchesEncoding() {
        AudioFormat format = JavaSoundAudioFormat.defaultPcmFormat();

        TestSupport.assertEquals("pcm-s16le; sample-rate=48000; channels=2", JavaSoundAudioFormat.encoding(format), "encoding");
        TestSupport.assertEquals(48000.0f, format.getSampleRate(), "sample rate");
        TestSupport.assertEquals(16, format.getSampleSizeInBits(), "sample size");
        TestSupport.assertEquals(2, format.getChannels(), "channels");
    }

    private static final class RecordingAudioDataLine implements AudioDataLine {
        private final byte[] readData;
        private byte[] written = new byte[0];
        private boolean started;
        private boolean closed;

        private RecordingAudioDataLine(byte[] readData) {
            this.readData = readData.clone();
        }

        private static RecordingAudioDataLine withReadData(byte[] readData) {
            return new RecordingAudioDataLine(readData);
        }

        @Override
        public void start() {
            started = true;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) {
            int count = Math.min(length, readData.length);
            System.arraycopy(readData, 0, buffer, offset, count);
            return count;
        }

        @Override
        public int write(byte[] buffer, int offset, int length) {
            written = Arrays.copyOfRange(buffer, offset, offset + length);
            return length;
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}
