package com.iafenvoy.stellar.event;

import com.iafenvoy.stellar.api.BackgroundProcessor;
import com.iafenvoy.stellar.api.render.BackgroundLayerRenderer;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.Event;

import java.util.Objects;

/**
 * Posted on NeoForge.EVENT_BUS once per layer when preparing a client sky.
 */
public final class CreateBackgroundRendererEvent extends Event {
    private final Identifier type;
    private final long seed;
    private final BackgroundProcessor config;
    private BackgroundLayerRenderer renderer;

    public CreateBackgroundRendererEvent(Identifier type, long seed, BackgroundProcessor config) {
        this.type = type;
        this.seed = seed;
        this.config = config;
    }

    public Identifier type() {
        return this.type;
    }

    public long seed() {
        return this.seed;
    }

    public BackgroundProcessor config() {
        return this.config;
    }

    public BackgroundLayerRenderer renderer() {
        return this.renderer;
    }

    public void setRenderer(BackgroundLayerRenderer renderer) {
        if (this.renderer != null) throw new IllegalStateException("Duplicate renderer for " + this.type);
        this.renderer = Objects.requireNonNull(renderer);
    }
}
