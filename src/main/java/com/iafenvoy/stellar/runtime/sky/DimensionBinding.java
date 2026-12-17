package com.iafenvoy.stellar.runtime.sky;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;

public record DimensionBinding(String system, String body, double phaseOffsetDeg) {
    static final Codec<DimensionBinding> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("system").forGetter(DimensionBinding::system),
            Codec.STRING.optionalFieldOf("body").forGetter(value -> Optional.ofNullable(value.body())),
            Codec.DOUBLE.optionalFieldOf("phaseOffsetDeg", 0d).forGetter(DimensionBinding::phaseOffsetDeg)
    ).apply(i, (system, body, phaseOffsetDeg) -> new DimensionBinding(system, body.orElse(null), phaseOffsetDeg)));

    public DimensionBinding {
        if (!Double.isFinite(phaseOffsetDeg)) throw new IllegalArgumentException("Expected finite phaseOffsetDeg");
    }
}
