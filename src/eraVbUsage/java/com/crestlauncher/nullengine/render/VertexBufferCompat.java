package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.vertex.VertexBuffer;

/**
 * 1.20.0 - 1.21.1: {@code VertexBuffer} takes a {@code VertexBuffer.Usage}.
 */
final class VertexBufferCompat {
    private VertexBufferCompat() {
    }

    static VertexBuffer createStatic() {
        return new VertexBuffer(VertexBuffer.Usage.STATIC);
    }
}
