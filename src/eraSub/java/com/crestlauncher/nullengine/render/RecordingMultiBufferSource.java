package com.crestlauncher.nullengine.render;

import java.util.List;

/**
 * Submit-era (1.21.9+ / 26.x) placeholder. GPU geometry caching is disabled on
 * this era, so nothing is ever recorded and callers always fall back to vanilla.
 *
 * <p>Deliberately a plain class: it does not implement {@code SubmitNodeCollector}
 * (a large interface that changes between 1.21.9 and 26.x) and imports no
 * Minecraft types, so it compiles on every submit-era version.
 */
public final class RecordingMultiBufferSource {
    private boolean aborted;

    public boolean isAborted() {
        return aborted;
    }

    public void discardAll() {
        aborted = true;
    }

    public List<CachedGeometry> bakeAndUpload() {
        return List.of();
    }
}
