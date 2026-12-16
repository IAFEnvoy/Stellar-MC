package com.iafenvoy.stellar.runtime.universe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public record State(double time, double remainder, List<Vec3> positions, List<Vec3> velocities) {
    public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("time").forGetter(State::time),
            Codec.DOUBLE.fieldOf("remainder").forGetter(State::remainder),
            Vec3.CODEC.listOf(0, 1024).fieldOf("positions").forGetter(State::positions),
            Vec3.CODEC.listOf(0, 1024).fieldOf("velocities").forGetter(State::velocities)
    ).apply(i, State::new));

    public State {
        positions = List.copyOf(positions);
        velocities = List.copyOf(velocities);
    }
}
