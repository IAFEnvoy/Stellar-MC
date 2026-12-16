package com.iafenvoy.stellar.runtime.sky;

import com.iafenvoy.stellar.network.payload.SkyS2CPayload;
import com.iafenvoy.stellar.runtime.universe.State;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

record SkyFrame(Map<String, State> states, Map<String, SkyS2CPayload> skies, String faults,
                Map<String, List<Vec3>> coordinates, Map<String, Double> phases, Map<String, Double> targets) {
}
