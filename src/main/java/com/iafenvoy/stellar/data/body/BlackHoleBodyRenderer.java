package com.iafenvoy.stellar.data.body;

import com.iafenvoy.stellar.api.BodyRendererType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record BlackHoleBodyRenderer(int color, float intensity, float rotationSpeed, float diskTilt,
                                    float lensingStrength) implements BodyRendererType {
    public static final MapCodec<BlackHoleBodyRenderer> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BodyFields.COLOR.forGetter(BlackHoleBodyRenderer::color),
            BodyFields.INTENSITY.forGetter(BlackHoleBodyRenderer::intensity),
            Codec.floatRange(0, 10).optionalFieldOf("rotationSpeed", .5f).forGetter(BlackHoleBodyRenderer::rotationSpeed),
            Codec.floatRange(-360, 360).optionalFieldOf("diskTilt", 15f).forGetter(BlackHoleBodyRenderer::diskTilt),
            Codec.floatRange(0, 10).optionalFieldOf("lensingStrength", 1f).forGetter(BlackHoleBodyRenderer::lensingStrength)
    ).apply(i, BlackHoleBodyRenderer::new));

    @Override
    public MapCodec<BlackHoleBodyRenderer> codec() {
        return CODEC;
    }
}
