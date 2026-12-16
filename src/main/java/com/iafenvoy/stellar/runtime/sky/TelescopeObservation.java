package com.iafenvoy.stellar.runtime.sky;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.network.payload.SkyS2CPayload;
import com.iafenvoy.stellar.registry.StellarItems;
import com.iafenvoy.stellar.runtime.universe.Point;
import com.iafenvoy.stellar.runtime.universe.Universe;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.WeakHashMap;

public final class TelescopeObservation {
    private static final Identifier STAR = Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "look_at_star");

    private record Exposure(DimensionBinding binding, String body, int tick) {
    }

    private final WeakHashMap<ServerPlayer, Exposure> exposures = new WeakHashMap<>();

    void tick(MinecraftServer server, ServerPlayer player, SkyS2CPayload sky, DimensionBinding binding, Universe system) {
        if (sky == null || system == null || !player.isUsingItem() || !StellarItems.isTelescope(player.getUseItem())) {
            this.exposures.remove(player);
            return;
        }
        Vec3 look = player.getLookAngle();
        Point target = system.sightedBody(sky.points(), look.x, look.y, look.z);
        int duration = system.blindnessTicks(target);
        if (duration == 0 || !clearView(player, look)) {
            this.exposures.remove(player);
            return;
        }
        int now = server.getTickCount();
        Exposure previous = this.exposures.get(player);
        if (previous != null && previous.binding == binding && previous.body.equals(target.bodyId()) && now - previous.tick < 10 && player.hasEffect(MobEffects.BLINDNESS))
            return;
        this.exposures.put(player, new Exposure(binding, target.bodyId(), now));
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, duration));
        AdvancementHolder advancement = server.getAdvancements().get(STAR);
        if (advancement != null) player.getAdvancements().award(advancement, "look_at_star");
    }

    public static boolean clearView(Player player, Vec3 look) {
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(look.scale(256));
        ClipContext ray = new ClipContext(eye, end, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player);
        // Stop at the edge of loaded terrain without requesting new chunks.
        return BlockGetter.traverseBlocks(eye, end, ray, (context, pos) -> {
            if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos)) return true;
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) return null;
            return context.getBlockShape(state, level, pos).clip(eye, end, pos) == null ? null : Boolean.FALSE;
        }, _ -> true);
    }
}
