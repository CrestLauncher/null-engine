package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.vertex.VertexBuffer;

/**
 * 1.19.3 - 1.19.4: {@code VertexBuffer} has only the no-argument constructor
 * ({@code VertexBuffer.Usage} was introduced in 1.20).
 */
final class VertexBufferCompat {
    private VertexBufferCompat() {
    }

    static VertexBuffer createStatic() {
        return new VertexBuffer();
    }
}
