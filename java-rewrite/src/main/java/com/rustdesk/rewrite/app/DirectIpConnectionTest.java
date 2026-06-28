package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.session.DirectTcpSessionStarter;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

public final class DirectIpConnectionTest implements DirectSelfTestRunner {
    private static final String PROFILE_ID = "direct-connection-test";

    private final String target;
    private final String accessToken;

    public DirectIpConnectionTest(String target, String accessToken) {
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("target is required");
        }
        this.target = target.trim();
        this.accessToken = accessToken == null ? "" : accessToken.trim();
    }

    @Override
    public void run() {
        runConnectionTest();
    }

    public Result runConnectionTest() {
        DirectTcpSessionStarter starter = new DirectTcpSessionStarter(3_000);
        WorkspaceProfile profile = WorkspaceProfile.direct(
                PROFILE_ID,
                "Direct Connection Test",
                target,
                accessToken);
        RemoteSessionHandle handle = starter.start(profile);
        try {
            return new Result(target, handle.isAlive());
        } finally {
            handle.close();
        }
    }

    public record Result(String target, boolean connected) {
        public Result {
            if (target == null || target.isBlank()) {
                throw new IllegalArgumentException("target is required");
            }
        }
    }
}
