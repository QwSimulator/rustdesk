package com.rustdesk.rewrite.input;

import com.rustdesk.rewrite.protocol.RemoteDesktopMessage;
import com.rustdesk.rewrite.protocol.RemoteDesktopMessageType;

import java.io.IOException;

public final class RemoteInputEventHandler {
    private final RemoteInputController controller;

    public RemoteInputEventHandler(RemoteInputController controller) {
        if (controller == null) {
            throw new IllegalArgumentException("controller is required");
        }
        this.controller = controller;
    }

    public void handle(RemoteDesktopMessage message) throws IOException {
        if (message == null) {
            throw new IllegalArgumentException("message is required");
        }
        if (message.type() != RemoteDesktopMessageType.INPUT_EVENT) {
            throw new IOException("remote desktop message is not an input event");
        }
        controller.apply(RemoteInputEvent.parse(message.payloadText()));
    }
}
