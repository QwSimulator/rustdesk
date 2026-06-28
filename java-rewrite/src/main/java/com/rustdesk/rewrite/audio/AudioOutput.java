package com.rustdesk.rewrite.audio;

import java.io.IOException;

@FunctionalInterface
public interface AudioOutput {
    void play(AudioFrame frame) throws IOException;
}
