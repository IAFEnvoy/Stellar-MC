package com.iafenvoy.stellar.render;

import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Keep the entire view frame, including screen right at the zenith. Angles exposed to MC are degrees.
 */
public final class TelescopeMount {
    private final Quaterniond view = new Quaterniond();
    private final Vector3d axis = new Vector3d();
    private double heading;
    private double phase;
    private float pitch, roll;

    public TelescopeMount(float yaw, float pitch, double phase) {
        this.heading = Math.toRadians(yaw);
        this.pitch = pitch;
        this.phase = phase;
        this.view.rotationYXZ(Math.PI - this.heading, -Math.toRadians(pitch), 0);
    }

    public void follow(double nextPhase) {
        // Universe.sky projects the observer's spin onto the world XY plane.
        this.view.rotateLocalZ(Math.IEEEremainder(nextPhase - this.phase, Math.TAU)).normalize();
        this.phase = nextPhase;
        this.updateAngles();
    }

    public void turn(double rightDegrees, double downDegrees) {
        this.view.rotateY(-Math.toRadians(rightDegrees)).rotateX(-Math.toRadians(downDegrees)).normalize();
        this.updateAngles();
    }

    private void updateAngles() {
        this.view.transform(this.axis.set(0, 0, -1));
        double horizontal = Math.hypot(this.axis.x, this.axis.z);
        if (horizontal > 1e-10)
            this.heading += Math.IEEEremainder(Math.atan2(-this.axis.x, this.axis.z) - this.heading, Math.TAU);
        double elevation = Math.atan2(-this.axis.y, horizontal);
        this.pitch = (float) Math.toDegrees(elevation);
        // Remove yaw and pitch from camera right. The residual roll cancels the pole's 180° yaw change.
        this.view.transform(this.axis.set(1, 0, 0)).rotateY(this.heading - Math.PI).rotateX(elevation);
        this.roll = (float) -Math.toDegrees(Math.atan2(this.axis.y, this.axis.x));
    }

    public float yaw() {
        return (float) Math.toDegrees(this.heading);
    }

    public float pitch() {
        return this.pitch;
    }

    public float roll() {
        return this.roll;
    }
}
