package com.rustdesk.rewrite.config;

import java.io.IOException;

public interface DirectAccessSettingsRepository {
    DirectAccessSettings load() throws IOException;

    void save(DirectAccessSettings settings) throws IOException;
}
