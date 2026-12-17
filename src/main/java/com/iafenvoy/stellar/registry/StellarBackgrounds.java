package com.iafenvoy.stellar.registry;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.api.BackgroundProcessor;
import com.iafenvoy.stellar.data.background.MilkyWayBackground;
import com.iafenvoy.stellar.data.background.RandomStarsBackground;
import com.iafenvoy.stellar.data.background.StarCatalogBackground;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class StellarBackgrounds {
    public static final DeferredRegister<MapCodec<? extends BackgroundProcessor>> REGISTRY = DeferredRegister.create(StellarResourceKeys.BACKGROUND_PROCESSOR, Stellar.MOD_ID);

    static {
        REGISTRY.register("random_stars", () -> RandomStarsBackground.CODEC);
        REGISTRY.register("milky_way", () -> MilkyWayBackground.CODEC);
        REGISTRY.register("star_catalog", () -> StarCatalogBackground.CODEC);
    }
}
