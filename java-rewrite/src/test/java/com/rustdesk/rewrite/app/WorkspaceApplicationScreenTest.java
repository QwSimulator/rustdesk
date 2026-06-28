package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.config.DirectAccessSettings;
import com.rustdesk.rewrite.config.DirectAccessSettingsRepository;
import com.rustdesk.rewrite.net.TestSupport;
import com.rustdesk.rewrite.protocol.DirectSessionHandshake;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;
import com.rustdesk.rewrite.server.IncomingDirectSession;
import com.rustdesk.rewrite.server.IncomingDirectSessionRegistry;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.screen.ScreenFrame;
import com.rustdesk.rewrite.ui.UiDispatcher;
import com.rustdesk.rewrite.ui.WorkspacePanel;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

public final class WorkspaceApplicationScreenTest {
    public static void main(String[] args) throws Exception {
        selectingProfileStartsRemoteScreenReceiver();
        selectingProfileBindsRemoteInputSender();
        selectingProfileBindsRemoteFileSender();
        incomingDirectSessionStartsHostRunner();
        closeIncomingDirectSessionClosesHandleAndRefreshesPanel();
        hostSessionHandlerStartsRunner();
    }

    private static void selectingProfileBindsRemoteInputSender() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        WorkspaceApplication application = WorkspaceApplication.create(
                tempStore(),
                profile -> handle,
                disabledDirectAccessSettingsRepository(),
                InetAddress.getLoopbackAddress(),
                session -> {
                },
                UiDispatcher.immediate());
        try {
            application.initialize();

            application.panel().selectProfile("windows-vm-172-16-192-130");
            application.panel().dispatchRemoteKeyDown(65);

            waitFor(handle::hasSentFrames);
            RemoteDesktopMessage message = RemoteDesktopMessage.decode(handle.sentFrameAt(0));
            TestSupport.assertEquals(RemoteDesktopMessageType.INPUT_EVENT, message.type(), "input message type");
            TestSupport.assertEquals("key.down code=65", message.payloadText(), "input payload");
        } finally {
            application.close();
        }
    }

    private static void closeIncomingDirectSessionClosesHandleAndRefreshesPanel() throws Exception {
        IncomingDirectSessionRegistry registry = new IncomingDirectSessionRegistry();
        WorkspacePanel panel = new WorkspacePanel();
        QueuedHandle first = new QueuedHandle();
        QueuedHandle second = new QueuedHandle();
        registry.handle(new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("first", "First", "127.0.0.1:21118")),
                first));
        registry.handle(new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("second", "Second", "127.0.0.1:21118")),
                second));
        panel.showIncomingDirectSessionCount(registry.sessionCount());

        WorkspaceApplication.closeIncomingDirectSessionAt(1, registry, panel, UiDispatcher.immediate());

        TestSupport.assertTrue(first.isAlive(), "first incoming session still alive");
        TestSupport.assertFalse(second.isAlive(), "second incoming session closed");
        TestSupport.assertEquals(1, registry.sessionCount(), "incoming registry count");
        TestSupport.assertEquals("入站直连: 1", panel.incomingDirectSessionText(), "panel incoming count");
        TestSupport.assertEquals("已关闭入站直连 second", panel.statusText(), "closed incoming status");
    }

    private static void selectingProfileBindsRemoteFileSender() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        WorkspaceApplication application = WorkspaceApplication.create(
                tempStore(),
                profile -> handle,
                disabledDirectAccessSettingsRepository(),
                InetAddress.getLoopbackAddress(),
                session -> {
                },
                UiDispatcher.immediate());
        Path file = Files.createTempDirectory("rustdesk-java-app-file-send").resolve("send.txt");
        Files.writeString(file, "send me");
        try {
            application.initialize();

            application.panel().selectProfile("windows-vm-172-16-192-130");
            application.panel().sendRemoteFile(file);

            waitFor(() -> handle.sentFrameCount() >= 3);
            RemoteDesktopMessage start = RemoteDesktopMessage.decode(handle.sentFrameAt(0));
            RemoteDesktopMessage chunk = RemoteDesktopMessage.decode(handle.sentFrameAt(1));
            RemoteDesktopMessage end = RemoteDesktopMessage.decode(handle.sentFrameAt(2));
            TestSupport.assertEquals(RemoteDesktopMessageType.FILE_START, start.type(), "file start type");
            TestSupport.assertEquals("send.txt", start.fileName(), "file name");
            TestSupport.assertEquals(RemoteDesktopMessageType.FILE_CHUNK, chunk.type(), "file chunk type");
            TestSupport.assertEquals(RemoteDesktopMessageType.FILE_END, end.type(), "file end type");
        } finally {
            application.close();
        }
    }

    private static void hostSessionHandlerStartsRunner() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                handle);

        WorkspaceApplication.hostSessionHandler(
                () -> new ScreenFrame(1, 1, "raw-rgba", new byte[] {0, 0, (byte) 0xff, (byte) 0xff}),
                event -> {
                }).handle(session);

        waitFor(handle::hasSentFrames);
        RemoteDesktopMessage frame = RemoteDesktopMessage.decode(handle.sentFrameAt(0));
        TestSupport.assertEquals(1, frame.width(), "host frame width");
        TestSupport.assertBytesEquals(new byte[] {0, 0, (byte) 0xff, (byte) 0xff}, frame.payload(), "host frame payload");
    }

    private static void incomingDirectSessionStartsHostRunner() throws Exception {
        IncomingDirectSessionRegistry registry = new IncomingDirectSessionRegistry();
        WorkspacePanel panel = new WorkspacePanel();
        List<IncomingDirectSession> hostStarted = new ArrayList<>();
        List<IncomingDirectSession> observed = new ArrayList<>();
        IncomingDirectSession session = new IncomingDirectSession(
                DirectSessionHandshake.clientHello(WorkspaceProfile.direct("incoming", "Incoming", "127.0.0.1:21118")),
                new QueuedHandle());

        WorkspaceApplication.handleIncomingDirectSession(
                session,
                registry,
                panel,
                hostStarted::add,
                observed::add,
                UiDispatcher.immediate());

        TestSupport.assertEquals(1, registry.sessionCount(), "registry count");
        TestSupport.assertEquals("入站直连: 1", panel.incomingDirectSessionText(), "panel incoming count");
        TestSupport.assertEquals(List.of(session), hostStarted, "host runner sessions");
        TestSupport.assertEquals(List.of(session), observed, "observer sessions");
    }

    private static void selectingProfileStartsRemoteScreenReceiver() throws Exception {
        QueuedHandle handle = new QueuedHandle();
        handle.incoming.add(RemoteDesktopMessage.screenFrame(
                1,
                1,
                "raw-rgba",
                new byte[] {(byte) 0xff, 0, 0, (byte) 0xff}).encode());
        WorkspaceApplication application = WorkspaceApplication.create(
                tempStore(),
                profile -> handle,
                disabledDirectAccessSettingsRepository(),
                InetAddress.getLoopbackAddress(),
                session -> {
                },
                UiDispatcher.immediate());
        try {
            application.initialize();

            application.panel().selectProfile("windows-vm-172-16-192-130");

            waitForRemoteScreen(application.panel());
            TestSupport.assertEquals(1, application.panel().remoteScreenWidth(), "remote screen width");
            TestSupport.assertEquals(1, application.panel().remoteScreenHeight(), "remote screen height");
        } finally {
            application.close();
        }
    }

    private static Path tempStore() throws IOException {
        return Files.createTempDirectory("rustdesk-java-screen-app").resolve("profiles.properties");
    }

    private static DirectAccessSettingsRepository disabledDirectAccessSettingsRepository() {
        return new DirectAccessSettingsRepository() {
            private DirectAccessSettings settings = new DirectAccessSettings(false, DirectAccessSettings.DEFAULT_PORT);

            @Override
            public DirectAccessSettings load() {
                return settings;
            }

            @Override
            public void save(DirectAccessSettings settings) {
                this.settings = settings;
            }
        };
    }

    private static void waitForRemoteScreen(com.rustdesk.rewrite.ui.WorkspacePanel panel) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 1_000;
        while (System.currentTimeMillis() < deadline && panel.remoteScreenWidth() == 0) {
            Thread.sleep(10);
        }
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

    private static final class QueuedHandle implements RemoteSessionHandle {
        private final Queue<byte[]> incoming = new ArrayDeque<>();
        private final List<byte[]> sentFrames = new ArrayList<>();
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
        public synchronized void sendFrame(byte[] payload) {
            sentFrames.add(payload.clone());
        }

        private synchronized boolean hasSentFrames() {
            return !sentFrames.isEmpty();
        }

        private synchronized int sentFrameCount() {
            return sentFrames.size();
        }

        private synchronized byte[] sentFrameAt(int index) {
            return sentFrames.get(index).clone();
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
