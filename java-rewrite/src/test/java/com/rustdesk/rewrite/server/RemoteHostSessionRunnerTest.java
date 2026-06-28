package com.rustdesk.rewrite.server;

import com.rustdesk.rewrite.audio.AudioFrame;
import com.rustdesk.rewrite.audio.AudioInput;
import com.rustdesk.rewrite.input.RemoteInputController;
import com.rustdesk.rewrite.input.RemoteInputEvent;
import com.rustdesk.rewrite.input.RemoteInputEventType;
import com.rustdesk.rewrite.clipboard.LocalClipboard;
import com.rustdesk.rewrite.clipboard.LocalClipboardTextSource;
import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.DirectSessionHandshake;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.screen.ScreenFrame;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;

public final class RemoteHostSessionRunnerTest {
    public static void main(String[] args) throws Exception {
        publishesScreenFrameToIncomingSession();
        streamsScreenFramesUntilSessionCloses();
        closesSessionWhenScreenSendFails();
        receivesInputEventFromIncomingSession();
        closesSessionWhenInputChannelFails();
        closesSessionWhenUnexpectedClientMessageArrives();
        receivesClipboardTextFromIncomingSession();
        sendsLocalClipboardTextToIncomingSession();
        receivesFileFromIncomingSession();
        closesSessionWhenFileArrivesWithoutDownloadDirectory();
        sendsCapturedAudioFrameToIncomingSession();
        closesSessionWhenAudioSendFails();
    }

    private static void publishesScreenFrameToIncomingSession() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {(byte) 0xff, 0, 0, (byte) 0xff}),
                event -> {
                });
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> !handle.sentFrames.isEmpty());

        RemoteDesktopMessage message = RemoteDesktopMessage.decode(handle.sentFrames.get(0));
        TestSupport.assertEquals(RemoteDesktopMessageType.SCREEN_FRAME, message.type(), "message type");
        TestSupport.assertEquals(1, message.width(), "screen width");
        TestSupport.assertBytesEquals(new byte[] {(byte) 0xff, 0, 0, (byte) 0xff}, message.payload(), "screen payload");
    }

    private static void streamsScreenFramesUntilSessionCloses() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.closeAfterSentFrameCount = 2;
        CountingCaptureSource source = new CountingCaptureSource();
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(source, event -> {
        });
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> handle.sentFrameCount() >= 2);

        TestSupport.assertEquals(2, handle.sentFrameCount(), "sent frame count");
        TestSupport.assertTrue(source.captureCount >= 2, "capture count");
    }

    private static void closesSessionWhenScreenSendFails() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.failSendType = RemoteDesktopMessageType.SCREEN_FRAME;
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {0, 0, 0, (byte) 0xff}),
                event -> {
                });
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> !handle.isAlive());

        TestSupport.assertFalse(handle.isAlive(), "session closed after screen send failure");
    }


    private static void receivesInputEventFromIncomingSession() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.inputEvent("key.down code=67").encode());
        RecordingInputController controller = new RecordingInputController();
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {0, 0, 0, (byte) 0xff}),
                controller);
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> !controller.events.isEmpty());

        TestSupport.assertEquals(1, controller.events.size(), "input event count");
        TestSupport.assertEquals(RemoteInputEventType.KEY_DOWN, controller.events.get(0).type(), "input event type");
        TestSupport.assertEquals(67, controller.events.get(0).keyCode(), "key code");
    }

    private static void closesSessionWhenInputChannelFails() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.failReads = true;
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {0, 0, 0, (byte) 0xff}),
                event -> {
                });
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> !handle.isAlive());

        TestSupport.assertFalse(handle.isAlive(), "session closed after input channel failure");
    }

    private static void closesSessionWhenUnexpectedClientMessageArrives() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.screenFrame(
                1,
                1,
                "raw-rgba",
                new byte[] {0, 0, 0, (byte) 0xff}).encode());
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {0, 0, 0, (byte) 0xff}),
                event -> {
                });
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> !handle.isAlive());

        TestSupport.assertFalse(handle.isAlive(), "session closed after unexpected client message");
    }

    private static void receivesClipboardTextFromIncomingSession() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.clipboardText("remote clipboard").encode());
        RecordingClipboard clipboard = new RecordingClipboard();
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {0, 0, 0, (byte) 0xff}),
                event -> {
                },
                clipboard);
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> clipboard.text != null);

        TestSupport.assertEquals("remote clipboard", clipboard.text, "clipboard text");
    }

    private static void sendsLocalClipboardTextToIncomingSession() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {0, 0, 0, (byte) 0xff}),
                event -> {
                },
                text -> {
                },
                () -> Optional.of("host clipboard"),
                100,
                10);
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> containsClipboardText(handle, "host clipboard"));

        TestSupport.assertTrue(containsClipboardText(handle, "host clipboard"), "host clipboard sent");
        handle.close();
    }

    private static void sendsCapturedAudioFrameToIncomingSession() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {0, 0, 0, (byte) 0xff}),
                event -> {
                },
                text -> {
                },
                new SingleFrameAudioInput(new AudioFrame(
                        "pcm-s16le; sample-rate=48000; channels=2",
                        new byte[] {4, 3, 2, 1})),
                100,
                10);
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> containsAudioFrame(handle));

        TestSupport.assertTrue(containsAudioFrame(handle), "audio frame sent");
        handle.close();
    }

    private static void closesSessionWhenAudioSendFails() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.failSendType = RemoteDesktopMessageType.AUDIO_FRAME;
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {0, 0, 0, (byte) 0xff}),
                event -> {
                },
                text -> {
                },
                new SingleFrameAudioInput(new AudioFrame(
                        "pcm-s16le; sample-rate=48000; channels=2",
                        new byte[] {4, 3, 2, 1})),
                100,
                10);
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> !handle.isAlive());

        TestSupport.assertFalse(handle.isAlive(), "session closed after audio send failure");
    }

    private static void receivesFileFromIncomingSession() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.fileStart("upload.txt", 6).encode());
        handle.incoming.add(RemoteDesktopMessage.fileChunk("upload".getBytes(java.nio.charset.StandardCharsets.UTF_8)).encode());
        handle.incoming.add(RemoteDesktopMessage.fileEnd("upload.txt").encode());
        Path downloadDirectory = Files.createTempDirectory("rustdesk-java-host-download");
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {0, 0, 0, (byte) 0xff}),
                event -> {
                },
                text -> {
                },
                downloadDirectory,
                100);
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> fileContentEquals(downloadDirectory.resolve("upload.txt"), "upload"));

        TestSupport.assertEquals("upload", Files.readString(downloadDirectory.resolve("upload.txt")), "uploaded file");
        handle.close();
    }

    private static void closesSessionWhenFileArrivesWithoutDownloadDirectory() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.fileStart("upload.txt", 6).encode());
        RemoteHostSessionRunner runner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {0, 0, 0, (byte) 0xff}),
                event -> {
                });
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        runner.start(session);
        waitFor(() -> !handle.isAlive());

        TestSupport.assertFalse(handle.isAlive(), "session closed after file arrives without download directory");
    }

    private static void waitFor(Condition condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 1_000;
        while (System.currentTimeMillis() < deadline && !condition.met()) {
            Thread.sleep(10);
        }
    }

    private interface Condition {
        boolean met();
    }

    private static boolean fileContentEquals(Path file, String expected) {
        try {
            return Files.exists(file) && expected.equals(Files.readString(file));
        } catch (IOException error) {
            return false;
        }
    }

    private static boolean containsClipboardText(QueuedHandle handle, String text) {
        for (byte[] frame : handle.sentFramesSnapshot()) {
            RemoteDesktopMessage message;
            try {
                message = RemoteDesktopMessage.decode(frame);
            } catch (IOException error) {
                throw new IllegalStateException("invalid remote desktop message", error);
            }
            if (message.type() == RemoteDesktopMessageType.CLIPBOARD_TEXT && text.equals(message.payloadText())) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsAudioFrame(QueuedHandle handle) {
        for (byte[] frame : handle.sentFramesSnapshot()) {
            RemoteDesktopMessage message;
            try {
                message = RemoteDesktopMessage.decode(frame);
            } catch (IOException error) {
                throw new IllegalStateException("invalid remote desktop message", error);
            }
            if (message.type() == RemoteDesktopMessageType.AUDIO_FRAME
                    && "pcm-s16le; sample-rate=48000; channels=2".equals(message.encoding())
                    && java.util.Arrays.equals(new byte[] {4, 3, 2, 1}, message.payload())) {
                return true;
            }
        }
        return false;
    }

    private static final class CountingCaptureSource implements com.rustdesk.rewrite.screen.ScreenCaptureSource {
        private int captureCount;

        @Override
        public synchronized ScreenFrame capture() {
            captureCount++;
            return new ScreenFrame(1, 1, "raw-rgba", new byte[] {(byte) captureCount, 0, 0, (byte) 0xff});
        }
    }

    private static final class RecordingInputController implements RemoteInputController {
        private final List<RemoteInputEvent> events = new ArrayList<>();

        @Override
        public synchronized void apply(RemoteInputEvent event) {
            events.add(event);
        }
    }

    private static final class RecordingClipboard implements LocalClipboard {
        private String text;

        @Override
        public synchronized void setText(String text) {
            this.text = text;
        }
    }

    private static final class SingleFrameAudioInput implements AudioInput {
        private AudioFrame frame;

        private SingleFrameAudioInput(AudioFrame frame) {
            this.frame = frame;
        }

        @Override
        public synchronized AudioFrame capture() {
            AudioFrame current = frame;
            frame = null;
            return current;
        }
    }

    private static final class QueuedHandle implements RemoteSessionHandle {
        private final Queue<byte[]> incoming = new ArrayDeque<>();
        private final List<byte[]> sentFrames = new ArrayList<>();
        private int closeAfterSentFrameCount;
        private RemoteDesktopMessageType failSendType;
        private boolean failReads;
        private boolean alive = true;

        @Override
        public synchronized boolean isAlive() {
            return alive;
        }

        @Override
        public synchronized void close() {
            alive = false;
            notifyAll();
        }

        @Override
        public synchronized void sendFrame(byte[] payload) throws IOException {
            RemoteDesktopMessage message = RemoteDesktopMessage.decode(payload);
            if (message.type() == failSendType) {
                throw new IOException("send failed: " + message.type());
            }
            sentFrames.add(payload.clone());
            if (closeAfterSentFrameCount > 0 && sentFrames.size() >= closeAfterSentFrameCount) {
                alive = false;
            }
        }

        private synchronized int sentFrameCount() {
            return sentFrames.size();
        }

        private synchronized List<byte[]> sentFramesSnapshot() {
            List<byte[]> snapshot = new ArrayList<>();
            for (byte[] frame : sentFrames) {
                snapshot.add(frame.clone());
            }
            return snapshot;
        }

        @Override
        public synchronized byte[] readFrame() throws IOException {
            if (failReads) {
                throw new IOException("read failed");
            }
            while (incoming.isEmpty() && alive) {
                try {
                    wait(50);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    throw new IOException("interrupted while waiting for incoming frame", error);
                }
            }
            if (!alive) {
                throw new IOException("session closed");
            }
            return incoming.poll();
        }
    }
}
