package com.iafenvoy.stellar.data.body;

import com.iafenvoy.stellar.api.BodyRendererType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

public record MoonBodyRenderer(int color, float intensity, Identifier texture,
                               String phaseLight) implements BodyRendererType {
    public static final MapCodec<MoonBodyRenderer> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BodyFields.COLOR.forGetter(MoonBodyRenderer::color),
            BodyFields.INTENSITY.forGetter(MoonBodyRenderer::intensity),
            BodyFields.TEXTURE.forGetter(MoonBodyRenderer::texture),
            Codec.STRING.fieldOf("phaseLight").forGetter(MoonBodyRenderer::phaseLight)
    ).apply(i, MoonBodyRenderer::new));

    @Override
    public MapCodec<MoonBodyRenderer> codec() {
        return CODEC;
    }
}
