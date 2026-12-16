package com.iafenvoy.stellar.data.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.joml.Vector3d;

public record Equator(double tiltDeg, double nodeDeg) {
    public static final Codec<Equator> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("tiltDeg", 0d).forGetter(Equator::tiltDeg),
            Codec.DOUBLE.optionalFieldOf("nodeDeg", 0d).forGetter(Equator::nodeDeg)
    ).apply(i, Equator::new));

    public Equator {
        if (!Double.isFinite(tiltDeg) || !Double.isFinite(nodeDeg))
            throw new IllegalArgumentException("Invalid equator");
    }

    public Vector3d pole() {
        return new Vector3d(0, 0, 1).rotateX(Math.toRadians(this.tiltDeg)).rotateZ(Math.toRadians(this.nodeDeg));
    }
}
