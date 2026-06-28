package com.rustdesk.rewrite.audio;

import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.session.RemoteDesktopChannel;

import java.io.IOException;

public final class RemoteAudioSender {
    private final AudioInput input;
    private final RemoteDesktopChannel channel;

    public RemoteAudioSender(AudioInput input, RemoteDesktopChannel channel) {
        if (input == null) {
            throw new IllegalArgumentException("input is required");
        }
        if (channel == null) {
            throw new IllegalArgumentException("channel is required");
        }
        this.input = input;
        this.channel = channel;
    }

    public boolean publishNextFrame() throws IOException {
        AudioFrame frame = input.capture();
        if (frame == null) {
            return false;
        }
        channel.send(RemoteDesktopMessage.audioFrame(frame.encoding(), frame.payload()));
        return true;
    }
}
