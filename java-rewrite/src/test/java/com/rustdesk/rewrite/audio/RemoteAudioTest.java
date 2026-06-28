package com.rustdesk.rewrite.audio;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Queue;

public final class RemoteAudioTest {
    public static void main(String[] args) throws Exception {
        senderPublishesCapturedAudioFrame();
        receiverPlaysAudioFrame();
        receiverRejectsNonAudioMessage();
    }

    private static void senderPublishesCapturedAudioFrame() throws Exception {
        RecordingHandle handle = new RecordingHandle();
        RemoteAudioSender sender = new RemoteAudioSender(
                new SingleFrameAudioInput(new AudioFrame(
                        "pcm-s16le; sample-rate=48000; channels=2",
                        new byte[] {8, 6, 7, 5})),
                new RemoteDesktopChannel(handle));

        TestSupport.assertTrue(sender.publishNextFrame(), "audio frame published");

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(handle.sentFrame);
        TestSupport.assertEquals(RemoteDesktopMessageType.AUDIO_FRAME, message.type(), "message type");
        TestSupport.assertEquals("pcm-s16le; sample-rate=48000; channels=2", message.encoding(), "encoding");
        TestSupport.assertBytesEquals(new byte[] {8, 6, 7, 5}, message.payload(), "payload");
    }

    private static void receiverPlaysAudioFrame() throws Exception {
        RecordingAudioOutput output = new RecordingAudioOutput();
        RemoteAudioReceiver receiver = new RemoteAudioReceiver(output);

        receiver.handle(RemoteDesktopMessage.audioFrame("pcm-s16le; sample-rate=44100; channels=1", new byte[] {1, 2}));

        TestSupport.assertEquals("pcm-s16le; sample-rate=44100; channels=1", output.frame.encoding(), "encoding");
        TestSupport.assertBytesEquals(new byte[] {1, 2}, output.frame.payload(), "payload");
    }

    private static void receiverRejectsNonAudioMessage() {
        RemoteAudioReceiver receiver = new RemoteAudioReceiver(frame -> {
        });

        TestSupport.assertThrows(
                IOException.class,
                () -> receiver.handle(RemoteDesktopMessage.clipboardText("not audio")),
                "non audio message");
    }

    private static final class SingleFrameAudioInput implements AudioInput {
        private AudioFrame frame;

        private SingleFrameAudioInput(AudioFrame frame) {
            this.frame = frame;
        }

        @Override
        public AudioFrame capture() {
            AudioFrame current = frame;
            frame = null;
            return current;
        }
    }

    private static final class RecordingAudioOutput implements AudioOutput {
        private AudioFrame frame;

        @Override
        public void play(AudioFrame frame) {
            this.frame = new AudioFrame(frame.encoding(), frame.payload());
        }
    }

    private static final class RecordingHandle implements RemoteSessionHandle {
        private final Queue<byte[]> incoming = new ArrayDeque<>();
        private byte[] sentFrame;
        private boolean alive = true;

        @Override
        public boolean isAlive() {
            return alive;
        }

        @Override
        public void close() {
            alive = false;
        }

        @Override
        public void sendFrame(byte[] payload) {
            sentFrame = Arrays.copyOf(payload, payload.length);
        }

        @Override
        public byte[] readFrame() throws IOException {
            byte[] frame = incoming.poll();
            if (frame == null) {
                throw new IOException("no incoming frame");
            }
            return frame;
        }
    }
}
