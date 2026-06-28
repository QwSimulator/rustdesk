package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.workspace.WorkspaceProfile;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class RemoteSessionCoordinator implements AutoCloseable {
    private final RemoteSessionStarter starter;
    private final Map<String, ActiveRemoteSession> activeSessions = new LinkedHashMap<>();

    public RemoteSessionCoordinator(RemoteSessionStarter starter) {
        if (starter == null) {
            throw new IllegalArgumentException("starter is required");
        }
        this.starter = starter;
    }

    public ActiveRemoteSession open(WorkspaceProfile profile) {
        ActiveRemoteSession existing = activeSessions.get(profile.id());
        if (existing != null && existing.isAlive()) {
            return existing;
        }
        if (existing != null) {
            activeSessions.remove(profile.id());
        }

        ActiveRemoteSession session = new ActiveRemoteSession(profile, starter.start(profile));
        activeSessions.put(profile.id(), session);
        return session;
    }

    public Map<String, ActiveRemoteSession> activeSessions() {
        return Collections.unmodifiableMap(activeSessions);
    }

    public boolean close(String profileId) {
        if (profileId == null || profileId.trim().isBlank()) {
            throw new IllegalArgumentException("profileId is required");
        }
        ActiveRemoteSession session = activeSessions.remove(profileId.trim());
        if (session == null) {
            return false;
        }
        session.handle().close();
        return true;
    }

    @Override
    public void close() {
        for (ActiveRemoteSession session : activeSessions.values()) {
            session.handle().close();
        }
        activeSessions.clear();
    }
}
