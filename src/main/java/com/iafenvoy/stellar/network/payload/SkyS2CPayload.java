package com.iafenvoy.stellar.network.payload;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.runtime.universe.Point;
import com.iafenvoy.stellar.runtime.universe.Universe;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;

import java.util.List;

public record SkyS2CPayload(String dimension, long epoch, boolean enabled, int lightTicks, float daylight,
                            double observerPhase, List<Point> points) implements CustomPacketPayload {
    public static final Type<SkyS2CPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "frame"));
    public static final StreamCodec<FriendlyByteBuf, SkyS2CPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, SkyS2CPayload::dimension,
            ByteBufCodecs.LONG, SkyS2CPayload::epoch,
            ByteBufCodecs.BOOL, SkyS2CPayload::enabled,
            ByteBufCodecs.SHORT.map(Short::intValue, Integer::shortValue), SkyS2CPayload::lightTicks,
            ByteBufCodecs.FLOAT, SkyS2CPayload::daylight,
            ByteBufCodecs.DOUBLE, SkyS2CPayload::observerPhase,
            Point.STREAM_CODEC.apply(ByteBufCodecs.list(1024)), SkyS2CPayload::points,
            SkyS2CPayload::new);

    @Override
    public @NonNull Type<SkyS2CPayload> type() {
        return TYPE;
    }

    public SkyS2CPayload {
        Universe.require(Double.isFinite(observerPhase), "Invalid observer phase");
        points = List.copyOf(points);
    }
}
