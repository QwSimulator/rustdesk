package com.rustdesk.rewrite.ui;

import com.rustdesk.rewrite.session.RemoteDesktopChannel;

import java.io.IOException;

public final class RemoteScreenReceiver {
    private final RemoteDesktopChannel channel;
    private final WorkspacePanel panel;

    public RemoteScreenReceiver(RemoteDesktopChannel channel, WorkspacePanel panel) {
        if (channel == null) {
            throw new IllegalArgumentException("channel is required");
        }
        if (panel == null) {
            throw new IllegalArgumentException("panel is required");
        }
        this.channel = channel;
        this.panel = panel;
    }

    public void receiveNext() throws IOException {
        panel.showRemoteFrame(channel.receive());
    }
}
