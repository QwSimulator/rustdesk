package com.rustdesk.rewrite.workspace;

import java.util.List;

public final class DefaultWorkspaceProfiles {
    private DefaultWorkspaceProfiles() {
    }

    public static List<WorkspaceProfile> enterpriseWechatTargets() {
        return List.of(
                WorkspaceProfile.direct(
                        "windows-vm-172-16-192-130",
                        "Windows VM 130",
                        "172.16.192.130"),
                WorkspaceProfile.direct(
                        "windows-vm-172-16-192-131",
                        "Windows VM 131",
                        "172.16.192.131"));
    }
}
