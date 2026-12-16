package com.iafenvoy.stellar.runtime.sky;

import com.iafenvoy.stellar.runtime.universe.State;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Map;

record SkySave(String override, Map<String, State> states) {
    static final Codec<SkySave> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("override").forGetter(SkySave::override),
            Codec.unboundedMap(Codec.STRING, State.CODEC).fieldOf("states").forGetter(SkySave::states)
    ).apply(i, SkySave::new));
}
