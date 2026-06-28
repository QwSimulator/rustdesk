package com.rustdesk.rewrite.workspace;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class WorkspaceProfiles {
    private WorkspaceProfiles() {
    }

    static void requireUniqueIds(List<WorkspaceProfile> profiles) {
        Set<String> ids = new LinkedHashSet<>();
        for (WorkspaceProfile profile : profiles) {
            if (!ids.add(profile.id())) {
                throw new IllegalArgumentException("duplicate workspace profile id: " + profile.id());
            }
        }
    }
}
