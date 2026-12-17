package com.iafenvoy.stellar.runtime.universe;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import javax.annotation.Nullable;
import java.util.Optional;

import static com.iafenvoy.stellar.runtime.universe.Universe.require;

public record Point(String bodyId, int phase, double x, double y, double z, double size, double distance,
                    Light light, boolean star, Optional<Orientation> orientation, double coverage,
                    boolean silhouette) {
    private static final StreamCodec<FriendlyByteBuf, Integer> PHASE = ByteBufCodecs.BYTE.map(value -> {
        require(value >= 0 && value < 16, "Invalid moon phase");
        return value.intValue();
    }, Integer::byteValue).cast();
    public static final StreamCodec<FriendlyByteBuf, Point> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(160), Point::bodyId,
            PHASE, Point::phase,
            ByteBufCodecs.DOUBLE, Point::x,
            ByteBufCodecs.DOUBLE, Point::y,
            ByteBufCodecs.DOUBLE, Point::z,
            ByteBufCodecs.DOUBLE, Point::size,
            ByteBufCodecs.DOUBLE, Point::distance,
            Light.STREAM_CODEC, Point::light,
            ByteBufCodecs.BOOL, Point::star,
            ByteBufCodecs.optional(Orientation.STREAM_CODEC), Point::orientation,
            ByteBufCodecs.FLOAT.map(Float::doubleValue, Double::floatValue), Point::coverage,
            ByteBufCodecs.BOOL, Point::silhouette,
            Point::new);

    Point(String bodyId, int phase, double x, double y, double z, double size, double distance,
          Light light, boolean star, @Nullable Orientation orientation) {
        this(bodyId, phase, x, y, z, size, distance, light, star, Optional.ofNullable(orientation), 0, false);
    }

    Point shadow(double coverage, boolean silhouette) {
        return new Point(this.bodyId, this.phase, this.x, this.y, this.z, this.size, this.distance, this.light, this.star, this.orientation, coverage, silhouette);
    }

    Point(String bodyId, int phase, double x, double y, double z, double size, double distance, Light light) {
        this(bodyId, phase, x, y, z, size, distance, light, false, null);
    }

    private static final double FULL_BRIGHTNESS_DISTANCE = 3 * 149_597_870_700d;

    // Keep nearby bodies readable and apply inverse-square visual falloff beyond 3 AU.
    public float distanceVisibility() {
        if (this.star || this.silhouette || this.distance == Double.MAX_VALUE) return 1;
        double ratio = FULL_BRIGHTNESS_DISTANCE / Math.max(this.distance, FULL_BRIGHTNESS_DISTANCE);
        return (float) (ratio * ratio);
    }

    public float skyVisibility(double daylight) {
        if (this.star || this.silhouette) return 1;
        // Large nearby disks (e.g. the Moon) retain some daylight contrast.
        double residual = .35 * Math.clamp((this.size - .001) / .004, 0, 1);
        double t = Math.clamp(daylight / .65, 0, 1);
        return (float) (1 - (1 - residual) * t * t * (3 - 2 * t));
    }
}
