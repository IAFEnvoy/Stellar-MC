package com.iafenvoy.stellar.data;

import com.iafenvoy.stellar.api.BackgroundProcessor;
import com.iafenvoy.stellar.registry.StellarRegistries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Function;

public record Background(long seed, List<BackgroundProcessor> processors) {
    public static final Background EMPTY = new Background(0, List.of());

    public static final Codec<Background> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("seed", 0L).forGetter(Background::seed),
            BackgroundProcessor.CODEC.listOf(0, 8).fieldOf("processors").forGetter(Background::processors)
    ).apply(i, Background::new));

    public Background {
        processors = List.copyOf(processors);
        if (processors.size() > 8) throw new IllegalArgumentException("Expected up to 8 background processors");
    }

    public Plan prepare() {
        return this.prepare(StellarRegistries.BACKGROUND_PROCESSOR::getKey);
    }

    public Plan prepare(Function<MapCodec<? extends BackgroundProcessor>, Identifier> key) {
        ArrayList<Entry> layers = new ArrayList<>();
        HashMap<Identifier, Integer> occurrences = new HashMap<>();
        int total = 0;
        for (BackgroundProcessor processor : this.processors) {
            Identifier id = key.apply(processor.codec());
            if (id == null) throw new IllegalArgumentException("Unregistered background processor " + processor);
            long salt = processor.seedSalt(id);
            long stream = this.seed ^ (salt + occurrences.merge(id, 1, Integer::sum) - 1);
            try {
                BackgroundProcessor.Layer layer = processor.prepare(stream);
                total += layer.count();
                layers.add(new Entry(id, stream, processor, layer));
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Invalid background processor " + id, e);
            }
        }
        if (total > 32000) throw new IllegalArgumentException("Background exceeds 32000 particles");
        return new Plan(total, List.copyOf(layers));
    }

    public record Entry(Identifier id, long seed, BackgroundProcessor config, BackgroundProcessor.Layer layer) {
    }

    public record Plan(int count, List<Entry> layers) {
        public void generate(BackgroundProcessor.Sink sink) {
            for (Entry entry : this.layers) {
                int[] remaining = {entry.layer.count()};
                entry.layer.generator().generate((x, y, z, size, color, cloud) -> {
                    if (--remaining[0] < 0 || !(size > 0 && size < .5f) || !(Math.abs(x * x + y * y + z * z - 1) < .001f))
                        throw new IllegalArgumentException("Invalid background output from " + entry.id);
                    sink.add(x, y, z, size, color, cloud);
                });
                if (remaining[0] != 0) throw new IllegalArgumentException("Wrong particle count from " + entry.id);
            }
        }
    }
}
