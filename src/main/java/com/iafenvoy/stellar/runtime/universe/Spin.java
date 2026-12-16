package com.iafenvoy.stellar.runtime.universe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;

record Spin(double period, double phaseDeg, Optional<String> relativeTo) {
    public static final Codec<Spin> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("period").forGetter(Spin::period),
            Codec.DOUBLE.optionalFieldOf("phaseDeg", 0d).forGetter(Spin::phaseDeg),
            Codec.STRING.optionalFieldOf("relativeTo").forGetter(Spin::relativeTo)
    ).apply(i, Spin::new));
}
