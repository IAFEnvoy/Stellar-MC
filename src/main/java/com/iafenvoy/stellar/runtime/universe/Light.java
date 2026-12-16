package com.iafenvoy.stellar.runtime.universe;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record Light(int rgb, float power, boolean satellite) {
    public static final StreamCodec<FriendlyByteBuf, Light> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, Light::rgb,
            ByteBufCodecs.FLOAT, Light::power,
            ByteBufCodecs.BOOL, Light::satellite,
            Light::new);
}
