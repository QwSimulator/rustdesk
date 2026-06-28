package com.rustdesk.rewrite.session;

import com.rustdesk.rewrite.workspace.WorkspaceProfile;

public interface RemoteSessionStarter {
    RemoteSessionHandle start(WorkspaceProfile profile);
}
