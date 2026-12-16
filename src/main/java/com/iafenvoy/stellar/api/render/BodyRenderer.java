package com.iafenvoy.stellar.api.render;

@FunctionalInterface
public interface BodyRenderer extends AutoCloseable {
    void draw(BodyRenderContext context);

    @Override
    default void close() {
    }
}
