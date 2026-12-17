package com.iafenvoy.stellar.runtime.universe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;

record Solver(String type, Optional<Integer> minBodies, Optional<Integer> leafCapacity, Optional<Integer> maxDepth,
              Optional<Double> theta) {
    static final Codec<Solver> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("type").forGetter(Solver::type),
            Codec.INT.optionalFieldOf("minBodies").forGetter(Solver::minBodies),
            Codec.INT.optionalFieldOf("leafCapacity").forGetter(Solver::leafCapacity),
            Codec.INT.optionalFieldOf("maxDepth").forGetter(Solver::maxDepth),
            Codec.DOUBLE.optionalFieldOf("theta").forGetter(Solver::theta)
    ).apply(i, Solver::new));
}
