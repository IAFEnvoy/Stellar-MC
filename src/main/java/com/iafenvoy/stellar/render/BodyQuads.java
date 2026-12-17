package com.iafenvoy.stellar.render;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.api.render.BodyRenderContext;
import com.iafenvoy.stellar.api.render.BodyRenderer;
import com.iafenvoy.stellar.data.body.*;
import com.iafenvoy.stellar.event.CreateBodyRendererEvent;
import com.iafenvoy.stellar.registry.StellarRenderPipelines;
import com.iafenvoy.stellar.runtime.universe.Orientation;
import com.iafenvoy.stellar.runtime.universe.Point;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.OptionalDouble;
import java.util.OptionalInt;

@EventBusSubscriber(Dist.CLIENT)
public final class BodyQuads {
    private BodyQuads() {
    }

    private static GpuBuffer quad;

    public static void clear() {
        if (quad != null) {
            quad.close();
            quad = null;
        }
    }

    private static GpuBuffer quad() {
        if (quad == null)
            try (ByteBufferBuilder bytes = ByteBufferBuilder.exactlySized(4 * DefaultVertexFormat.POSITION_TEX.getVertexSize())) {
                BufferBuilder b = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
                b.addVertex(-1, 0, -1).setUv(0, 0);
                b.addVertex(1, 0, -1).setUv(1, 0);
                b.addVertex(1, 0, 1).setUv(1, 1);
                b.addVertex(-1, 0, 1).setUv(0, 1);
                try (MeshData mesh = b.buildOrThrow()) {
                    quad = RenderSystem.getDevice().createBuffer(() -> "Stellar quad", GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer());
                }
            }
        return quad;
    }

    @SubscribeEvent
    public static void create(CreateBodyRendererEvent event) {
        switch (event.config()) {
            case BlackHoleBodyRenderer hole -> event.setRenderer(new BlackHoleRenderer(hole));
            case MoonBodyRenderer moon -> event.setRenderer(new MoonRenderer(moon));
            case CoronaBodyRenderer star ->
                    event.setRenderer(texturedRenderer(star.texture(), StellarRenderPipelines.CORONA));
            case PlanetBodyRenderer planet ->
                    event.setRenderer(texturedRenderer(planet.texture(), StellarRenderPipelines.PLANET));
            case SatelliteBodyRenderer satellite ->
                    event.setRenderer(texturedRenderer(satellite.texture(), StellarRenderPipelines.PLANET));
            default -> {
            } // Extension listeners handle their own configuration types.
        }
    }

    private static BodyRenderer texturedRenderer(Identifier texture, RenderPipeline pipeline) {
        return ctx -> textured(ctx, texture, pipeline);
    }

    static void corona(BodyRenderContext ctx, Identifier texture) {
        textured(ctx, texture, StellarRenderPipelines.CORONA);
    }

    static void silhouette(BodyRenderContext ctx) {
        textured(ctx, Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "moon"), StellarRenderPipelines.CORONA);
    }

    private static void textured(BodyRenderContext ctx, Identifier texture, RenderPipeline pipeline) {
        Point p = ctx.point();
        if (pipeline == StellarRenderPipelines.PLANET) {
            float distanceFade = p.distanceVisibility();
            if (distanceFade < 1)
                ctx = new BodyRenderContext(p, ctx.view(), ctx.pixel(), ctx.opacity() * distanceFade, ctx.ticks());
        }
        float visibility = 1;
        if (p.light().satellite() && !p.silhouette()) {
            visibility = (float) Math.clamp(Math.max((p.size() / ctx.pixel() - .003) * 8, (.001 / ctx.pixel() - 6) / 40), 0, 1);
            if (visibility == 0) return;
        }
        double extent = Math.max(14 * ctx.pixel(), p.size() * (pipeline == StellarRenderPipelines.CORONA ? 5 : 2.5));
        Matrix4f matrix = transform(ctx, extent);
        Matrix4f params = new Matrix4f().m00((float) (p.size() / extent)).m11(p.light().power() * visibility);
        if (p.silhouette()) params.m01(1);
        if (p.star()) params.m02((float) p.coverage());
        if (p.orientation().isPresent()) {
            Orientation orientation = p.orientation().get();
            matrix.rotateY(orientation.rotation());
            if (orientation.rings()) params.m22(orientation.opening()).m33(2.34f);
        }
        AbstractTexture image = Minecraft.getInstance().getTextureManager().getTexture(texture.withPath(path -> "textures/sky/" + path + ".png"));
        draw(ctx, pipeline, matrix, params, image.getTextureView(), image.getSampler());
    }

    static Matrix4f transform(BodyRenderContext ctx, double extent) {
        Point p = ctx.point();
        float width = (float) (100 * extent);
        return new Matrix4f(ctx.view()).translate((float) p.x() * 100, (float) p.y() * 100, (float) p.z() * 100)
                .rotateY((float) Math.atan2(p.x(), p.z())).rotateX((float) Math.acos(Math.clamp(p.y(), -1, 1))).scale(width, 1, width);
    }

    static void draw(BodyRenderContext ctx, RenderPipeline pipeline, Matrix4f matrix, Matrix4f params, GpuTextureView texture, GpuSampler sampler) {
        RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
        RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer index = indices.getBuffer(6);
        GpuBuffer vertices = quad();
        int rgb = ctx.point().light().rgb();
        GpuBufferSlice uniforms = RenderSystem.getDynamicUniforms().writeTransform(matrix, new Vector4f(((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, ctx.opacity()), new Vector3f(), params);
        assert target.getColorTextureView() != null;
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Stellar sky", target.getColorTextureView(), OptionalInt.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("DynamicTransforms", uniforms);
            pass.bindTexture("Sampler0", texture, sampler);
            pass.setVertexBuffer(0, vertices);
            pass.setIndexBuffer(index, indices.type());
            pass.drawIndexed(0, 0, 6, 1);
        }
    }
}
