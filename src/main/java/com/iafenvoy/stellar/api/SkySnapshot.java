package com.iafenvoy.stellar.api;

import java.util.List;
import java.util.Optional;

/**
 * Immutable dimension-wide observation. Safe to retain across ticks and use off-thread.
 * Simulation seconds may jump or rewind. The observer is absent for a purely static sky.
 * Daylight is the smoothed gameplay value in [0, 1]. Bodies are ordered farthest first
 * and exclude the observer and decorative background. Includes eclipses, excludes weather and terrain.
 */
public record SkySnapshot(String profileId, String dimensionId, String systemId, Optional<Observer> observer,
                          double simulationSeconds, double daylight, List<SkyBody> bodies) {
    public SkySnapshot {
        bodies = List.copyOf(bodies);
    }

    public record Observer(String id, double radiusMeters, double rotationRadians) {
    }

    public Optional<SkyBody> body(String id) {
        return this.bodies.stream().filter(body -> body.id().equals(id)).findFirst();
    }

    /**
     * An eclipsed source has at least part of its disk above the horizon.
     */
    public boolean isEclipsed() {
        return this.bodies.stream().anyMatch(b -> b.eclipseCoverage() > 0 && b.y() + Math.sin(b.angularRadiusRadians()) > 0);
    }

    /**
     * Dimensionless direct heating on a horizontal surface. Multiple stars can exceed 1.
     */
    public double directHeat() {
        double total = 0;
        for (SkyBody body : this.bodies) total += body.directHeat();
        return total;
    }
}
