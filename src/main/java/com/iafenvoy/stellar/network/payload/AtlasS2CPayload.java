package com.iafenvoy.stellar.network.payload;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.runtime.universe.Orbit;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Optional;

public record AtlasS2CPayload(long session, long generation, boolean open, String profile,
                              List<Chart> charts) implements CustomPacketPayload {
    public static final Type<AtlasS2CPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "atlas"));
    public static final StreamCodec<FriendlyByteBuf, AtlasS2CPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.LONG, AtlasS2CPayload::session,
            ByteBufCodecs.LONG, AtlasS2CPayload::generation,
            ByteBufCodecs.BOOL, AtlasS2CPayload::open,
            ByteBufCodecs.STRING_UTF8, AtlasS2CPayload::profile,
            Chart.STREAM_CODEC.apply(ByteBufCodecs.list(1024)), AtlasS2CPayload::charts,
            AtlasS2CPayload::new);

    @Override
    public @NonNull Type<AtlasS2CPayload> type() {
        return TYPE;
    }

    public record Dot(String id, int color, double x, double y, double z, double radius, boolean fixed,
                      Optional<Orbit> orbit) {
        private static final StreamCodec<FriendlyByteBuf, Dot> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(160), Dot::id,
                ByteBufCodecs.INT, Dot::color,
                ByteBufCodecs.DOUBLE, Dot::x,
                ByteBufCodecs.DOUBLE, Dot::y,
                ByteBufCodecs.DOUBLE, Dot::z,
                ByteBufCodecs.DOUBLE, Dot::radius,
                ByteBufCodecs.BOOL, Dot::fixed,
                ByteBufCodecs.optional(Orbit.STREAM_CODEC), Dot::orbit,
                Dot::new);
    }

    public record Chart(String dimension, String system, String observer, String mode, double seconds,
                        double observerPhase, List<Dot> dots) {
        private static final StreamCodec<FriendlyByteBuf, Chart> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Chart::dimension,
                ByteBufCodecs.STRING_UTF8, Chart::system,
                ByteBufCodecs.STRING_UTF8, Chart::observer,
                ByteBufCodecs.STRING_UTF8, Chart::mode,
                ByteBufCodecs.DOUBLE, Chart::seconds,
                ByteBufCodecs.DOUBLE, Chart::observerPhase,
                Dot.STREAM_CODEC.apply(ByteBufCodecs.list(1024)), Chart::dots,
                Chart::new);
    }
}
