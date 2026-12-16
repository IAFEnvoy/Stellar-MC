package com.iafenvoy.stellar.api;

import com.iafenvoy.stellar.registry.StellarRegistries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.Identifier;

import java.util.Objects;
import java.util.function.Function;

/**
 * Immutable parameters for one registered layer.
 */
public interface BackgroundProcessor {
    Codec<BackgroundProcessor> CODEC = StellarRegistries.BACKGROUND_PROCESSOR.byNameCodec().dispatch(BackgroundProcessor::codec, Function.identity());

    MapCodec<? extends BackgroundProcessor> codec();

    default long seedSalt(Identifier id) {
        return id.toString().hashCode() * 0x9e3779b97f4a7c15L;
    }

    Layer prepare(long seed);

    /**
     * Generator runs once per client upload. Use EMPTY for an exclusively dynamic layer.
     */
    record Layer(int count, Generator generator) {
        public static final Layer EMPTY = new Layer(0, sink -> {
        });

        public Layer {
            if (count < 0 || count > 32000) throw new IllegalArgumentException("Invalid background count: " + count);
            Objects.requireNonNull(generator);
        }
    }

    @FunctionalInterface
    interface Generator {
        void generate(Sink sink);
    }

    @FunctionalInterface
    interface Sink {
        /**
         * Unit direction, positive tangent size below 0.5, ARGB color, diffuse cloud or sharp star.
         */
        void add(float x, float y, float z, float size, int argb, boolean cloud);
    }
}
