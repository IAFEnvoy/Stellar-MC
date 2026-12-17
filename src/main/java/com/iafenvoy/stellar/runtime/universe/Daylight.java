package com.iafenvoy.stellar.runtime.universe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Optional;

import static com.iafenvoy.stellar.runtime.universe.Universe.positive;
import static com.iafenvoy.stellar.runtime.universe.Universe.require;

record Daylight(Optional<Double> maxDistance, Optional<Double> fadeStart, double heat, double brightness) {
    public static final Codec<Daylight> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("maxDistance").forGetter(Daylight::maxDistance),
            Codec.DOUBLE.optionalFieldOf("fadeStart").forGetter(Daylight::fadeStart),
            Codec.DOUBLE.optionalFieldOf("heat", 1D).forGetter(Daylight::heat),
            Codec.DOUBLE.optionalFieldOf("brightness", 1D).forGetter(Daylight::brightness)
    ).apply(i, Daylight::new));

    Daylight {
        require(brightness >= 0 && brightness <= 1, "Expected daylight.brightness in [0, 1]");
        require(Double.isFinite(heat) && heat >= 0, "Expected finite non-negative daylight.heat");
        if (maxDistance.isEmpty()) require(fadeStart.isEmpty(), "fadeStart requires maxDistance");
        else {
            if (fadeStart.isEmpty()) fadeStart = Optional.of(maxDistance.get() * .8);
            require(positive(maxDistance.get()) && fadeStart.get() >= 0 && fadeStart.get() < maxDistance.get(), "Expected 0 <= fadeStart < maxDistance in meters");
        }
    }

    double weight(double distance) {
        if (this.maxDistance.isEmpty() || this.fadeStart.isEmpty() || distance <= this.fadeStart.get()) return 1;
        double maxDistance = this.maxDistance.get(), fadeStart = this.fadeStart.get();
        if (distance >= maxDistance) return 0;
        double t = (maxDistance - distance) / (maxDistance - fadeStart);
        return t * t * (3 - 2 * t);
    }
}
