package com.iafenvoy.stellar.registry;

import com.iafenvoy.stellar.Stellar;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

@EventBusSubscriber(Dist.CLIENT)
public final class StellarRenderPipelines {
    public static final RenderPipeline BACKGROUND = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
             .withLocation(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "pipeline/background"))
             .withVertexShader(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "core/background"))
             .withFragmentShader(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "core/background"))
             .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
             .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS).build();
    public static final RenderPipeline CORONA = pipeline("corona");
    public static final RenderPipeline PLANET = pipeline("planet");
    public static final RenderPipeline BLACK_HOLE = pipeline("black_hole");

    @SubscribeEvent
    public static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(BACKGROUND);
        event.registerPipeline(CORONA);
        event.registerPipeline(PLANET);
        event.registerPipeline(BLACK_HOLE);
    }

    public static RenderPipeline pipeline(String name) {
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "pipeline/" + name))
                .withVertexShader("core/position_tex")
                .withFragmentShader(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "core/" + name))
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withVertexFormat(DefaultVertexFormat.POSITION_TEX, VertexFormat.Mode.QUADS);
        builder.withSampler("Sampler0");
        return builder.build();
    }
}
