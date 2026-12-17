package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.cull.CullMath;
import com.crestlauncher.nullengine.stats.CullStats;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Block-entity distance gate (chests, signs, beds, beacons, machines):
 * {@code maxBlockEntityDistance <= 0} (default) keeps vanilla behaviour.
 * Allocation-free; beacons are exempt because their beam renders far
 * beyond the block regardless of distance.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public class BlockEntityRenderDispatcherMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void nullengine$cullBlockEntity(BlockEntity blockEntity, float partialTick,
                                            PoseStack poseStack, MultiBufferSource bufferSource,
                                            CallbackInfo ci) {
        Config cfg = Config.get();
        if (!cfg.enabled || cfg.maxBlockEntityDistance <= 0.0) {
            return;
        }
        if (blockEntity instanceof net.minecraft.world.level.block.entity.BeaconBlockEntity) {
            return;
        }
        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        BlockPos pos = blockEntity.getBlockPos();
        double dx = pos.getX() + 0.5 - camPos.x;
        double dy = pos.getY() + 0.5 - camPos.y;
        double dz = pos.getZ() + 0.5 - camPos.z;
        if (CullMath.exceedsDistanceSq(dx, dy, dz, cfg.maxBlockEntityDistance)) {
            if (cfg.benchStats) {
                CullStats.blockEntityCulled();
            }
            ci.cancel();
        }
    }
}
