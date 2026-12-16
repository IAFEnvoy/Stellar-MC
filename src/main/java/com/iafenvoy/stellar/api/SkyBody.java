package com.iafenvoy.stellar.api;

import java.util.Optional;

/**
 * Local body ID and unit direction in Minecraft axes (+X east, +Y up, +Z south).
 * Angular radius includes visualScale but excludes the halo. Locked bodies have no
 * physical geometry. Star metadata remains present below the horizon and at zero weight.
 */
public record SkyBody(String id, double x, double y, double z, double angularRadiusRadians, Optional<Geometry> geometry,
                      Optional<Star> star) {
    /**
     * Distance from the observing surface to the body's center.
     */
    public record Geometry(double radiusMeters, double distanceMeters) {
    }

    /**
     * Distance weight follows daylight.fadeStart/maxDistance. Heat defaults to 1.
     */
    public record Star(double distanceWeight, double heat, double eclipseCoverage) {
        public Star(double distanceWeight, double heat) {
            this(distanceWeight, heat, 0);
        }
    }

    public double eclipseCoverage() {
        return this.star.map(Star::eclipseCoverage).orElse(0.0);
    }

    public double visibleLightFraction() {
        return 1 - this.eclipseCoverage();
    }

    public double altitudeRadians() {
        return Math.asin(Math.clamp(this.y, -1, 1));
    }

    /**
     * Projected contribution of the star center, independent of rendering and daylight smoothing.
     */
    public double directHeat() {
        if (this.star.isEmpty()) return 0;
        Star source = this.star.get();
        return Math.clamp(this.y, 0, 1) * source.distanceWeight * source.heat * this.visibleLightFraction();
    }
}
