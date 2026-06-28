package com.rustdesk.rewrite.workspace;

import com.rustdesk.rewrite.session.ActiveRemoteSession;
import com.rustdesk.rewrite.session.RemoteSessionCoordinator;
import com.rustdesk.rewrite.session.RemoteSessionStarter;

import java.io.IOException;
import java.util.List;

public final class WorkspaceApplicationService implements AutoCloseable {
    private final WorkspaceProfileRepository repository;
    private final RemoteSessionCoordinator sessionCoordinator;

    public WorkspaceApplicationService(WorkspaceProfileRepository repository, RemoteSessionStarter starter) {
        if (repository == null) {
            throw new IllegalArgumentException("repository is required");
        }
        this.repository = repository;
        this.sessionCoordinator = new RemoteSessionCoordinator(starter);
    }

    public List<WorkspaceProfile> loadProfiles() throws IOException {
        List<WorkspaceProfile> profiles = repository.load();
        WorkspaceProfiles.requireUniqueIds(profiles);
        return profiles;
    }

    public List<WorkspaceProfile> saveProfile(WorkspaceProfile profile) throws IOException {
        if (profile == null) {
            throw new IllegalArgumentException("profile is required");
        }
        List<WorkspaceProfile> current = loadProfiles();
        java.util.ArrayList<WorkspaceProfile> updated = new java.util.ArrayList<>(current);
        for (int index = 0; index < updated.size(); index++) {
            if (updated.get(index).id().equals(profile.id())) {
                if (!updated.get(index).equals(profile)) {
                    sessionCoordinator.close(profile.id());
                }
                updated.set(index, profile);
                List<WorkspaceProfile> profiles = List.copyOf(updated);
                repository.save(profiles);
                return profiles;
            }
        }
        updated.add(profile);
        List<WorkspaceProfile> profiles = List.copyOf(updated);
        repository.save(profiles);
        return profiles;
    }

    public List<WorkspaceProfile> deleteProfile(String profileId) throws IOException {
        String requestedId = requireProfileId(profileId);
        List<WorkspaceProfile> current = loadProfiles();
        java.util.ArrayList<WorkspaceProfile> updated = new java.util.ArrayList<>(current);
        for (int index = 0; index < updated.size(); index++) {
            if (updated.get(index).id().equals(requestedId)) {
                sessionCoordinator.close(requestedId);
                updated.remove(index);
                List<WorkspaceProfile> profiles = List.copyOf(updated);
                repository.save(profiles);
                return profiles;
            }
        }
        throw new IllegalArgumentException("unknown workspace profile: " + requestedId);
    }

    public ActiveRemoteSession open(String profileId) throws IOException {
        WorkspaceProfile profile = findProfile(profileId);
        return sessionCoordinator.open(profile);
    }

    public boolean closeSession(String profileId) {
        return sessionCoordinator.close(profileId);
    }

    @Override
    public void close() {
        sessionCoordinator.close();
    }

    private WorkspaceProfile findProfile(String profileId) throws IOException {
        String requestedId = requireProfileId(profileId);
        for (WorkspaceProfile profile : loadProfiles()) {
            if (profile.id().equals(requestedId)) {
                return profile;
            }
        }
        throw new IllegalArgumentException("unknown workspace profile: " + requestedId);
    }

    private static String requireProfileId(String profileId) {
        if (profileId == null || profileId.trim().isBlank()) {
            throw new IllegalArgumentException("profileId is required");
        }
        return profileId.trim();
    }

}
