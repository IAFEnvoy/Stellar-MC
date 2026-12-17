package com.iafenvoy.stellar.render;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.api.BackgroundProcessor;
import com.iafenvoy.stellar.api.render.BackgroundLayerRenderer;
import com.iafenvoy.stellar.data.Background;
import com.iafenvoy.stellar.data.stars.StarCatalog;
import com.iafenvoy.stellar.event.CreateBackgroundRendererEvent;
import com.iafenvoy.stellar.registry.StellarRenderPipelines;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.LinkedList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

final class BackgroundRenderer {
    private record DynamicLayer(Identifier id, BackgroundLayerRenderer renderer) {
        void release() {
            try {
                this.renderer.close();
            } catch (RuntimeException e) {
                Stellar.LOGGER.error("Cannot release background renderer {}", this.id, e);
            }
        }
    }

    private static final List<DynamicLayer> DYNAMIC = new LinkedList<>();
    private static Background cached;
    private static GpuBuffer vertices;
    private static int count;
    private static float skyBrightness;

    static void clear() {
        DYNAMIC.forEach(DynamicLayer::release);
        DYNAMIC.clear();
        if (vertices != null) vertices.close();
        vertices = null;
        cached = null;
        count = 0;
        skyBrightness = 0;
    }

    private static void upload(Background bg) {
        Background.Plan plan = bg.prepare();
        for (Background.Entry entry : plan.layers()) {
            CreateBackgroundRendererEvent event = new CreateBackgroundRendererEvent(entry.id(), entry.seed(), entry.config());
            try {
                NeoForge.EVENT_BUS.post(event);
                if (event.renderer() != null) DYNAMIC.add(new DynamicLayer(entry.id(), event.renderer()));
            } catch (RuntimeException e) {
                if (event.renderer() != null) new DynamicLayer(entry.id(), event.renderer()).release();
                Stellar.LOGGER.error("Cannot create background renderer {}", entry.id(), e);
            }
        }
        count = plan.count();
        if (count > 0) vertices = uploadPoints(count, plan::generate, "Stellar background");
        cached = bg;
    }

    static GpuBuffer uploadPoints(int count, BackgroundProcessor.Generator generator, String label) {
        try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(4 * count * DefaultVertexFormat.POSITION_TEX_COLOR.getVertexSize())) {
            BufferBuilder b = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            generator.generate((x, y, z, size, argb, cloud) -> {
                // Signed UVs encode tangent offsets. Cloud centers are offset by one.
                float u = cloud ? 1 : 0;
                b.addVertex(x, y, z).setUv(u - size, -size).setColor(argb);
                b.addVertex(x, y, z).setUv(u + size, -size).setColor(argb);
                b.addVertex(x, y, z).setUv(u + size, size).setColor(argb);
                b.addVertex(x, y, z).setUv(u - size, size).setColor(argb);
            });
            try (MeshData mesh = b.buildOrThrow()) {
                return RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
            }
        }
    }

    static void draw(Background bg, Matrix4fc view, float angle, float brightness, float phase) {
        if (!bg.equals(cached)) clear();
        skyBrightness = brightness;
        if (brightness <= 0 || bg.processors().isEmpty()) return;
        try {
            if (cached == null) upload(bg);
        } catch (RuntimeException e) {
            clear();
            cached = bg;
            Stellar.LOGGER.error("Disabled failing background until next sky change", e);
            return;
        }
        if (vertices != null)
            drawPoints(vertices, count, new Matrix4f(view).rotateY(-(float) (Math.PI / 2)).rotateX(angle), brightness, phase);
        for (int i = 0; i < DYNAMIC.size(); ) {
            DynamicLayer layer = DYNAMIC.get(i);
            try {
                layer.renderer.draw(view, angle, brightness, phase);
                i++;
            } catch (RuntimeException e) {
                DYNAMIC.remove(i).release();
                Stellar.LOGGER.error("Disabled failing background renderer {}", layer.id, e);
            }
        }
    }

    static StarCatalog.Star sightedStar(Background background, Vec3 look, float angle, double pixel) {
        if (cached != background || skyBrightness <= 0) return null;
        for (DynamicLayer layer : DYNAMIC)
            if (layer.renderer instanceof StarCatalogRenderer catalog) {
                StarCatalog.Star target = catalog.sightedStar(look, angle, pixel, skyBrightness);
                if (target != null) return target;
            }
        return null;
    }

    static void drawPoints(GpuBuffer vertices, int count, Matrix4fc matrix, float brightness, float phase) {
        RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer index = indices.getBuffer(6 * count);
        GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms().writeTransform(matrix, new Vector4f(brightness), new Vector3f(), new Matrix4f().m00(2f / target.width).m11(2f / target.height).m22(phase));
        assert target.getColorTextureView() != null;
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Stellar background", target.getColorTextureView(), OptionalInt.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(StellarRenderPipelines.BACKGROUND);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(index, indices.type());
            pass.drawIndexed(0, 0, 6 * count, 1);
        }
    }
}
