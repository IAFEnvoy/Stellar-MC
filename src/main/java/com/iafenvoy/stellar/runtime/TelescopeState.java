package com.iafenvoy.stellar.runtime;

import com.iafenvoy.stellar.mixin.SkyAccess;
import com.iafenvoy.stellar.network.payload.BackgroundS2CPayload;
import com.iafenvoy.stellar.network.payload.SkyS2CPayload;
import com.iafenvoy.stellar.registry.StellarItems;
import com.iafenvoy.stellar.render.StellarSkyRenderer;
import com.iafenvoy.stellar.render.TelescopeMount;
import com.iafenvoy.stellar.runtime.sky.SkyLighting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(Dist.CLIENT)
public final class TelescopeState {
    public static BackgroundS2CPayload backdrop;
    public static TelescopeMount mount;
    public static int zoom = 12;

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SkyLighting.clientFrame = null;
        backdrop = null;
        mount = null;
        StellarSkyRenderer.clear();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!scoping()) {
            zoom = 12;
            mount = null;
        }
    }

    @SubscribeEvent
    public static void onComputeAngle(ViewportEvent.ComputeCameraAngles event) {
        if (mount != null && scoping()) event.setRoll(event.getRoll() + mount.roll());
    }

    @SubscribeEvent
    public static void onMouseScrolling(InputEvent.MouseScrollingEvent event) {
        if (scoping() && event.getAccumulatedScrollY() != 0) {
            zoom = Math.clamp(zoom + event.getAccumulatedScrollY(), 0, 40);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (scoping() && event.usedConfiguredFov())
            event.setFOV((float) Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(event.getFOV()) / 2) / power())));
    }

    @SubscribeEvent
    public static void onComputePlayerTurn(CalculatePlayerTurnEvent event) {
        if (scoping())
            event.setMouseSensitivity(((event.getMouseSensitivity() * 0.6 + 0.2) / Math.cbrt(power()) - 0.2) / 0.6);
    }

    @SubscribeEvent
    public static void onRenderLevel(ExtractLevelRenderStateEvent event) {
        SkyS2CPayload packet = SkyLighting.clientFrame;
        LevelRenderState state = event.getRenderState();
        if (packet == null || !packet.enabled() || !packet.dimension().equals(event.getLevel().dimension().identifier().toString()) || state.customSkyboxRenderer != null)
            return;
        SkyRenderer renderer = ((SkyAccess) event.getLevelRenderer()).stellar$getSky();
        if (renderer != null) {
            float partial = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
            long ticks = event.getLevel().getGameTime();
            float phase = (ticks % 80 + partial) * (float) (Math.TAU / 80);
            BackgroundS2CPayload bg = backdrop;
            if (bg != null && bg.epoch() == packet.epoch() && bg.dimension().equals(packet.dimension()))
                state.customSkyboxRenderer = new StellarSkyRenderer.Sky(renderer, packet, phase, ticks + (double) partial, bg);
        }
    }

    public static void receiveSky(SkyS2CPayload next) {
        SkyS2CPayload previous = SkyLighting.clientFrame;
        SkyLighting.clientFrame = next;
        Minecraft mc = Minecraft.getInstance();
        assert mc.player != null;
        if (previous == null || !previous.enabled() || !next.enabled() || previous.epoch() != next.epoch()
                || !previous.dimension().equals(next.dimension()) || !scoping()
                || !mc.player.level().dimension().identifier().toString().equals(next.dimension())) {
            mount = null;
            return;
        }
        LocalPlayer player = mc.player;
        if (mount == null || player.getYRot() != mount.yaw() || player.getXRot() != mount.pitch())
            mount = new TelescopeMount(player.getYRot(), player.getXRot(), previous.observerPhase());
        mount.follow(next.observerPhase());
        applyMount(player);
    }

    public static boolean turnTelescope(LocalPlayer player, double dx, double dy) {
        if (mount == null || !scoping()) return false;
        if (dx != 0 || dy != 0) {
            mount.turn(dx * 0.15, dy * 0.15);
            applyMount(player);
        }
        return true;
    }

    private static void applyMount(LocalPlayer player) {
        // The sky changes in packet-sized steps. Do not interpolate across the pole between packets.
        player.setYRot(player.yRotO = mount.yaw());
        player.setXRot(player.xRotO = mount.pitch());
    }

    public static double power() {
        return Math.pow(2, zoom / 4.0);
    }

    public static boolean scoping() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.screen == null && mc.isWindowActive() && mc.options.getCameraType().isFirstPerson()
                && mc.player.isUsingItem() && StellarItems.isTelescope(mc.player.getUseItem());
    }
}
