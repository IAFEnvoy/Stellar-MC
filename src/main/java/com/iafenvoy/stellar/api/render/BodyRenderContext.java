package com.iafenvoy.stellar.api.render;

import com.iafenvoy.stellar.runtime.universe.Point;
import org.joml.Matrix4fc;

/**
 * Valid only during draw. The point carries direction, angular size, light, phase and eclipse data.
 */
public record BodyRenderContext(Point point, Matrix4fc view, double pixel, float opacity, double ticks) {
}
