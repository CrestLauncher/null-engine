package com.crestlauncher.nullengine.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.List;

/**
 * Submit-era recording stub: GPU caching is disabled on 1.21.9+/26.x
 * (see eraSub {@link CachedGeometry}), geometry is never recorded
 * (bakes are skipped by the eraSub static renderers), and callers
 * always fall back to vanilla submission.
 */
public final class RecordingMultiBufferSource implements SubmitNodeCollector {
    private boolean aborted;

    @Override
    public OrderedSubmitNodeCollector order(int order) {
        return new OrderedRecorder();
    }

    public boolean isAborted() {
        return aborted;
    }

    public void discardAll() {
        aborted = true;
    }

    public List<CachedGeometry> bakeAndUpload() {
        return List.of();
    }

    private static final class OrderedRecorder implements OrderedSubmitNodeCollector {
        @Override
        public void submitCustomGeometry(PoseStack poseStack, RenderType renderType,
                                         SubmitNodeCollector.CustomGeometryRenderer renderer) {
        }
    }
}
