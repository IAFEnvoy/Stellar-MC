package com.iafenvoy.stellar.registry;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.api.BodyRendererType;
import com.iafenvoy.stellar.data.body.*;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class StellarBodyRenderers {
    public static final DeferredRegister<MapCodec<? extends BodyRendererType>> REGISTRY = DeferredRegister.create(StellarResourceKeys.BODY_RENDERER, Stellar.MOD_ID);

    static {
        REGISTRY.register("planet", () -> PlanetBodyRenderer.CODEC);
        REGISTRY.register("satellite", () -> SatelliteBodyRenderer.CODEC);
        REGISTRY.register("corona", () -> CoronaBodyRenderer.CODEC);
        REGISTRY.register("moon", () -> MoonBodyRenderer.CODEC);
        REGISTRY.register("black_hole", () -> BlackHoleBodyRenderer.CODEC);
    }
}
