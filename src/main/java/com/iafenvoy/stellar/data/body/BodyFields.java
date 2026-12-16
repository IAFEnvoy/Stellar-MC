package com.iafenvoy.stellar.data.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

final class BodyFields {
    static final MapCodec<Integer> COLOR = ExtraCodecs.RGB_COLOR_CODEC.optionalFieldOf("color", 0xddeaff);
    static final MapCodec<Float> INTENSITY = Codec.floatRange(0, 4).optionalFieldOf("intensity", .8f);
    static final MapCodec<Identifier> TEXTURE = Identifier.CODEC.fieldOf("texture");

    private BodyFields() {
    }
}
