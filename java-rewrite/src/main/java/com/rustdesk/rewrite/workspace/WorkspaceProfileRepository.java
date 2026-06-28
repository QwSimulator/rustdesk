package com.rustdesk.rewrite.workspace;

import java.io.IOException;
import java.util.List;

public interface WorkspaceProfileRepository {
    List<WorkspaceProfile> load() throws IOException;

    void save(List<WorkspaceProfile> profiles) throws IOException;
}
