package com.crestlauncher.nullengine.cull;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/**
 * Primitive spatial hash index keyed by quantized cell coordinates
 * {@code (cellX, cellZ)}.
 *
 * <p>Uses fastutil's {@link Long2ObjectOpenHashMap} to eliminate boxed
 * {@code Long} keys during client-side spatial lookups and region tracking.
 * Strictly client-side; does <b>not</b> alter server-side entity collision.
 */
public final class SpatialHashGrid<T> {
    private final int shift;
    private final int maxCells;
    private final Long2ObjectOpenHashMap<T> cells;

    /**
     * @param cellShift bit shift defining cell width ({@code 1 << cellShift} blocks; e.g. 4 = 16x16 chunk)
     * @param maxCells  hard cap to prevent unbounded memory growth
     */
    public SpatialHashGrid(int cellShift, int maxCells) {
        this.shift = Math.max(0, cellShift);
        this.maxCells = Math.max(16, maxCells);
        this.cells = new Long2ObjectOpenHashMap<>(128);
    }

    public T get(double x, double z) {
        return cells.get(pack(toCell(x), toCell(z)));
    }

    public void put(double x, double z, T value) {
        if (cells.size() >= maxCells) {
            cells.clear();
        }
        cells.put(pack(toCell(x), toCell(z)), value);
    }

    public int size() {
        return cells.size();
    }

    public void clear() {
        cells.clear();
    }

    private int toCell(double coord) {
        int block = (int) Math.floor(coord);
        return block >> shift;
    }

    private static long pack(int cx, int cz) {
        return (cx & 0xFFFFFFFFL) | ((cz & 0xFFFFFFFFL) << 32);
    }
}
