package com.iafenvoy.stellar.data.background;

import com.iafenvoy.stellar.api.BackgroundProcessor;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.SplittableRandom;

import static java.lang.StrictMath.*;

public record MilkyWayBackground(int count, float brightness, float tiltDeg,
                                 float widthDeg) implements BackgroundProcessor {
    public static final MapCodec<MilkyWayBackground> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(0, 32000).optionalFieldOf("count", 9000).forGetter(MilkyWayBackground::count),
            Codec.floatRange(0, 2).optionalFieldOf("brightness", 1f).forGetter(MilkyWayBackground::brightness),
            Codec.floatRange(-360, 360).optionalFieldOf("tiltDeg", 60f).forGetter(MilkyWayBackground::tiltDeg),
            Codec.floatRange(1, 45).optionalFieldOf("widthDeg", 7f).forGetter(MilkyWayBackground::widthDeg)
    ).apply(i, MilkyWayBackground::new));

    @Override
    public MapCodec<MilkyWayBackground> codec() {
        return CODEC;
    }

    @Override
    public long seedSalt(Identifier id) {
        return 0x456c19b624dc3f21L;
    }

    @Override
    public Layer prepare(long seed) {
        return new Layer(this.count, sink -> this.generate(new SplittableRandom(seed), sink));
    }

    private void generate(SplittableRandom random, Sink sink) {
        double tilt = toRadians(this.tiltDeg), c = cos(tilt), s = sin(tilt);
        double phase = random.nextDouble(2 * PI);
        for (int i = 0; i < this.count; i++) {
            double a = random.nextDouble(2 * PI);
            random.nextDouble(-1, 1); // Keep seeded positions stable.
            double offset = (random.nextDouble() + random.nextDouble() + random.nextDouble() - 1.5) * 2;
            double y = sin(toRadians(this.widthDeg) * (offset + .22 * sin(4 * a + phase)));
            double h = sqrt(max(0, 1 - y * y)), x = h * cos(a), z = h * sin(a);
            double v = pow(random.nextDouble(), 4);
            boolean cloud = i % 12 == 0;
            int rgb = cloud ? 0x8b95ce : StarColors.sample(random);
            double power = cloud ? .015 + .014 * cos(a + phase) : (.23 + .77 * v) * .56;
            int alpha = (int) min(255, round(255 * power * this.brightness));
            float size = (float) (cloud ? .038 + .075 * v : (.0016 + .0027 * v) * .72);
            sink.add((float) x, (float) (y * c - z * s), (float) (y * s + z * c), size, (alpha << 24) | rgb, cloud);
        }
    }
}
