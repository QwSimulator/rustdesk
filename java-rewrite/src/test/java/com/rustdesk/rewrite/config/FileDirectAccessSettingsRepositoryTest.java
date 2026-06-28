package com.rustdesk.rewrite.config;

import com.rustdesk.rewrite.net.TestSupport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.List;
import java.util.Set;

public final class FileDirectAccessSettingsRepositoryTest {
    public static void main(String[] args) throws IOException {
        missingStoreDefaultsToDisabledDirectAccessOnRustDeskPort();
        savedSettingsUseRustDeskOptionKeys();
        savedAllowedProfileIdsRoundTrip();
        invalidStoredPortFallsBackToRustDeskDirectPort();
        outOfRangeSettingsPortFallsBackToRustDeskDirectPort();
        outOfRangeStoredPortFallsBackToRustDeskDirectPort();
        settingsRejectAccessTokenLineBreaks();
        saveReplacesReadOnlyExistingStoreWhenDirectoryIsWritable();
    }

    private static void missingStoreDefaultsToDisabledDirectAccessOnRustDeskPort() throws IOException {
        FileDirectAccessSettingsRepository repository = new FileDirectAccessSettingsRepository(tempStore());

        DirectAccessSettings settings = repository.load();

        TestSupport.assertFalse(settings.enabled(), "direct access disabled by default");
        TestSupport.assertEquals(21118, settings.port(), "default direct access port");
    }

    private static void savedSettingsUseRustDeskOptionKeys() throws IOException {
        Path store = tempStore();
        FileDirectAccessSettingsRepository repository = new FileDirectAccessSettingsRepository(store);

        repository.save(new DirectAccessSettings(true, 22000, "secret-code"));

        String content = Files.readString(store);
        TestSupport.assertTrue(content.contains("direct-server=true"), "direct server key");
        TestSupport.assertTrue(content.contains("direct-access-port=22000"), "direct access port key");
        TestSupport.assertTrue(content.contains("direct-access-token=secret-code"), "direct access token key");
        DirectAccessSettings settings = repository.load();
        TestSupport.assertTrue(settings.enabled(), "saved direct access enabled");
        TestSupport.assertEquals(22000, settings.port(), "saved direct access port");
        TestSupport.assertEquals("secret-code", settings.accessToken(), "saved direct access token");
    }

    private static void savedAllowedProfileIdsRoundTrip() throws IOException {
        Path store = tempStore();
        FileDirectAccessSettingsRepository repository = new FileDirectAccessSettingsRepository(store);

        repository.save(new DirectAccessSettings(true, 22000, "secret-code", List.of("office-host", "lab-host")));

        String content = Files.readString(store);
        TestSupport.assertTrue(
                content.contains("direct-access-allowed-profile-ids=office-host,lab-host"),
                "allowed profile ids key");
        DirectAccessSettings settings = repository.load();
        TestSupport.assertEquals(List.of("office-host", "lab-host"), settings.allowedProfileIds(), "allowed profile ids");
    }

    private static void invalidStoredPortFallsBackToRustDeskDirectPort() throws IOException {
        Path store = tempStore();
        Files.createDirectories(store.getParent());
        Files.writeString(store, "direct-server=true\ndirect-access-port=-7\n");
        FileDirectAccessSettingsRepository repository = new FileDirectAccessSettingsRepository(store);

        DirectAccessSettings settings = repository.load();

        TestSupport.assertTrue(settings.enabled(), "direct access enabled");
        TestSupport.assertEquals(21118, settings.port(), "fallback direct access port");
    }

    private static void outOfRangeSettingsPortFallsBackToRustDeskDirectPort() {
        DirectAccessSettings settings = new DirectAccessSettings(true, 70000);

        TestSupport.assertEquals(21118, settings.port(), "fallback direct access port");
    }

    private static void outOfRangeStoredPortFallsBackToRustDeskDirectPort() throws IOException {
        Path store = tempStore();
        Files.createDirectories(store.getParent());
        Files.writeString(store, "direct-server=true\ndirect-access-port=70000\n");
        FileDirectAccessSettingsRepository repository = new FileDirectAccessSettingsRepository(store);

        DirectAccessSettings settings = repository.load();

        TestSupport.assertTrue(settings.enabled(), "direct access enabled");
        TestSupport.assertEquals(21118, settings.port(), "fallback direct access port");
    }

    private static void settingsRejectAccessTokenLineBreaks() {
        TestSupport.assertThrows(
                IllegalArgumentException.class,
                () -> new DirectAccessSettings(true, 22000, "secret\naccess-token=evil"),
                "direct access token line break");
    }

    private static void saveReplacesReadOnlyExistingStoreWhenDirectoryIsWritable() throws IOException {
        Path store = tempStore();
        FileDirectAccessSettingsRepository repository = new FileDirectAccessSettingsRepository(store);
        repository.save(new DirectAccessSettings(false, 21118));
        Files.setPosixFilePermissions(store, Set.of(PosixFilePermission.OWNER_READ));

        repository.save(new DirectAccessSettings(true, 22000, "secret-code"));

        DirectAccessSettings settings = repository.load();
        TestSupport.assertTrue(settings.enabled(), "direct access enabled after replace");
        TestSupport.assertEquals(22000, settings.port(), "direct access port after replace");
        TestSupport.assertEquals("secret-code", settings.accessToken(), "direct access token after replace");
        TestSupport.assertFalse(Files.exists(store.resolveSibling(store.getFileName() + ".tmp")), "temporary settings store removed");
    }

    private static Path tempStore() throws IOException {
        Path dir = Files.createTempDirectory("rustdesk-java-config");
        return dir.resolve("options.properties");
    }
}
