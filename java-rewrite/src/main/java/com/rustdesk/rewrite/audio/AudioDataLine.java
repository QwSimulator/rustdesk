package com.rustdesk.rewrite.audio;

public interface AudioDataLine extends AutoCloseable {
    void start();

    int read(byte[] buffer, int offset, int length);

    int write(byte[] buffer, int offset, int length);

    @Override
    void close();
}
