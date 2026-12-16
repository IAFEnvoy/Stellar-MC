package com.iafenvoy.stellar.api.render;

import org.joml.Matrix4fc;

/**
 * Called after static backgrounds and before bodies. Do not retain or mutate the view matrix.
 */
@FunctionalInterface
public interface BackgroundLayerRenderer extends AutoCloseable {
    void draw(Matrix4fc view, float starAngle, float brightness, float phase);

    @Override
    default void close() {
    }
}
