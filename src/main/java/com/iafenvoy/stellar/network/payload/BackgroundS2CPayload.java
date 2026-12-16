package com.iafenvoy.stellar.network.payload;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.api.BodyRendererType;
import com.iafenvoy.stellar.data.Background;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;

import java.util.HashMap;
import java.util.Map;

public record BackgroundS2CPayload(String dimension, long epoch, String system, Background background,
                                   Map<String, BodyRendererType> renderers) implements CustomPacketPayload {
    public static final Type<BackgroundS2CPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "background"));
    public static final StreamCodec<FriendlyByteBuf, BackgroundS2CPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, BackgroundS2CPayload::dimension,
            ByteBufCodecs.LONG, BackgroundS2CPayload::epoch,
            ByteBufCodecs.STRING_UTF8, BackgroundS2CPayload::system,
            ByteBufCodecs.fromCodec(Background.CODEC), BackgroundS2CPayload::background,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.stringUtf8(160), ByteBufCodecs.fromCodec(BodyRendererType.CODEC), 1024), BackgroundS2CPayload::renderers,
            BackgroundS2CPayload::new);

    @Override
    public @NonNull Type<BackgroundS2CPayload> type() {
        return TYPE;
    }
}
