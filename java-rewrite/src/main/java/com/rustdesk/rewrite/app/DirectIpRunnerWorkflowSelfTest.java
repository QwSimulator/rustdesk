package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.audio.AudioFrame;
import com.rustdesk.rewrite.audio.AudioOutput;
import com.rustdesk.rewrite.clipboard.LocalClipboard;
import com.rustdesk.rewrite.filetransfer.RemoteFileTransferSender;
import com.rustdesk.rewrite.input.RemoteInputController;
import com.rustdesk.rewrite.input.RemoteInputEvent;
import com.rustdesk.rewrite.input.RemoteInputEventType;
import com.rustdesk.rewrite.input.RemoteInputSender;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.screen.ScreenFrame;
import com.rustdesk.rewrite.server.DirectAccessServer;
import com.rustdesk.rewrite.server.RemoteHostSessionRunner;
import com.rustdesk.rewrite.session.ActiveRemoteSession;
import com.rustdesk.rewrite.session.DirectTcpSessionStarter;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.ui.RemoteScreenSessionRunner;
import com.rustdesk.rewrite.ui.UiDispatcher;
import com.rustdesk.rewrite.ui.WorkspacePanel;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;

public final class DirectIpRunnerWorkflowSelfTest implements DirectSelfTestRunner {
    private static final String PROFILE_ID = "direct-runner-workflow-self-test";
    private static final String HOST_CLIPBOARD_TEXT = "host runner clipboard";
    private static final String CLIENT_CLIPBOARD_TEXT = "client runner clipboard";
    private static final String UPLOAD_TEXT = "runner upload";
    private static final byte[] AUDIO_PAYLOAD = new byte[] {9, 8, 7, 6};
    private static final long WAIT_TIMEOUT_MILLIS = 2_000;

    @Override
    public void run() throws Exception {
        runLoopback();
    }

    public Result runLoopback() throws Exception {
        RecordingInputController hostInput = new RecordingInputController();
        RecordingClipboard hostClipboard = new RecordingClipboard();
        RecordingClipboard clientClipboard = new RecordingClipboard();
        RecordingAudioOutput clientAudio = new RecordingAudioOutput();
        WorkspacePanel clientPanel = new WorkspacePanel();
        Path hostDownloadDirectory = Files.createTempDirectory("rustdesk-java-host-runner-self-test");
        Path clientDownloadDirectory = Files.createTempDirectory("rustdesk-java-client-runner-self-test");
        Path uploadDirectory = Files.createTempDirectory("rustdesk-java-upload-runner-self-test");

        RemoteHostSessionRunner hostRunner = new RemoteHostSessionRunner(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {(byte) 255, 0, 0, (byte) 255}),
                hostInput,
                hostClipboard,
                () -> Optional.of(HOST_CLIPBOARD_TEXT),
                hostDownloadDirectory,
                () -> new AudioFrame("pcm-s16le; sample-rate=48000; channels=2", AUDIO_PAYLOAD),
                20,
                10,
                20);

        try (DirectAccessServer server = DirectAccessServer.start(
                InetAddress.getLoopbackAddress(),
                0,
                session -> hostRunner.start(session))) {
            WorkspaceProfile profile = WorkspaceProfile.direct(
                    PROFILE_ID,
                    "Direct Runner Workflow Self Test",
                    "127.0.0.1:" + server.port());
            RemoteSessionHandle client = new DirectTcpSessionStarter(1_000).start(profile);
            try {
                RemoteScreenSessionRunner clientRunner = new RemoteScreenSessionRunner(
                        clientPanel,
                        UiDispatcher.immediate(),
                        clientClipboard,
                        () -> Optional.of(CLIENT_CLIPBOARD_TEXT),
                        10,
                        clientDownloadDirectory,
                        clientAudio);
                clientRunner.start(new ActiveRemoteSession(profile, client));

                RemoteDesktopChannel clientChannel = new RemoteDesktopChannel(client);
                new RemoteInputSender(clientChannel).sendMouseMove(10, 20);
                clientChannel.send(RemoteDesktopMessage.clipboardText(CLIENT_CLIPBOARD_TEXT));
                Path upload = uploadDirectory.resolve("runner-upload-source.txt");
                Files.writeString(upload, UPLOAD_TEXT);
                new RemoteFileTransferSender(clientChannel).send(upload);

                waitFor(() -> clientPanel.remoteScreenWidth() == 1
                        && HOST_CLIPBOARD_TEXT.equals(clientClipboard.text())
                        && clientAudio.hasPayload(AUDIO_PAYLOAD)
                        && hostInput.hasMouseMove(10, 20)
                        && CLIENT_CLIPBOARD_TEXT.equals(hostClipboard.text())
                        && fileContentEquals(hostDownloadDirectory.resolve("runner-upload-source.txt"), UPLOAD_TEXT));

                return new Result(
                        clientPanel.remoteScreenWidth() == 1 && clientPanel.remoteScreenHeight() == 1,
                        HOST_CLIPBOARD_TEXT.equals(clientClipboard.text()),
                        clientAudio.hasPayload(AUDIO_PAYLOAD),
                        hostInput.hasMouseMove(10, 20),
                        CLIENT_CLIPBOARD_TEXT.equals(hostClipboard.text()),
                        fileContentEquals(hostDownloadDirectory.resolve("runner-upload-source.txt"), UPLOAD_TEXT));
            } finally {
                client.close();
            }
        } finally {
            deleteRecursively(uploadDirectory);
            deleteRecursively(clientDownloadDirectory);
            deleteRecursively(hostDownloadDirectory);
        }
    }

    private static void waitFor(Condition condition) throws InterruptedException {
        long deadline = System.currentTimeMillis() + WAIT_TIMEOUT_MILLIS;
        while (System.currentTimeMillis() < deadline && !condition.met()) {
            Thread.sleep(10);
        }
    }

    private static boolean fileContentEquals(Path file, String expected) {
        try {
            return Files.exists(file) && expected.equals(Files.readString(file));
        } catch (Exception error) {
            return false;
        }
    }

    private static void deleteRecursively(Path directory) throws IOException {
        if (directory == null || !Files.exists(directory)) {
            return;
        }
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private interface Condition {
        boolean met();
    }

    public record Result(
            boolean clientRenderedScreen,
            boolean clientReceivedClipboard,
            boolean clientPlayedAudio,
            boolean hostReceivedInput,
            boolean hostReceivedClipboard,
            boolean hostReceivedFile) {
    }

    private static final class RecordingInputController implements RemoteInputController {
        private volatile RemoteInputEvent event;

        @Override
        public void apply(RemoteInputEvent event) {
            this.event = event;
        }

        private boolean hasMouseMove(int x, int y) {
            RemoteInputEvent current = event;
            return current != null
                    && current.type() == RemoteInputEventType.MOUSE_MOVE
                    && current.x() == x
                    && current.y() == y;
        }
    }

    private static final class RecordingClipboard implements LocalClipboard {
        private volatile String text;

        @Override
        public void setText(String text) {
            this.text = text;
        }

        private String text() {
            return text;
        }
    }

    private static final class RecordingAudioOutput implements AudioOutput {
        private volatile AudioFrame frame;

        @Override
        public void play(AudioFrame frame) {
            this.frame = new AudioFrame(frame.encoding(), frame.payload());
        }

        private boolean hasPayload(byte[] payload) {
            AudioFrame current = frame;
            return current != null && Arrays.equals(payload, current.payload());
        }
    }
}
