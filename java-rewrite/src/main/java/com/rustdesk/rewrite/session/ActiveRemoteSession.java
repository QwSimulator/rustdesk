package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.workspace.WorkspaceProfile;

public record ActiveRemoteSession(WorkspaceProfile profile, RemoteSessionHandle handle) {
    public ActiveRemoteSession {
        if (profile == null) {
            throw new IllegalArgumentException("profile is required");
        }
        if (handle == null) {
            throw new IllegalArgumentException("handle is required");
        }
    }

    public String connectionTarget() {
        return profile.connectionTarget();
    }

    public boolean isAlive() {
        return handle.isAlive();
    }
}
