package com.iafenvoy.stellar.runtime.universe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import static com.iafenvoy.stellar.runtime.universe.Universe.require;

record Relativity(String model, List<String> sources, Double strength) {
    public static final Codec<Relativity> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("model").forGetter(Relativity::model),
            Codec.STRING.listOf(1, 16).fieldOf("sources").forGetter(Relativity::sources),
            Codec.DOUBLE.optionalFieldOf("strength", 1d).forGetter(Relativity::strength)
    ).apply(i, Relativity::new));

    Relativity {
        require("schwarzschild_1pn".equals(model), "Unknown relativity model");
        require(sources != null && !sources.isEmpty() && sources.size() <= 16 && sources.stream().noneMatch(Objects::isNull)
                && new HashSet<>(sources).size() == sources.size(), "Expected 1..16 distinct relativity sources");
        sources = List.copyOf(sources);
        if (strength == null) strength = 1.0;
        require(Double.isFinite(strength) && strength >= 0, "Invalid relativity strength");
    }
}
