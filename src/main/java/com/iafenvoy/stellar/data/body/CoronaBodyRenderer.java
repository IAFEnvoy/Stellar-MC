package com.iafenvoy.stellar.data.body;

import com.iafenvoy.stellar.api.BodyRendererType;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

public record CoronaBodyRenderer(int color, float intensity, Identifier texture) implements BodyRendererType {
    public static final MapCodec<CoronaBodyRenderer> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BodyFields.COLOR.forGetter(CoronaBodyRenderer::color),
            BodyFields.INTENSITY.forGetter(CoronaBodyRenderer::intensity),
            BodyFields.TEXTURE.forGetter(CoronaBodyRenderer::texture)
    ).apply(i, CoronaBodyRenderer::new));

    @Override
    public MapCodec<CoronaBodyRenderer> codec() {
        return CODEC;
    }
}
