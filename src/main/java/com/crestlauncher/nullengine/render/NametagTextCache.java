package com.crestlauncher.nullengine.render;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded LRU cache for measured nametag text widths (Phase 3 CPU fast path).
 *
 * <p>Avoids repeating {@link Font#width(net.minecraft.network.chat.FormattedText)}
 * layout walks every frame for unchanged player and mob nametags. Does not
 * duplicate Sodium's vertex writer or ImmediatelyFast's batching/atlas work.
 *
 * <p>Cleared on resource reload (font glyph metrics can change). Gated behind
 * {@code fastEntityTransforms} (default {@code false}) until profiled in-game
 * with {@code spark}.
 */
public final class NametagTextCache {
    private static final int MAX_ENTRIES = 1024;

    private static final LinkedHashMap<Component, Integer> WIDTH_CACHE =
            new LinkedHashMap<>(128, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Component, Integer> eldest) {
                    return size() > MAX_ENTRIES;
                }
            };

    private static Font lastFont;

    private NametagTextCache() {
    }

    public static int getWidth(Font font, Component text) {
        if (font != lastFont) {
            clear();
            lastFont = font;
        }
        Integer cached = WIDTH_CACHE.get(text);
        if (cached != null) {
            return cached;
        }
        int width = font.width(text);
        WIDTH_CACHE.put(text, width);
        return width;
    }

    public static void clear() {
        WIDTH_CACHE.clear();
        lastFont = null;
    }
}
