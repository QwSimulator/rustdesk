package com.rustdesk.rewrite.clipboard;

import java.io.IOException;

@FunctionalInterface
public interface LocalClipboard {
    void setText(String text) throws IOException;
}
