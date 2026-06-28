package com.rustdesk.rewrite.app;

import com.rustdesk.rewrite.session.DirectTcpSessionStarter;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;
import com.rustdesk.rewrite.session.RemoteSessionHandle;
import com.rustdesk.rewrite.workspace.WorkspaceProfile;

public final class DirectIpWorkflowClient implements DirectSelfTestRunner {
    private static final String PROFILE_ID = "direct-workflow-client";

    private final String target;
    private final String accessToken;

    public DirectIpWorkflowClient(String target, String accessToken) {
        if (target == null || target.isBlank()) {
            throw new IllegalArgumentException("target is required");
        }
        this.target = target.trim();
        this.accessToken = accessToken == null ? "" : accessToken.trim();
    }

    @Override
    public void run() throws Exception {
        DirectIpWorkflowSelfTest.Result result = runWorkflow();
        if (!result.allPassed()) {
            throw new IllegalStateException("Direct IP workflow client failed");
        }
    }

    public DirectIpWorkflowSelfTest.Result runWorkflow() throws Exception {
        DirectTcpSessionStarter starter = new DirectTcpSessionStarter(3_000);
        RemoteSessionHandle handle = starter.start(WorkspaceProfile.direct(
                PROFILE_ID,
                "Direct Workflow Client",
                target,
                accessToken));
        try {
            return DirectIpWorkflowSelfTest.runClientWorkflow(new RemoteDesktopChannel(handle));
        } finally {
            handle.close();
        }
    }
}
