package com.iafenvoy.stellar.data.background;

import com.iafenvoy.stellar.api.BackgroundProcessor;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.SplittableRandom;

import static java.lang.StrictMath.*;

public record RandomStarsBackground(int count, float brightness) implements BackgroundProcessor {
    public static final MapCodec<RandomStarsBackground> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(0, 32000).optionalFieldOf("count", 4000).forGetter(RandomStarsBackground::count),
            Codec.floatRange(0, 2).optionalFieldOf("brightness", 1f).forGetter(RandomStarsBackground::brightness)
    ).apply(i, RandomStarsBackground::new));

    @Override
    public MapCodec<RandomStarsBackground> codec() {
        return CODEC;
    }

    @Override
    public long seedSalt(Identifier id) {
        return 0L;
    }

    @Override
    public Layer prepare(long seed) {
        return new Layer(this.count, sink -> this.generate(new SplittableRandom(seed), sink));
    }

    private void generate(SplittableRandom random, Sink sink) {
        random.nextDouble(2 * PI); // Preserve the original phase draw for existing seeds.
        for (int i = 0; i < this.count; i++) {
            double a = random.nextDouble(2 * PI), y = random.nextDouble(-1, 1);
            double h = sqrt(max(0, 1 - y * y));
            double v = pow(random.nextDouble(), 4);
            int rgb = StarColors.sample(random);
            int alpha = (int) min(255, round(255 * (.23 + .77 * v) * this.brightness));
            sink.add((float) (h * cos(a)), (float) y, (float) (h * sin(a)), (float) (.0016 + .0027 * v), (alpha << 24) | rgb, false);
        }
    }
}
