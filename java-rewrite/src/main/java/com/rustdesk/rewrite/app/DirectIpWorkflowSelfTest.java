package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.server.DirectAccessServer;
import com.rustdesk.rewrite.session.DirectTcpSessionStarter;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.net.InetAddress;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

public final class DirectIpWorkflowSelfTest implements DirectSelfTestRunner {
    private static final String PROFILE_ID = "direct-workflow-self-test";

    @Override
    public void run() throws Exception {
        runLoopback();
    }

    public Result runLoopback() throws Exception {
        ArrayBlockingQueue<Result> hostResults = new ArrayBlockingQueue<>(1);
        try (DirectAccessServer server = DirectAccessServer.start(
                InetAddress.getLoopbackAddress(),
                0,
                session -> hostResults.offer(runHostWorkflow(new RemoteDesktopChannel(session.handle()))))) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    PROFILE_ID,
                    "Direct Workflow Self Test",
                    "127.0.0.1:" + server.port()));
            try {
                Result clientResult = runClientWorkflow(new RemoteDesktopChannel(client));
                Result hostResult = hostResults.poll(1, TimeUnit.SECONDS);
                if (hostResult == null) {
                    throw new IllegalStateException("Direct IP workflow self-test host did not finish");
                }
                return clientResult.and(hostResult);
            } finally {
                client.close();
            }
        }
    }

    static Result runClientWorkflow(RemoteDesktopChannel channel) throws Exception {
        channel.send(RemoteDesktopMessage.inputEvent("mouse.move x=10 y=20"));
        channel.send(RemoteDesktopMessage.fileStart("workflow.txt", 3));
        channel.send(RemoteDesktopMessage.fileChunk(new byte[] {1, 2, 3}));
        channel.send(RemoteDesktopMessage.fileEnd("workflow.txt"));
        channel.send(RemoteDesktopMessage.audioFrame(
                "pcm-s16le; sample-rate=48000; channels=2",
                new byte[] {4, 5, 6, 7}));

        RemoteDesktopMessage screen = channel.receive();
        RemoteDesktopMessage clipboard = channel.receive();
        return new Result(
                screen.type() == RemoteDesktopMessageType.SCREEN_FRAME
                        && screen.width() == 1
                        && screen.height() == 1
                        && screen.encoding().equals("raw-rgba")
                        && screen.payload().length == 4,
                clipboard.type() == RemoteDesktopMessageType.CLIPBOARD_TEXT
                        && clipboard.payloadText().equals("workflow clipboard"),
                true,
                true,
                true);
    }

    static Result runHostWorkflow(RemoteDesktopChannel channel) {
        try {
            RemoteDesktopMessage input = channel.receive();
            RemoteDesktopMessage fileStart = channel.receive();
            RemoteDesktopMessage fileChunk = channel.receive();
            RemoteDesktopMessage fileEnd = channel.receive();
            RemoteDesktopMessage audio = channel.receive();

            channel.send(RemoteDesktopMessage.screenFrame(
                    1,
                    1,
                    "raw-rgba",
                    new byte[] {(byte) 255, 0, 0, (byte) 255}));
            channel.send(RemoteDesktopMessage.clipboardText("workflow clipboard"));

            return new Result(
                    true,
                    true,
                    input.type() == RemoteDesktopMessageType.INPUT_EVENT
                            && input.payloadText().equals("mouse.move x=10 y=20"),
                    fileStart.type() == RemoteDesktopMessageType.FILE_START
                            && fileStart.fileName().equals("workflow.txt")
                            && fileStart.fileSize() == 3
                            && fileChunk.type() == RemoteDesktopMessageType.FILE_CHUNK
                            && fileChunk.payload().length == 3
                            && fileEnd.type() == RemoteDesktopMessageType.FILE_END
                            && fileEnd.fileName().equals("workflow.txt"),
                    audio.type() == RemoteDesktopMessageType.AUDIO_FRAME
                            && audio.encoding().equals("pcm-s16le; sample-rate=48000; channels=2")
                            && audio.payload().length == 4);
        } catch (Exception error) {
            return new Result(false, false, false, false, false);
        }
    }

    public record Result(
            boolean screenFrameRoundTrip,
            boolean clipboardRoundTrip,
            boolean inputRoundTrip,
            boolean fileRoundTrip,
            boolean audioRoundTrip) {
        Result and(Result other) {
            if (other == null) {
                throw new IllegalArgumentException("other is required");
            }
            return new Result(
                    screenFrameRoundTrip && other.screenFrameRoundTrip,
                    clipboardRoundTrip && other.clipboardRoundTrip,
                    inputRoundTrip && other.inputRoundTrip,
                    fileRoundTrip && other.fileRoundTrip,
                    audioRoundTrip && other.audioRoundTrip);
        }

        boolean allPassed() {
            return screenFrameRoundTrip
                    && clipboardRoundTrip
                    && inputRoundTrip
                    && fileRoundTrip
                    && audioRoundTrip;
        }
    }
}
