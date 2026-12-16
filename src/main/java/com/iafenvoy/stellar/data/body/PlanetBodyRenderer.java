package com.iafenvoy.stellar.data.body;

import com.iafenvoy.stellar.api.BodyRendererType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.Optional;

public record PlanetBodyRenderer(int color, float intensity, Identifier texture, Optional<String> ringOrbit,
                                 Optional<Equator> equator) implements BodyRendererType {
    public static final MapCodec<PlanetBodyRenderer> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BodyFields.COLOR.forGetter(PlanetBodyRenderer::color),
            BodyFields.INTENSITY.forGetter(PlanetBodyRenderer::intensity),
            BodyFields.TEXTURE.forGetter(PlanetBodyRenderer::texture),
            Codec.STRING.optionalFieldOf("ringOrbit").forGetter(PlanetBodyRenderer::ringOrbit),
            Equator.CODEC.optionalFieldOf("equator").forGetter(PlanetBodyRenderer::equator)
    ).apply(i, PlanetBodyRenderer::new));

    @Override
    public MapCodec<PlanetBodyRenderer> codec() {
        return CODEC;
    }
}
