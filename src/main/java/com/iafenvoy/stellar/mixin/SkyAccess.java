package com.iafenvoy.stellar.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelRenderer.class)
public interface SkyAccess {
    @Accessor("skyRenderer")
    SkyRenderer stellar$getSky();
}
