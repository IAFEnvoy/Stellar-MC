package com.iafenvoy.stellar.api;

import com.iafenvoy.stellar.runtime.sky.SkyServer;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;

/**
 * Read-only integration entry point. No simulation step or chunk access is performed.
 */
public final class StellarApi {
    private StellarApi() {
    }

    /**
     * Call on the server thread. Empty before startup, after shutdown or for an unmanaged dimension.
     */
    public static Optional<SkySnapshot> sky(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Query Stellar on the server thread");
        return Optional.ofNullable(SkyServer.snapshot(level));
    }
}
