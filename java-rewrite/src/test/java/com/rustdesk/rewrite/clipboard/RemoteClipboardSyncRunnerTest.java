package com.rustdesk.rewrite.clipboard;

import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.session.RemoteSessionHandle;

import java.io.IOException;
import java.util.Optional;

public final class RemoteClipboardSyncRunnerTest {
    public static void main(String[] args) throws Exception {
        closesSessionWhenClipboardSendFails();
        keepsPollingOriginalSessionAfterAnotherSessionStarts();
        remembersRemoteTextForAllActiveSessions();
    }

    private static void keepsPollingOriginalSessionAfterAnotherSessionStarts() throws Exception {
        MutableClipboardSource source = new MutableClipboardSource("first");
        RecordingClipboardHandle first = new RecordingClipboardHandle();
        RecordingClipboardHandle second = new RecordingClipboardHandle();
        RemoteClipboardSyncRunner runner = new RemoteClipboardSyncRunner(source, 10);

        runner.start(first, "clipboard-sync-first");
        waitFor(() -> first.containsClipboardText("first"));

        runner.start(second, "clipboard-sync-second");
        waitFor(() -> second.containsClipboardText("first"));

        source.setText("second");
        waitFor(() -> first.containsClipboardText("second"));

        TestSupport.assertTrue(first.containsClipboardText("second"), "first session receives later clipboard update");
        first.close();
        second.close();
    }

    private static void remembersRemoteTextForAllActiveSessions() throws Exception {
        MutableClipboardSource source = new MutableClipboardSource("initial");
        RecordingClipboardHandle first = new RecordingClipboardHandle();
        RecordingClipboardHandle second = new RecordingClipboardHandle();
        RemoteClipboardSyncRunner runner = new RemoteClipboardSyncRunner(source, 10);

        runner.start(first, "clipboard-sync-remember-first");
        waitFor(() -> first.containsClipboardText("initial"));
        runner.start(second, "clipboard-sync-remember-second");
        waitFor(() -> second.containsClipboardText("initial"));

        runner.rememberRemoteText("remote");
        source.setText("remote");
        Thread.sleep(150);

        TestSupport.assertFalse(first.containsClipboardText("remote"), "first session does not echo remembered text");
        TestSupport.assertFalse(second.containsClipboardText("remote"), "second session does not echo remembered text");
        first.close();
        second.close();
    }

    private static void closesSessionWhenClipboardSendFails() throws Exception {
        FailingClipboardHandle handle = new FailingClipboardHandle();
        RemoteClipboardSyncRunner runner = new RemoteClipboardSyncRunner(
                () -> Optional.of("host clipboard"),
                10);

        runner.start(handle, "clipboard-sync-test");
        waitFor(() -> !handle.isAlive());

        TestSupport.assertFalse(handle.isAlive(), "session closed after clipboard send failure");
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

    private static final class MutableClipboardSource implements LocalClipboardTextSource {
        private String text;

        private MutableClipboardSource(String text) {
            this.text = text;
        }

        private synchronized void setText(String text) {
            this.text = text;
        }

        @Override
        public synchronized Optional<String> text() {
            return Optional.of(text);
        }
    }

    private static final class RecordingClipboardHandle implements RemoteSessionHandle {
        private final java.util.List<String> clipboardTexts = new java.util.ArrayList<>();
        private boolean alive = true;

        @Override
        public synchronized boolean isAlive() {
            return alive;
        }

        @Override
        public synchronized void close() {
            alive = false;
        }

        @Override
        public synchronized void sendFrame(byte[] payload) throws IOException {
            RemoteDesktopMessage message = RemoteDesktopMessage.decode(payload);
            if (message.type() == RemoteDesktopMessageType.CLIPBOARD_TEXT) {
                clipboardTexts.add(message.payloadText());
            }
        }

        @Override
        public byte[] readFrame() throws IOException {
            throw new IOException("no incoming frame");
        }

        private synchronized boolean containsClipboardText(String text) {
            return clipboardTexts.contains(text);
        }
    }

    private static final class FailingClipboardHandle implements RemoteSessionHandle {
        private boolean alive = true;

        @Override
        public synchronized boolean isAlive() {
            return alive;
        }

        @Override
        public synchronized void close() {
            alive = false;
        }

        @Override
        public synchronized void sendFrame(byte[] payload) throws IOException {
            RemoteDesktopMessage message = RemoteDesktopMessage.decode(payload);
            if (message.type() == RemoteDesktopMessageType.CLIPBOARD_TEXT) {
                throw new IOException("clipboard send failed");
            }
        }

        @Override
        public byte[] readFrame() throws IOException {
            throw new IOException("no incoming frame");
        }
    }
}
