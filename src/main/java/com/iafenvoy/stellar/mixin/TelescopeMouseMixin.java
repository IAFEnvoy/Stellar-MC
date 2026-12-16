package com.iafenvoy.stellar.mixin;

import com.iafenvoy.stellar.runtime.TelescopeState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MouseHandler.class)
public abstract class TelescopeMouseMixin {
    @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void stellar$turn(LocalPlayer player, double dx, double dy, Operation<Void> original) {
        if (!TelescopeState.turnTelescope(player, dx, dy)) original.call(player, dx, dy);
    }
}
