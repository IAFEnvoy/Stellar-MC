package com.iafenvoy.stellar.event;

import com.iafenvoy.stellar.api.BodyRendererType;
import com.iafenvoy.stellar.api.render.BodyRenderer;
import com.iafenvoy.stellar.registry.StellarRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.Event;

import java.util.Objects;

/**
 * Client event posted on NeoForge.EVENT_BUS once per body when constructing a sky.
 */
public final class CreateBodyRendererEvent extends Event {
    private final String bodyId;
    private final Identifier type;
    private final BodyRendererType config;
    private BodyRenderer renderer;

    public CreateBodyRendererEvent(String bodyId, BodyRendererType config) {
        this.bodyId = bodyId;
        this.config = config;
        this.type = Objects.requireNonNull(StellarRegistries.BODY_RENDERER.getKey(config.codec()));
    }

    public String bodyId() {
        return this.bodyId;
    }

    public Identifier type() {
        return this.type;
    }

    public BodyRendererType config() {
        return this.config;
    }

    public BodyRenderer renderer() {
        return this.renderer;
    }

    public void setRenderer(BodyRenderer renderer) {
        if (this.renderer != null) throw new IllegalStateException("Duplicate renderer for " + this.type);
        this.renderer = Objects.requireNonNull(renderer);
    }
}
