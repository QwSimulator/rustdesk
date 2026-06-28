package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.session.ActiveRemoteSession;
import com.rustdesk.rewrite.workspace.WorkspaceApplicationService;

import java.io.IOException;
import java.util.function.Consumer;

public final class WorkspaceController {
    private final WorkspacePanel panel;
    private final WorkspaceApplicationService service;
    private final Consumer<ActiveRemoteSession> sessionStartedAction;

    public WorkspaceController(WorkspacePanel panel, WorkspaceApplicationService service) {
        this(panel, service, session -> {
        });
    }

    public WorkspaceController(
            WorkspacePanel panel,
            WorkspaceApplicationService service,
            Consumer<ActiveRemoteSession> sessionStartedAction) {
        if (panel == null) {
            throw new IllegalArgumentException("panel is required");
        }
        if (service == null) {
            throw new IllegalArgumentException("service is required");
        }
        if (sessionStartedAction == null) {
            throw new IllegalArgumentException("sessionStartedAction is required");
        }
        this.panel = panel;
        this.service = service;
        this.sessionStartedAction = sessionStartedAction;
    }

    public void initialize() throws IOException {
        panel.setProfiles(service.loadProfiles());
        panel.setOpenProfileAction(this::openProfile);
        panel.setWorkspaceProfileAction(this::saveProfile);
        panel.setWorkspaceProfileDeleteAction(this::deleteProfile);
        panel.setWorkspaceProfileDisconnectAction(this::disconnectProfile);
    }

    private void saveProfile(com.rustdesk.rewrite.workspace.WorkspaceProfile profile) {
        try {
            panel.setProfiles(service.saveProfile(profile));
            panel.showWorkspaceProfile(profile);
            panel.showProfileSaved(profile);
        } catch (IOException error) {
            panel.showError("保存远程桌面失败: " + error.getMessage());
        } catch (IllegalArgumentException error) {
            panel.showError("远程桌面配置无效: " + error.getMessage());
        }
    }

    private void deleteProfile(String profileId) {
        try {
            panel.setProfiles(service.deleteProfile(profileId));
            panel.showProfileDeleted(profileId);
        } catch (IOException error) {
            panel.showError("删除远程桌面失败: " + error.getMessage());
        } catch (IllegalArgumentException error) {
            panel.showError("远程桌面配置无效: " + error.getMessage());
        }
    }

    private void disconnectProfile(String profileId) {
        try {
            if (service.closeSession(profileId)) {
                panel.showProfileDisconnected(profileId);
            } else {
                panel.showNoActiveProfileSession(profileId);
            }
        } catch (IllegalArgumentException error) {
            panel.showError("远程桌面配置无效: " + error.getMessage());
        }
    }

    private void openProfile(String profileId) {
        try {
            ActiveRemoteSession session = service.open(profileId);
            sessionStartedAction.accept(session);
            panel.showConnected(session);
        } catch (IOException error) {
            panel.showError("打开远程桌面失败: " + error.getMessage());
        } catch (IllegalStateException error) {
            closeFailedSession(profileId);
            panel.showError("打开远程桌面失败: " + error.getMessage());
        }
    }

    private void closeFailedSession(String profileId) {
        try {
            service.closeSession(profileId);
        } catch (IllegalArgumentException ignored) {
        }
    }
}
