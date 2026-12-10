package com.flexurloot.compat;

import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

public final class CobblemonCompat {
    private static final DefaultArtifactVersion MIN_VERSION = new DefaultArtifactVersion("1.8.4");

    private CobblemonCompat() {
    }

    public static boolean isAvailable() {
        return ModList.get().getModContainerById("cobblemon")
                .map(container -> container.getModInfo().getVersion().toString())
                .map(version -> new DefaultArtifactVersion(version.split("\\+", 2)[0]))
                .filter(version -> version.compareTo(MIN_VERSION) >= 0)
                .isPresent();
    }
}
