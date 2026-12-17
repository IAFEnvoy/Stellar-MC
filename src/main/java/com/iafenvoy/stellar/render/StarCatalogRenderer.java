package com.iafenvoy.stellar.render;

import com.iafenvoy.stellar.api.render.BackgroundLayerRenderer;
import com.iafenvoy.stellar.data.background.StarCatalogBackground;
import com.iafenvoy.stellar.data.stars.StarCatalog;
import com.iafenvoy.stellar.data.stars.StarCatalogFiles;
import com.iafenvoy.stellar.event.CreateBackgroundRendererEvent;
import com.mojang.blaze3d.buffers.GpuBuffer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@EventBusSubscriber(Dist.CLIENT)
public final class StarCatalogRenderer implements BackgroundLayerRenderer {
    private static final CompletableFuture<List<StarCatalog.Star>> CATALOG = CompletableFuture.supplyAsync(() -> StarCatalog.load(StarCatalogFiles.directory()));
    private final float brightness;
    private List<StarCatalog.Star> stars = List.of();
    private GpuBuffer vertices;

    private StarCatalogRenderer(float brightness) {
        this.brightness = brightness;
    }

    @SubscribeEvent
    public static void createRenderer(CreateBackgroundRendererEvent event) {
        if (event.config() instanceof StarCatalogBackground(float brightness1) && brightness1 > 0)
            event.setRenderer(new StarCatalogRenderer(brightness1));
    }

    @Override
    public void draw(Matrix4fc view, float starAngle, float skyBrightness, float phase) {
        if (this.vertices == null) {
            List<StarCatalog.Star> loaded = CATALOG.getNow(List.of());
            if (loaded.isEmpty()) return;
            this.vertices = BackgroundRenderer.uploadPoints(loaded.size(), sink -> {
                for (StarCatalog.Star star : loaded) {
                    float intensity = intensity(star);
                    float radius = (1.8f + 2.3f * intensity) / 950f;
                    sink.add(star.x(), star.y(), star.z(), radius, color(star, intensity), false);
                }
            }, "Stellar star catalog");
            this.stars = loaded;
        }
        BackgroundRenderer.drawPoints(this.vertices, this.stars.size(), new Matrix4f(view).rotateZ(starAngle),
                skyBrightness * this.brightness, phase);
    }

    StarCatalog.Star sightedStar(Vec3 look, float angle, double pixel, float skyBrightness) {
        if (this.stars.isEmpty()) return null;
        // Undo the same observer rotation that draw applies to the catalog directions.
        double c = Math.cos(angle), s = Math.sin(angle);
        double x = c * look.x + s * look.y, y = c * look.y - s * look.x, z = look.z;
        double limit = Math.pow(3 * pixel, 2);
        StarCatalog.Star nearest = null;
        for (StarCatalog.Star star : this.stars) {
            if (x * star.x() + y * star.y() + z * star.z() <= 0) continue;
            double crossX = y * star.z() - z * star.y();
            double crossY = z * star.x() - x * star.z();
            double crossZ = x * star.y() - y * star.x();
            double separation = crossX * crossX + crossY * crossY + crossZ * crossZ;
            if (separation >= limit || skyBrightness * this.brightness * intensity(star) < .018f) continue;
            nearest = star;
            limit = separation;
        }
        return nearest;
    }

    private static float intensity(StarCatalog.Star star) {
        return (float) Math.clamp(Math.pow(10, -.14 * star.magnitude()), .06, 1);
    }

    private static int color(StarCatalog.Star star, float intensity) {
        float warm = Math.clamp(star.colorIndex() / 2f, 0, 1);
        float cool = Math.clamp(-star.colorIndex() / .35f, 0, 1);
        int red = Math.round(255 - 75 * cool);
        int green = Math.round(255 - 84 * warm - 45 * cool);
        int blue = Math.round(255 - 140 * warm);
        int alpha = Math.round(255 * intensity);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    @Override
    public void close() {
        if (this.vertices != null) this.vertices.close();
        this.vertices = null;
        this.stars = List.of();
    }
}
