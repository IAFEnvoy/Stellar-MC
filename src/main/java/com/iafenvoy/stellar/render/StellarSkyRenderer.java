package com.iafenvoy.stellar.render;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.api.render.BodyRenderContext;
import com.iafenvoy.stellar.api.render.BodyRenderer;
import com.iafenvoy.stellar.data.stars.StarCatalog;
import com.iafenvoy.stellar.event.CreateBodyRendererEvent;
import com.iafenvoy.stellar.network.payload.BackgroundS2CPayload;
import com.iafenvoy.stellar.network.payload.SkyS2CPayload;
import com.iafenvoy.stellar.runtime.universe.Point;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.CustomSkyboxRenderer;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4fStack;
import org.joml.Matrix4fc;
import org.jspecify.annotations.NonNull;

import java.util.HashMap;
import java.util.Map;

public final class StellarSkyRenderer {
    private StellarSkyRenderer() {
    }

    private static final Map<String, BodyRenderer> renderers = new HashMap<>();
    private static BackgroundS2CPayload cached;

    public static StarCatalog.Star sightedStar(BackgroundS2CPayload config, Vec3 look, float angle, double pixel) {
        return cached == config ? BackgroundRenderer.sightedStar(config.background(), look, angle, pixel) : null;
    }

    private static void release(BodyRenderer renderer) {
        try {
            renderer.close();
        } catch (RuntimeException ex) {
            Stellar.LOGGER.error("Failed to release body renderer", ex);
        }
    }

    public static void clear() {
        BackgroundRenderer.clear();
        renderers.values().forEach(StellarSkyRenderer::release);
        renderers.clear();
        cached = null;
        BodyQuads.clear();
    }

    private static void prepare(BackgroundS2CPayload config) {
        if (cached == config) return;
        clear();
        cached = config;
        config.renderers().forEach((body, settings) -> {
            CreateBodyRendererEvent event = new CreateBodyRendererEvent(body, settings);
            try {
                NeoForge.EVENT_BUS.post(event);
                if (event.renderer() == null) throw new IllegalStateException("No client renderer for " + event.type());
                renderers.put(body, event.renderer());
            } catch (RuntimeException ex) {
                if (event.renderer() != null) release(event.renderer());
                Stellar.LOGGER.error("Cannot create renderer for {}", body, ex);
            }
        });
    }

    public record Sky(SkyRenderer renderer, SkyS2CPayload packet, float phase, double ticks,
                      BackgroundS2CPayload config) implements CustomSkyboxRenderer {
        @Override
        public boolean renderSky(@NonNull LevelRenderState level, SkyRenderState state, @NonNull Matrix4fc view, Runnable fog) {
            prepare(this.config);
            fog.run();
            boolean end = state.skybox == DimensionType.Skybox.END;
            if (end) this.renderer.renderEndSky();
            else {
                this.renderer.renderSkyDisc(state.skyColor);
                Matrix4fStack stack = RenderSystem.getModelViewStack();
                stack.pushMatrix();
                try {
                    stack.rotateX((float) Math.PI);
                    this.renderer.renderSkyDisc(state.skyColor);
                } finally {
                    stack.popMatrix();
                }
            }
            float brightness = end ? 0.5f : state.starBrightness * state.rainBrightness;
            BackgroundRenderer.draw(this.config.background(), view, (float) this.packet.observerPhase(), brightness, this.phase);
            Minecraft mc = Minecraft.getInstance();
            double pixel = 2 * Math.tan(Math.toRadians(mc.gameRenderer.getMainCamera().getFov()) / 2) / mc.getMainRenderTarget().height;
            for (Point p : this.packet.points()) {
                float opacity = p.skyVisibility(end ? 0 : this.packet.daylight()) * (end ? 1 : state.rainBrightness);
                if (opacity <= 0) continue;
                BodyRenderContext ctx = new BodyRenderContext(p, view, pixel, opacity, this.ticks);
                if (p.silhouette()) {
                    BodyQuads.silhouette(ctx);
                    continue;
                }
                BodyRenderer body = renderers.get(p.bodyId());
                if (body == null) continue;
                try {
                    body.draw(ctx);
                } catch (RuntimeException ex) {
                    renderers.remove(p.bodyId());
                    release(body);
                    Stellar.LOGGER.error("Disabled failing renderer for {}", p.bodyId(), ex);
                }
            }
            return true;
        }
    }
}
