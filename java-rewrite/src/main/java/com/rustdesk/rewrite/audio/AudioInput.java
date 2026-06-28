package com.rustdesk.rewrite.audio;

import java.io.IOException;

@FunctionalInterface
public interface AudioInput {
    AudioFrame capture() throws IOException;
}
