package com.iafenvoy.stellar.data.stars;

import com.iafenvoy.stellar.Stellar;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class StarCatalogFiles {
    private static final String DEFAULT_CATALOG = "stars_0_0v0_21.cat";

    private StarCatalogFiles() {
    }

    public static Path directory() {
        return FMLPaths.CONFIGDIR.get().resolve(Stellar.MOD_ID).resolve("stars");
    }

    public static void installDefaults() {
        installDefaults(directory());
    }

    public static void installDefaults(Path directory) {
        Path installed = directory.resolve(".defaults-installed");
        try {
            Files.createDirectories(directory);
            if (Files.exists(installed)) return;
            copyDefault(directory, DEFAULT_CATALOG);
            copyDefault(directory, "README.md");
            Files.writeString(installed, "1\n");
        } catch (IOException e) {
            Stellar.LOGGER.error("Cannot install default star catalog in {}", directory, e);
        }
    }

    private static void copyDefault(Path directory, String name) throws IOException {
        Path target = directory.resolve(name);
        if (Files.exists(target)) return;
        Path temporary = Files.createTempFile(directory, name, ".tmp");
        try (InputStream resource = StarCatalogFiles.class.getResourceAsStream("/defaults/stars/" + name)) {
            if (resource == null) throw new IOException("Missing bundled star catalog resource: " + name);
            try (OutputStream output = Files.newOutputStream(temporary)) {
                resource.transferTo(output);
            }
            Files.move(temporary, target);
        } catch (FileAlreadyExistsException ignored) {
            // Another instance using the same directory has already installed this file.
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
