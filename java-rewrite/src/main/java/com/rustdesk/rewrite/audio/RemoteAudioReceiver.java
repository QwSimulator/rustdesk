package com.rustdesk.rewrite.audio;

import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;

import java.io.IOException;

public final class RemoteAudioReceiver {
    private final AudioOutput output;

    public RemoteAudioReceiver(AudioOutput output) {
        if (output == null) {
            throw new IllegalArgumentException("output is required");
        }
        this.output = output;
    }

    public void handle(RemoteDesktopMessage message) throws IOException {
        if (message == null) {
            throw new IllegalArgumentException("message is required");
        }
        if (message.type() != RemoteDesktopMessageType.AUDIO_FRAME) {
            throw new IOException("remote desktop message is not audio frame");
        }
        output.play(new AudioFrame(message.encoding(), message.payload()));
    }
}
