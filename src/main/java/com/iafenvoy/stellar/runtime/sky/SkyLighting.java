package com.iafenvoy.stellar.runtime.sky;

import com.iafenvoy.stellar.network.payload.SkyS2CPayload;
import net.minecraft.world.level.Level;

public final class SkyLighting {
    private SkyLighting() {
    }

    public static volatile SkyS2CPayload clientFrame;

    public static int ticks(Level level) {
        String dimension = level.dimension().identifier().toString();
        if (!level.isClientSide()) return SkyServer.lightTicks(dimension);
        SkyS2CPayload sky = clientFrame;
        return sky != null && sky.enabled() && dimension.equals(sky.dimension()) ? sky.lightTicks() : -1;
    }
}
