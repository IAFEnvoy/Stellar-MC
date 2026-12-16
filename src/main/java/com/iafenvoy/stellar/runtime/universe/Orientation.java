package com.iafenvoy.stellar.runtime.universe;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.joml.Vector3d;

// Project the orbital pole into the same tangent basis as the sky quad.
public record Orientation(float rotation, float opening, boolean rings) {
    public static final StreamCodec<FriendlyByteBuf, Orientation> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Orientation::rotation,
            ByteBufCodecs.FLOAT, Orientation::opening,
            ByteBufCodecs.BOOL, Orientation::rings,
            Orientation::new);

    static Orientation project(Vector3d pole, double phase, double x, double y, double z, boolean rings) {
        double east = Math.cos(phase) * pole.y - Math.sin(phase) * pole.x;
        double up = Math.cos(phase) * pole.x + Math.sin(phase) * pole.y;
        double az = Math.atan2(x, z);
        double u = east * Math.cos(az) + pole.z * Math.sin(az);
        double v = y * (east * Math.sin(az) - pole.z * Math.cos(az)) - up * Math.hypot(x, z);
        return new Orientation((float) Math.atan2(u, v), (float) (east * x + up * y - pole.z * z), rings);
    }
}
