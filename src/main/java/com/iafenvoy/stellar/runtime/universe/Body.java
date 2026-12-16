package com.iafenvoy.stellar.runtime.universe;

import com.iafenvoy.stellar.api.BodyRendererType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

public record Body(String id, BodyRendererType renderer, double radius, double mass, Vec3 p, Vec3 v,
                   boolean origin, Orbit orbit, Spin spin, boolean locked, double azDeg, double altDeg, double widthDeg,
                   double visualScale, Daylight daylight) {
    public static final Codec<Body> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Body::id),
            BodyRendererType.CODEC.fieldOf("renderer").forGetter(Body::renderer),
            Codec.DOUBLE.optionalFieldOf("radius", 0d).forGetter(Body::radius),
            Codec.DOUBLE.optionalFieldOf("mass", 0d).forGetter(Body::mass),
            Vec3.CODEC.optionalFieldOf("p").forGetter(value -> Optional.ofNullable(value.p())),
            Vec3.CODEC.optionalFieldOf("v").forGetter(value -> Optional.ofNullable(value.v())),
            Codec.BOOL.optionalFieldOf("origin", false).forGetter(Body::origin),
            Orbit.CODEC.optionalFieldOf("orbit").forGetter(value -> Optional.ofNullable(value.orbit())),
            Spin.CODEC.optionalFieldOf("spin").forGetter(value -> Optional.ofNullable(value.spin())),
            Codec.BOOL.optionalFieldOf("locked", false).forGetter(Body::locked),
            Codec.DOUBLE.optionalFieldOf("azDeg", 0d).forGetter(Body::azDeg),
            Codec.DOUBLE.optionalFieldOf("altDeg", 0d).forGetter(Body::altDeg),
            Codec.DOUBLE.optionalFieldOf("widthDeg", 0d).forGetter(Body::widthDeg),
            Codec.DOUBLE.optionalFieldOf("visualScale", 0d).forGetter(Body::visualScale),
            Daylight.CODEC.optionalFieldOf("daylight").forGetter(value -> Optional.ofNullable(value.daylight()))
    ).apply(i, (id, rendering, radius, mass, p, v, origin, orbit, spin, locked, azDeg, altDeg, widthDeg, visualScale, daylight) ->
            new Body(id, rendering, radius, mass, p.orElse(null), v.orElse(null), origin, orbit.orElse(null), spin.orElse(null), locked, azDeg, altDeg, widthDeg, visualScale, daylight.orElse(null))));
}
