package com.iafenvoy.stellar.registry;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.api.BackgroundProcessor;
import com.iafenvoy.stellar.api.BodyRendererType;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

public final class StellarResourceKeys {
    public static final ResourceKey<Registry<MapCodec<? extends BackgroundProcessor>>> BACKGROUND_PROCESSOR = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "background_processor"));
    public static final ResourceKey<Registry<MapCodec<? extends BodyRendererType>>> BODY_RENDERER = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "body_renderer"));
}
