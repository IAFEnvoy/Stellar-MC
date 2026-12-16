package com.iafenvoy.stellar.runtime.universe;

import com.iafenvoy.stellar.api.BackgroundProcessor;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;

record Beacon(int color) implements BackgroundProcessor {
    static final MapCodec<Beacon> CODEC = Codec.INT.fieldOf("color").xmap(Beacon::new, Beacon::color);

    @Override
    public MapCodec<Beacon> codec() { return CODEC; }

    @Override
    public Layer prepare(long seed) {
        return new Layer(1, sink -> sink.add(0, 1, 0, .01f, this.color, false));
    }
}
