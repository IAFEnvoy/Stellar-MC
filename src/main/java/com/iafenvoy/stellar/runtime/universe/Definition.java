package com.iafenvoy.stellar.runtime.universe;

import com.iafenvoy.stellar.data.Background;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Optional;

public record Definition(int schema, String mode, double secondsPerTick, double step, double epsilon, List<Body> bodies,
                         Solver solver, Background background, Relativity relativity,
                         boolean collisions) {
    public static final Codec<Definition> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("schema").forGetter(Definition::schema),
            Codec.STRING.fieldOf("mode").forGetter(Definition::mode),
            Codec.DOUBLE.optionalFieldOf("secondsPerTick", 0d).forGetter(Definition::secondsPerTick),
            Codec.DOUBLE.optionalFieldOf("step", 0d).forGetter(Definition::step),
            Codec.DOUBLE.optionalFieldOf("epsilon", 0d).forGetter(Definition::epsilon),
            Body.CODEC.listOf(1, 1024).fieldOf("bodies").forGetter(Definition::bodies),
            Solver.CODEC.optionalFieldOf("solver").forGetter(value -> Optional.ofNullable(value.solver())),
            Background.CODEC.optionalFieldOf("background", Background.EMPTY).forGetter(Definition::background),
            Relativity.CODEC.optionalFieldOf("relativity").forGetter(value -> Optional.ofNullable(value.relativity())),
            Codec.BOOL.optionalFieldOf("collisions", false).forGetter(Definition::collisions)
    ).apply(i, (schema, mode, secondsPerTick, step, epsilon, bodies, solver, background, relativity, collisions) ->
            new Definition(schema, mode, secondsPerTick, step, epsilon, bodies, solver.orElse(null), background, relativity.orElse(null), collisions)));

    public Definition {
        if (background == null) background = Background.EMPTY;
    }
}
