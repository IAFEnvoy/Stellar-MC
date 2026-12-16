package com.iafenvoy.stellar.api;

import com.iafenvoy.stellar.registry.StellarRegistries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

/**
 * Immutable renderer parameters, decoded on both sides. Return the registered codec instance.
 */
public interface BodyRendererType {
    Codec<BodyRendererType> CODEC = StellarRegistries.BODY_RENDERER.byNameCodec().dispatch(BodyRendererType::codec, codec -> codec);

    MapCodec<? extends BodyRendererType> codec();

    default int color() {
        return 0xddeaff;
    }

    default float intensity() {
        return .8f;
    }

    default boolean satellite() {
        return false;
    }

    default String phaseLight() {
        return null;
    }
}
