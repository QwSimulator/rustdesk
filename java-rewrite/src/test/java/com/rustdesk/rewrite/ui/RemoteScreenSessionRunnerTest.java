package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.audio.AudioFrame;
import com.rustdesk.rewrite.audio.AudioOutput;
import com.rustdesk.rewrite.clipboard.LocalClipboard;
import com.rustdesk.rewrite.clipboard.LocalClipboardTextSource;
import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.session.ActiveRemoteSession;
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

public final class RemoteScreenSessionRunnerTest {
    public static void main(String[] args) throws Exception {
        receivesClipboardTextIntoLocalClipboard();
        closesSessionWhenReceiveFails();
        closesSessionWhenUnexpectedHostMessageArrives();
        closesSessionWhenScreenFrameIsInvalid();
        sendsLocalClipboardTextToRemoteSession();
        receivesFileMessagesIntoDownloadDirectory();
        closesSessionWhenFileArrivesWithoutDownloadDirectory();
        playsReceivedAudioFrame();
        closesSessionWhenAudioArrivesWithoutAudioOutput();
    }

    private static void receivesClipboardTextIntoLocalClipboard() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.clipboardText("client clipboard").encode());
        RecordingClipboard clipboard = new RecordingClipboard();
        RemoteScreenSessionRunner runner = new RemoteScreenSessionRunner(
                new WorkspacePanel(),
                UiDispatcher.immediate(),
                clipboard);

        runner.start(new ActiveRemoteSession(
                WorkspaceProfile.direct("remote", "Remote", "127.0.0.1:21118"),
                handle));

        waitFor(() -> clipboard.text != null);
        TestSupport.assertEquals("client clipboard", clipboard.text, "clipboard text");
    }

    private static void closesSessionWhenReceiveFails() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.failReads = true;
        RemoteScreenSessionRunner runner = new RemoteScreenSessionRunner(
                new WorkspacePanel(),
                UiDispatcher.immediate(),
                text -> {
                });

        runner.start(new ActiveRemoteSession(
                WorkspaceProfile.direct("remote", "Remote", "127.0.0.1:21118"),
                handle));

        waitFor(() -> !handle.isAlive());
        TestSupport.assertFalse(handle.isAlive(), "session closed after receive failure");
    }

    private static void closesSessionWhenUnexpectedHostMessageArrives() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.inputEvent("key.down code=65").encode());
        RemoteScreenSessionRunner runner = new RemoteScreenSessionRunner(
                new WorkspacePanel(),
                UiDispatcher.immediate(),
                text -> {
                });

        runner.start(new ActiveRemoteSession(
                WorkspaceProfile.direct("remote", "Remote", "127.0.0.1:21118"),
                handle));

        waitFor(() -> !handle.isAlive());
        TestSupport.assertFalse(handle.isAlive(), "session closed after unexpected host message");
    }

    private static void closesSessionWhenScreenFrameIsInvalid() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.screenFrame(
                1,
                1,
                "raw-rgba",
                new byte[] {1}).encode());
        RemoteScreenSessionRunner runner = new RemoteScreenSessionRunner(
                new WorkspacePanel(),
                UiDispatcher.immediate(),
                text -> {
                });

        runner.start(new ActiveRemoteSession(
                WorkspaceProfile.direct("remote", "Remote", "127.0.0.1:21118"),
                handle));

        waitFor(() -> !handle.isAlive());
        TestSupport.assertFalse(handle.isAlive(), "session closed after invalid screen frame");
    }

    private static void sendsLocalClipboardTextToRemoteSession() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        MutableClipboardSource source = new MutableClipboardSource("local clipboard");
        RemoteScreenSessionRunner runner = new RemoteScreenSessionRunner(
                new WorkspacePanel(),
                UiDispatcher.immediate(),
                text -> {
                },
                source,
                10);

        runner.start(new ActiveRemoteSession(
                WorkspaceProfile.direct("remote", "Remote", "127.0.0.1:21118"),
                handle));

        waitFor(() -> !handle.sentFrames.isEmpty());
        RemoteDesktopMessage message = RemoteDesktopMessage.decode(handle.sentFrames.get(0));
        TestSupport.assertEquals(RemoteDesktopMessageType.CLIPBOARD_TEXT, message.type(), "message type");
        TestSupport.assertEquals("local clipboard", message.payloadText(), "clipboard text");
        handle.close();
    }

    private static void playsReceivedAudioFrame() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.audioFrame(
                "pcm-s16le; sample-rate=48000; channels=2",
                new byte[] {1, 2, 3, 4}).encode());
        RecordingAudioOutput output = new RecordingAudioOutput();
        RemoteScreenSessionRunner runner = new RemoteScreenSessionRunner(
                new WorkspacePanel(),
                UiDispatcher.immediate(),
                text -> {
                },
                output);

        runner.start(new ActiveRemoteSession(
                WorkspaceProfile.direct("remote", "Remote", "127.0.0.1:21118"),
                handle));

        waitFor(() -> output.frame != null);
        TestSupport.assertEquals("pcm-s16le; sample-rate=48000; channels=2", output.frame.encoding(), "audio encoding");
        TestSupport.assertBytesEquals(new byte[] {1, 2, 3, 4}, output.frame.payload(), "audio payload");
        handle.close();
    }

    private static void closesSessionWhenAudioArrivesWithoutAudioOutput() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.audioFrame(
                "pcm-s16le; sample-rate=48000; channels=2",
                new byte[] {1, 2, 3, 4}).encode());
        RemoteScreenSessionRunner runner = new RemoteScreenSessionRunner(
                new WorkspacePanel(),
                UiDispatcher.immediate(),
                text -> {
                });

        runner.start(new ActiveRemoteSession(
                WorkspaceProfile.direct("remote", "Remote", "127.0.0.1:21118"),
                handle));

        waitFor(() -> !handle.isAlive());
        TestSupport.assertFalse(handle.isAlive(), "session closed after audio arrives without output");
    }

    private static void receivesFileMessagesIntoDownloadDirectory() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.fileStart("download.txt", 9).encode());
        handle.incoming.add(RemoteDesktopMessage.fileChunk("download ".getBytes(java.nio.charset.StandardCharsets.UTF_8)).encode());
        handle.incoming.add(RemoteDesktopMessage.fileEnd("download.txt").encode());
        Path downloadDirectory = Files.createTempDirectory("rustdesk-java-client-download");
        RemoteScreenSessionRunner runner = new RemoteScreenSessionRunner(
                new WorkspacePanel(),
                UiDispatcher.immediate(),
                text -> {
                },
                downloadDirectory);

        runner.start(new ActiveRemoteSession(
                WorkspaceProfile.direct("remote", "Remote", "127.0.0.1:21118"),
                handle));

        waitFor(() -> fileContentEquals(downloadDirectory.resolve("download.txt"), "download "));
        TestSupport.assertEquals("download ", Files.readString(downloadDirectory.resolve("download.txt")), "downloaded file");
        handle.close();
    }

    private static void closesSessionWhenFileArrivesWithoutDownloadDirectory() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.fileStart("download.txt", 9).encode());
        RemoteScreenSessionRunner runner = new RemoteScreenSessionRunner(
                new WorkspacePanel(),
                UiDispatcher.immediate(),
                text -> {
                });

        runner.start(new ActiveRemoteSession(
                WorkspaceProfile.direct("remote", "Remote", "127.0.0.1:21118"),
                handle));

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

    private static final class RecordingClipboard implements LocalClipboard {
        private volatile String text;

        @Override
        public synchronized void setText(String text) {
            this.text = text;
        }
    }

    private static final class MutableClipboardSource implements LocalClipboardTextSource {
        private final String text;

        private MutableClipboardSource(String text) {
            this.text = text;
        }

        @Override
        public Optional<String> text() {
            return Optional.of(text);
        }
    }

    private static final class RecordingAudioOutput implements AudioOutput {
        private volatile AudioFrame frame;

        @Override
        public void play(AudioFrame frame) {
            this.frame = new AudioFrame(frame.encoding(), frame.payload());
        }
    }

    private static final class QueuedHandle implements RemoteSessionHandle {
        private final Queue<byte[]> incoming = new ArrayDeque<>();
        private final List<byte[]> sentFrames = new ArrayList<>();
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
        public synchronized void sendFrame(byte[] payload) {
            sentFrames.add(payload.clone());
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
