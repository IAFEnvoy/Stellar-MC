package com.iafenvoy.stellar.data;

import net.minecraft.resources.Identifier;
import org.joml.Vector3d;

public final class MoonPhase {
    private MoonPhase() {
    }

    public static int frame(Vector3d light, Vector3d viewer) {
        double angle = light.angle(viewer);
        if (light.x * viewer.y - light.y * viewer.x < 0) angle = -angle;
        return Math.floorMod((int) Math.round(angle * 8 / Math.PI), 16);
    }

    public static float illumination(int frame) {
        return (float) (0.5 + 0.5 * Math.cos(frame * Math.PI / 8));
    }

    public static Identifier texture(Identifier base, int frame) {
        return frame == 0 ? base : base.withPath(path -> path + "_phase_" + frame);
    }
}
