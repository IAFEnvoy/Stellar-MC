package com.iafenvoy.stellar.runtime.sky;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Map;

record SkyProfile(int schema, Map<String, DimensionBinding> dimensions) {
    static final Codec<SkyProfile> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("schema").forGetter(SkyProfile::schema),
            Codec.unboundedMap(Codec.STRING, DimensionBinding.CODEC).fieldOf("dimensions").forGetter(SkyProfile::dimensions)
    ).apply(i, SkyProfile::new));
}
