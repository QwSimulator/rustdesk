package com.rustdesk.rewrite.input;

import java.io.IOException;

@FunctionalInterface
public interface RemoteInputController {
    void apply(RemoteInputEvent event) throws IOException;
}
