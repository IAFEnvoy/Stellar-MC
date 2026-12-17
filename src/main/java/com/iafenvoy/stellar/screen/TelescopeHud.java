package com.iafenvoy.stellar.screen;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.network.payload.BackgroundS2CPayload;
import com.iafenvoy.stellar.network.payload.SkyS2CPayload;
import com.iafenvoy.stellar.registry.StellarItems;
import com.iafenvoy.stellar.runtime.TelescopeState;
import com.iafenvoy.stellar.runtime.sky.SkyLighting;
import com.iafenvoy.stellar.runtime.sky.TelescopeObservation;
import com.iafenvoy.stellar.runtime.universe.Point;
import com.iafenvoy.stellar.runtime.universe.Universe;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import org.joml.Vector3fc;

import java.util.Locale;

@EventBusSubscriber(Dist.CLIENT)
public final class TelescopeHud {
    public static final TelescopeHud INSTANCE = new TelescopeHud();
    private BackgroundS2CPayload context;
    private Point shown;
    private long lastFrame;
    private double opacity;
    private String name, distance, angle;

    private TelescopeHud() {
    }

    @SubscribeEvent
    public static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "telescope"), (graphics, delta) -> INSTANCE.draw(graphics, TelescopeState.scoping() && Minecraft.getInstance().player.getUseItem().is(StellarItems.ADVANCED_TELESCOPE.get()), TelescopeState.backdrop, SkyLighting.clientFrame));
    }

    public void draw(GuiGraphicsExtractor g, boolean active, BackgroundS2CPayload config, SkyS2CPayload sky) {
        Minecraft mc = Minecraft.getInstance();
        assert mc.level != null;
        if (!active || mc.options.hideGui || config == null || sky == null || !sky.enabled() || config != this.context
                || config.epoch() != sky.epoch() || !config.dimension().equals(sky.dimension())
                || !sky.dimension().equals(mc.level.dimension().identifier().toString())) {
            this.context = active ? config : null;
            this.shown = null;
            this.opacity = 0;
            this.lastFrame = System.nanoTime();
            return;
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        Vector3fc forward = camera.forwardVector();
        Vec3 look = new Vec3(forward.x(), forward.y(), forward.z());
        double pixel = 2 * Math.tan(Math.toRadians(camera.getFov()) / 2) / g.guiHeight();
        double daylight = mc.level.dimensionType().skybox() == DimensionType.Skybox.END ? 0 : sky.daylight();
        Point target = Universe.sightedBody(sky.points(), look.x, look.y, look.z, daylight, 3 * pixel);
        assert mc.player != null;
        if (target != null && !TelescopeObservation.clearView(mc.player, look)) target = null;

        long now = System.nanoTime();
        double seconds = Math.min(.1, (now - this.lastFrame) * 1e-9);
        this.lastFrame = now;
        if (target == null || this.shown != null && !this.shown.bodyId().equals(target.bodyId())) {
            this.opacity = Math.max(0, this.opacity - seconds / .18);
            if (this.opacity == 0) this.shown = null;
        } else {
            if (this.shown != target) this.update(config.system(), target);
            this.opacity = Math.min(1, this.opacity + seconds / .14);
        }
        if (this.shown == null) return;
        int alpha = (int) (255 * this.opacity * this.opacity * (3 - 2 * this.opacity));
        if (alpha < 4) return;
        Font font = mc.font;
        int x = g.guiWidth() / 2 + 12, y = g.guiHeight() / 2 + 12;
        int width = Math.min(g.guiWidth() - x - 3, 14 + Math.max(font.width(this.name), Math.max(font.width(this.distance), font.width(this.angle))));
        g.fill(x, y, x + width, y + 42, (alpha * 3 / 4 << 24) | 0x071426);
        g.fill(x, y, x + 2, y + 42, (alpha << 24) | 0x73d9f1);
        g.text(font, font.plainSubstrByWidth(this.name, width - 12), x + 7, y + 5, (alpha << 24) | 0xffda87, false);
        g.text(font, this.distance, x + 7, y + 18, (alpha << 24) | 0xe0f3ff, false);
        g.text(font, this.angle, x + 7, y + 29, (alpha << 24) | 0xe0f3ff, false);
    }

    private void update(String system, Point target) {
        this.shown = target;
        String key = "gui.stellar.atlas.body." + (system + "." + target.bodyId()).replace(':', '.');
        this.name = Component.translatableWithFallback(key, target.bodyId()).getString();
        double meters = target.distance();
        this.distance = Component.translatable("gui.stellar.scope.distance").getString() + "  " + (meters == Double.MAX_VALUE
                ? Component.translatable("gui.stellar.scope.fixed").getString()
                : meters >= 1e10 ? String.format(Locale.ROOT, "%.3f AU", meters / 149597870700.0)
                : String.format(Locale.ROOT, "%,.0f km", meters / 1000));
        double degrees = Math.toDegrees(2 * Math.atan(target.size()));
        this.angle = Component.translatable("gui.stellar.scope.angle").getString() + "  " + (degrees >= 1
                ? String.format(Locale.ROOT, "%.2f°", degrees) : String.format(Locale.ROOT, "%.2f\"", degrees * 3600));
    }
}
