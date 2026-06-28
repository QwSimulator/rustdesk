package com.rustdesk.rewrite.screen;

import java.io.IOException;

@FunctionalInterface
public interface ScreenCaptureSource {
    ScreenFrame capture() throws IOException;
}
