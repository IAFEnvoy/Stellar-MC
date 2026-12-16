package com.iafenvoy.stellar.runtime.universe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.joml.Vector3d;

public record Orbit(String parent, double a, double e, double period, double i,
                    double longitudeOfAscendingNode, double argumentOfPeriapsis, double M0) {
    public static final Codec<Orbit> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("parent").forGetter(Orbit::parent),
            Codec.DOUBLE.fieldOf("a").forGetter(Orbit::a),
            Codec.DOUBLE.optionalFieldOf("e", 0d).forGetter(Orbit::e),
            Codec.DOUBLE.fieldOf("period").forGetter(Orbit::period),
            Codec.DOUBLE.optionalFieldOf("i", 0d).forGetter(Orbit::i),
            Codec.DOUBLE.optionalFieldOf("longitudeOfAscendingNode", 0d).forGetter(Orbit::longitudeOfAscendingNode),
            Codec.DOUBLE.optionalFieldOf("argumentOfPeriapsis", 0d).forGetter(Orbit::argumentOfPeriapsis),
            Codec.DOUBLE.optionalFieldOf("M0", 0d).forGetter(Orbit::M0)
    ).apply(i, Orbit::new));
    public static final StreamCodec<FriendlyByteBuf, Orbit> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(160), Orbit::parent,
            ByteBufCodecs.DOUBLE, Orbit::a,
            ByteBufCodecs.DOUBLE, Orbit::e,
            ByteBufCodecs.DOUBLE, Orbit::period,
            ByteBufCodecs.DOUBLE, Orbit::i,
            ByteBufCodecs.DOUBLE, Orbit::longitudeOfAscendingNode,
            ByteBufCodecs.DOUBLE, Orbit::argumentOfPeriapsis,
            ByteBufCodecs.DOUBLE, Orbit::M0,
            Orbit::new);

    public Vector3d offset(double E, Vector3d dst) {
        return dst.set(this.a * (Math.cos(E) - this.e), this.a * Math.sqrt(1 - this.e * this.e) * Math.sin(E), 0)
                .rotateZ(Math.toRadians(this.argumentOfPeriapsis))
                .rotateX(Math.toRadians(this.i))
                .rotateZ(Math.toRadians(this.longitudeOfAscendingNode));
    }
}
