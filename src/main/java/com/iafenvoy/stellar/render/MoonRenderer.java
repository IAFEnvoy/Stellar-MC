package com.iafenvoy.stellar.render;

import com.iafenvoy.stellar.api.render.BodyRenderContext;
import com.iafenvoy.stellar.api.render.BodyRenderer;
import com.iafenvoy.stellar.data.MoonPhase;
import com.iafenvoy.stellar.data.body.MoonBodyRenderer;
import net.minecraft.resources.Identifier;

final class MoonRenderer implements BodyRenderer {
    private final Identifier[] frames = new Identifier[16];

    MoonRenderer(MoonBodyRenderer config) {
        Identifier base = config.texture();
        for (int i = 0; i < this.frames.length; i++) this.frames[i] = MoonPhase.texture(base, i);
    }

    @Override
    public void draw(BodyRenderContext ctx) {
        BodyQuads.corona(ctx, this.frames[ctx.point().phase()]);
    }
}
