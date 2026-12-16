package com.iafenvoy.stellar.data.body;

import com.iafenvoy.stellar.api.BodyRendererType;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

public record SatelliteBodyRenderer(int color, float intensity, Identifier texture) implements BodyRendererType {
    public static final MapCodec<SatelliteBodyRenderer> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BodyFields.COLOR.forGetter(SatelliteBodyRenderer::color),
            BodyFields.INTENSITY.forGetter(SatelliteBodyRenderer::intensity),
            BodyFields.TEXTURE.forGetter(SatelliteBodyRenderer::texture)
    ).apply(i, SatelliteBodyRenderer::new));

    @Override
    public MapCodec<SatelliteBodyRenderer> codec() {
        return CODEC;
    }

    @Override
    public boolean satellite() {
        return true;
    }
}
