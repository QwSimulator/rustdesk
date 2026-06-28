package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.server.DirectAccessServer;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;

import java.io.IOException;
import java.net.InetAddress;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

public final class DirectIpWorkflowHost implements DirectSelfTestRunner {
    private final InetAddress bindAddress;
    private final int port;
    private final String accessToken;
    private final long timeoutMillis;

    public DirectIpWorkflowHost(InetAddress bindAddress, int port, String accessToken, long timeoutMillis) {
        if (bindAddress == null) {
            throw new IllegalArgumentException("bindAddress is required");
        }
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("port is out of range");
        }
        if (timeoutMillis < 1) {
            throw new IllegalArgumentException("timeoutMillis must be positive");
        }
        this.bindAddress = bindAddress;
        this.port = port;
        this.accessToken = accessToken == null ? "" : accessToken.trim();
        this.timeoutMillis = timeoutMillis;
    }

    @Override
    public void run() throws Exception {
        try (RunningHost host = start()) {
            DirectIpWorkflowSelfTest.Result result = host.awaitResult();
            if (!result.allPassed()) {
                throw new IllegalStateException("Direct IP workflow host failed");
            }
        }
    }

    public RunningHost start() throws IOException {
        ArrayBlockingQueue<DirectIpWorkflowSelfTest.Result> results = new ArrayBlockingQueue<>(1);
        DirectAccessServer server = DirectAccessServer.start(
                bindAddress,
                port,
                accessToken,
                session -> results.offer(DirectIpWorkflowSelfTest.runHostWorkflow(
                        new RemoteDesktopChannel(session.handle()))));
        return new RunningHost(server, results, timeoutMillis);
    }

    public static final class RunningHost implements AutoCloseable {
        private final DirectAccessServer server;
        private final ArrayBlockingQueue<DirectIpWorkflowSelfTest.Result> results;
        private final long timeoutMillis;

        private RunningHost(
                DirectAccessServer server,
                ArrayBlockingQueue<DirectIpWorkflowSelfTest.Result> results,
                long timeoutMillis) {
            this.server = server;
            this.results = results;
            this.timeoutMillis = timeoutMillis;
        }

        public int port() {
            return server.port();
        }

        public DirectIpWorkflowSelfTest.Result awaitResult() throws InterruptedException {
            DirectIpWorkflowSelfTest.Result result = results.poll(timeoutMillis, TimeUnit.MILLISECONDS);
            if (result == null) {
                throw new IllegalStateException("Direct IP workflow host timed out waiting for a client");
            }
            return result;
        }

        @Override
        public void close() throws Exception {
            server.close();
        }
    }
}
