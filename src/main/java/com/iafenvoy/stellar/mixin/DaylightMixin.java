package com.iafenvoy.stellar.mixin;

import com.iafenvoy.stellar.runtime.sky.SkyLighting;
import net.minecraft.core.Holder;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeLayer;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.timeline.Timeline;
import net.minecraft.world.timeline.Timelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnvironmentAttributeSystem.Builder.class)
public abstract class DaylightMixin {
    @Unique
    private Level stellar$level;

    @Shadow
    public abstract <Value> EnvironmentAttributeSystem.Builder addTimeBasedLayer(EnvironmentAttribute<Value> attribute, EnvironmentAttributeLayer.TimeBased<Value> layer);

    @Inject(method = "addDefaultLayers", at = @At("HEAD"))
    private void stellar$rememberLevel(Level level, CallbackInfoReturnable<EnvironmentAttributeSystem.Builder> cir) {
        this.stellar$level = level;
    }

    // Substitute only the daylight tracks. Biome, weather and lightning layers remain intact.
    @Inject(method = "addTimelineLayerForAttribute", at = @At("HEAD"), cancellable = true)
    private <T> void stellar$sampleDay(Holder<Timeline> timeline, EnvironmentAttribute<T> attribute, ClockManager clockManager, CallbackInfo ci) {
        Level level = this.stellar$level;
        if (level == null || !timeline.equals(Timelines.OVERWORLD_DAY)) return;
        if (attribute != EnvironmentAttributes.SKY_LIGHT_LEVEL && attribute != EnvironmentAttributes.SKY_LIGHT_FACTOR
                && attribute != EnvironmentAttributes.SKY_LIGHT_COLOR && attribute != EnvironmentAttributes.SKY_COLOR
                && attribute != EnvironmentAttributes.FOG_COLOR && attribute != EnvironmentAttributes.CLOUD_COLOR
                && attribute != EnvironmentAttributes.STAR_BRIGHTNESS && attribute != EnvironmentAttributes.SUNRISE_SUNSET_COLOR
                && attribute != EnvironmentAttributes.MONSTERS_BURN) return;
        ClockManager lighting = key -> {
            int ticks = SkyLighting.ticks(level);
            return ticks < 0 ? clockManager.getTotalTicks(key) : ticks;
        };
        this.addTimeBasedLayer(attribute, timeline.value().createTrackSampler(attribute, lighting));
        ci.cancel();
    }
}
