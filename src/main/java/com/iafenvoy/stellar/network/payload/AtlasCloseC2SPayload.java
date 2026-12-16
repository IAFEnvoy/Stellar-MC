package com.iafenvoy.stellar.network.payload;

import com.iafenvoy.stellar.Stellar;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;

public record AtlasCloseC2SPayload(long session) implements CustomPacketPayload {
    public static final Type<AtlasCloseC2SPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "atlas_close"));
    public static final StreamCodec<FriendlyByteBuf, AtlasCloseC2SPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.LONG, AtlasCloseC2SPayload::session,
            AtlasCloseC2SPayload::new);

    @Override
    public @NonNull Type<AtlasCloseC2SPayload> type() {
        return TYPE;
    }
}
