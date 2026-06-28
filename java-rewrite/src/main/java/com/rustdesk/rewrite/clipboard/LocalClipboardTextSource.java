package com.rustdesk.rewrite.clipboard;

import java.io.IOException;
import java.util.Optional;

@FunctionalInterface
public interface LocalClipboardTextSource {
    Optional<String> text() throws IOException;
}
