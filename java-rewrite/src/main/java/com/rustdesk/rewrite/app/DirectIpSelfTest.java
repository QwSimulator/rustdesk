package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.server.DirectAccessServer;
import com.rustdesk.rewrite.server.IncomingDirectSession;
import com.rustdesk.rewrite.session.DirectTcpSessionStarter;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.io.IOException;
import java.net.InetAddress;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

public final class DirectIpSelfTest implements DirectSelfTestRunner {
    private static final String PROFILE_ID = "direct-self-test";

    @Override
    public void run() throws Exception {
        runLoopback();
    }

    public Result runLoopback() throws Exception {
        ArrayBlockingQueue<IncomingDirectSession> sessions = new ArrayBlockingQueue<>(1);
        try (DirectAccessServer server = DirectAccessServer.start(
                InetAddress.getLoopbackAddress(),
                0,
                sessions::offer)) {
            DirectTcpSessionStarter starter = new DirectTcpSessionStarter(1_000);
            RemoteSessionHandle client = starter.start(WorkspaceProfile.direct(
                    PROFILE_ID,
                    "Direct Self Test",
                    "127.0.0.1:" + server.port()));
            IncomingDirectSession incoming = sessions.poll(1, TimeUnit.SECONDS);
            if (incoming == null) {
                client.close();
                throw new IOException("Direct IP self-test did not reach host session handler");
            }
            try {
                boolean clientConnected = client.isAlive();
                boolean hostAccepted = incoming.clientHelloData().profileId().equals(PROFILE_ID);
                return new Result(PROFILE_ID, server.port(), clientConnected, hostAccepted);
            } finally {
                client.close();
                incoming.handle().close();
            }
        }
    }

    public record Result(String profileId, int port, boolean clientConnected, boolean hostAccepted) {
        public Result {
            if (profileId == null || profileId.isBlank()) {
                throw new IllegalArgumentException("profileId is required");
            }
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("port is out of range");
            }
        }
    }
}
