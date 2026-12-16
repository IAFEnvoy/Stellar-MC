package com.iafenvoy.stellar.runtime.universe;

import net.minecraft.nbt.NbtOps;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Visual changes must not reset a running simulation. Keep body order because it indexes the state arrays.
 */
public final class SimulationKey {
    private SimulationKey() {
    }

    public static String of(String system, Definition definition) {
        StringBuilder parameters = new StringBuilder().append(definition.schema()).append('/').append(definition.mode())
                .append('/').append(definition.secondsPerTick()).append('/').append(definition.step())
                .append('/').append(definition.epsilon()).append('/').append(definition.collisions());
        if (definition.solver() != null)
            parameters.append(Solver.CODEC.encodeStart(NbtOps.INSTANCE, definition.solver()).getOrThrow());
        if (definition.relativity() != null)
            parameters.append(Relativity.CODEC.encodeStart(NbtOps.INSTANCE, definition.relativity()).getOrThrow());
        for (Body body : definition.bodies()) {
            parameters.append('/').append(body.id().length()).append(':').append(body.id()).append('/').append(body.radius())
                    .append('/').append(body.mass()).append(body.p()).append(body.v())
                    .append(body.origin()).append('/').append(body.locked()).append('/').append(body.azDeg())
                    .append('/').append(body.altDeg()).append('/').append(body.widthDeg());
            if (body.orbit() != null)
                parameters.append(Orbit.CODEC.encodeStart(NbtOps.INSTANCE, body.orbit()).getOrThrow());
        }
        return system + "/" + UUID.nameUUIDFromBytes(parameters.toString().getBytes(StandardCharsets.UTF_8));
    }
}
