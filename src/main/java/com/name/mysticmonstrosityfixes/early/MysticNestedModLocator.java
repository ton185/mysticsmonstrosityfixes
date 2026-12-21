package com.name.mysticmonstrosityfixes.early;

import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.moddiscovery.AbstractJarFileModLocator;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.CRC32;

/**
 * Loads the actual Forge mod jar that is nested inside the single-file MMFixes distribution.
 * <p>
 * Forge excludes a mods-folder jar from normal mod discovery as soon as its module provides a
 * ModLauncher discovery service, such as the early-window service in this jar. This locator is
 * registered as an {@code IModLocator} in the same jar and hands Forge the nested mod jar instead,
 * keeping the mixin configs and all other mod content loadable while the early service still runs
 * before Forge's mod discovery.
 */
public final class MysticNestedModLocator extends AbstractJarFileModLocator {
    private static final Logger LOGGER = LogManager.getLogger("mysticmonstrosityfixes");
    private static final String NESTED_JAR = "META-INF/jars/mysticmonstrosityfixes-mod.jar";

    @Override
    public Stream<Path> scanCandidates() {
        try {
            byte[] data = readNestedJar();
            CRC32 crc = new CRC32();
            crc.update(data);
            Path directory = FMLPaths.GAMEDIR.get().resolve(".mysticmonstrosityfixes");
            Path target = directory.resolve(
                    "mysticmonstrosityfixes-mod-" + Long.toHexString(crc.getValue()) + ".jar");
            if (!Files.isRegularFile(target) || Files.size(target) != data.length) {
                Files.createDirectories(directory);
                Files.write(target, data);
            }
            try (Stream<Path> old = Files.list(directory)) {
                old.filter(path -> path.getFileName().toString().endsWith(".jar") && !path.equals(target))
                        .forEach(MysticNestedModLocator::deleteQuietly);
            }
            return Stream.of(target);
        } catch (Throwable throwable) {
            LOGGER.error("Could not unpack the Mystic Monstrosity Fixes mod jar; its mixin fixes stay off",
                    throwable);
            return Stream.empty();
        }
    }

    private static byte[] readNestedJar() throws Exception {
        try (InputStream stream = MysticNestedModLocator.class.getResourceAsStream("/" + NESTED_JAR)) {
            if (stream != null) {
                return stream.readAllBytes();
            }
        }
        URI location = MysticNestedModLocator.class.getProtectionDomain().getCodeSource().getLocation().toURI();
        return Files.readAllBytes(Path.of(location).resolve(NESTED_JAR));
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (Exception ignored) {
        }
    }

    @Override
    public String name() {
        return "mysticmonstrosityfixes";
    }

    @Override
    public void initArguments(Map<String, ?> arguments) {
    }
}
