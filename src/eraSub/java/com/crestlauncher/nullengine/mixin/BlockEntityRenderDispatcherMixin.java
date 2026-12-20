package com.crestlauncher.nullengine.mixin;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Submit-era (1.21.9+ / 26.x) stub. The shared version targets the pre-1.21.9
 * {@code render(E, float, PoseStack, MultiBufferSource)} method and the
 * one-parameter {@code BlockEntityRenderer<E>}, neither of which exists once
 * rendering moved to render states and submit calls. Block-entity distance
 * culling is therefore inactive on this era until it is ported.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {
}
