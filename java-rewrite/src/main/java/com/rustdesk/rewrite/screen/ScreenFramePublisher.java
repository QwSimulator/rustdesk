package com.rustdesk.rewrite.screen;

import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;

import java.io.IOException;

public final class ScreenFramePublisher {
    private final ScreenCaptureSource source;
    private final RemoteDesktopChannel channel;

    public ScreenFramePublisher(ScreenCaptureSource source, RemoteDesktopChannel channel) {
        if (source == null) {
            throw new IllegalArgumentException("source is required");
        }
        if (channel == null) {
            throw new IllegalArgumentException("channel is required");
        }
        this.source = source;
        this.channel = channel;
    }

    public void publishNextFrame() throws IOException {
        ScreenFrame frame = source.capture();
        channel.send(RemoteDesktopMessage.screenFrame(
                frame.width(),
                frame.height(),
                frame.encoding(),
                frame.pixels()));
    }
}
