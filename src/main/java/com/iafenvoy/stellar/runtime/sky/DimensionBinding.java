package com.iafenvoy.stellar.runtime.sky;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;

public record DimensionBinding(String system, String body) {
    static final Codec<DimensionBinding> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("system").forGetter(DimensionBinding::system),
            Codec.STRING.optionalFieldOf("body").forGetter(value -> Optional.ofNullable(value.body()))
    ).apply(i, (system, body) -> new DimensionBinding(system, body.orElse(null))));
}
