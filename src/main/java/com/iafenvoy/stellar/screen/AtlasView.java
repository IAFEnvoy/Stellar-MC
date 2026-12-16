package com.iafenvoy.stellar.screen;


/**
 * Orthographic basis for coordinates relative to the camera focus.
 */
public final class AtlasView {
    private double c = 1, s, t = 1, b;

    public void rotate(double yaw, double tilt) {
        this.c = Math.cos(yaw);
        this.s = Math.sin(yaw);
        this.t = Math.cos(tilt);
        this.b = Math.sin(tilt);
    }

    public double x(double x, double y) {
        return this.c * x - this.s * y;
    }

    public double y(double x, double y, double z) {
        return this.t * (this.s * x + this.c * y) + this.b * z;
    }

    public double z(double x, double y, double z) {
        return this.t * z - this.b * (this.s * x + this.c * y);
    }
}
