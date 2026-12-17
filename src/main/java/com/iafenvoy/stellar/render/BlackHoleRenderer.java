package com.iafenvoy.stellar.render;

import com.iafenvoy.stellar.api.render.BodyRenderContext;
import com.iafenvoy.stellar.api.render.BodyRenderer;
import com.iafenvoy.stellar.data.body.BlackHoleBodyRenderer;
import com.iafenvoy.stellar.registry.StellarRenderPipelines;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;


final class BlackHoleRenderer implements BodyRenderer {
    private final float speed, tilt, lensing;
    // All lenses render sequentially, so only one full-resolution scratch texture is needed.
    private static TextureTarget skyCopy;

    BlackHoleRenderer(BlackHoleBodyRenderer config) {
        this.speed = config.rotationSpeed();
        this.tilt = (float) Math.toRadians(config.diskTilt());
        this.lensing = config.lensingStrength();
    }

    @Override
    public void draw(BodyRenderContext ctx) {
        RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
        if (skyCopy == null) skyCopy = new TextureTarget("Stellar lens", target.width, target.height, false);
        else if (skyCopy.width != target.width || skyCopy.height != target.height)
            skyCopy.resize(target.width, target.height);
        assert target.getColorTexture() != null;
        assert skyCopy.getColorTexture() != null;
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(target.getColorTexture(), skyCopy.getColorTexture(), 0, 0, 0, 0, 0, target.width, target.height);
        Matrix4f model = BodyQuads.transform(ctx, ctx.point().size() * 5).rotateY((float) Math.PI);
        float phase = (float) ((ctx.ticks() * this.speed % 80) * (Math.TAU / 80));
        Matrix4f params = new Matrix4f().m00(.2f).m11(ctx.point().light().power()).m22(phase).m33(this.lensing).m10(this.tilt);
        BodyQuads.draw(ctx, StellarRenderPipelines.BLACK_HOLE, model, params, skyCopy.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
    }

    @Override
    public void close() {
        if (skyCopy != null) skyCopy.destroyBuffers();
        skyCopy = null;
    }
}
