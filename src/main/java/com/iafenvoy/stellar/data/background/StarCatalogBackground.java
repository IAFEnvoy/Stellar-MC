package com.iafenvoy.stellar.data.background;

import com.iafenvoy.stellar.api.BackgroundProcessor;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record StarCatalogBackground(float brightness) implements BackgroundProcessor {
    public static final MapCodec<StarCatalogBackground> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 2).optionalFieldOf("brightness", 1f).forGetter(StarCatalogBackground::brightness)
    ).apply(i, StarCatalogBackground::new));

    @Override
    public MapCodec<StarCatalogBackground> codec() {
        return CODEC;
    }

    @Override
    public Layer prepare(long seed) {
        return Layer.EMPTY;
    }
}
