package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.render.GameCompat;
import com.crestlauncher.nullengine.render.CameraCompat;
import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.render.FrameState;
import com.crestlauncher.nullengine.render.StaticBlockEntityRenderer;
import com.crestlauncher.nullengine.stats.CullStats;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Block-entity distance gate and Phase 2 cached GPU rendering hook for static
 * chests and signs (including their text).
 *
 * <p>{@code maxBlockEntityDistance <= 0} (default) keeps vanilla distance
 * behaviour. Beacons are exempt from distance culling. Also triggers
 * {@link CullStats#maybeLog} so pure block-entity scenes emit bench logs.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderDispatcherMixin {

    @Shadow
    public abstract <E extends BlockEntity> BlockEntityRenderer<E> getRenderer(E blockEntity);

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity> void nullengine$handleBlockEntity(E blockEntity, float partialTick,
                                                                      PoseStack poseStack,
                                                                      MultiBufferSource bufferSource,
                                                                      CallbackInfo ci) {
        Config cfg = Config.get();
        if (!cfg.enabled) {
            return;
        }
        if (cfg.benchStats) {
            CullStats.maybeLog(System.currentTimeMillis());
        }

        // 1) Opt-in distance cull (beacons exempt).
        if (cfg.maxBlockEntityDistance > 0.0 && !(blockEntity instanceof BeaconBlockEntity)) {
            double camX;
            double camY;
            double camZ;
            double limitSq;
            if (FrameState.isValid()) {
                camX = FrameState.camX();
                camY = FrameState.camY();
                camZ = FrameState.camZ();
                limitSq = FrameState.maxBlockEntityDistSq();
            } else {
                Vec3 camPos = CameraCompat.position(GameCompat.mainCamera(Minecraft.getInstance()));
                camX = camPos.x;
                camY = camPos.y;
                camZ = camPos.z;
                limitSq = cfg.maxBlockEntityDistance * cfg.maxBlockEntityDistance;
            }
            BlockPos pos = blockEntity.getBlockPos();
            double dx = pos.getX() + 0.5 - camX;
            double dy = pos.getY() + 0.5 - camY;
            double dz = pos.getZ() + 0.5 - camZ;
            if (limitSq > 0.0 && dx * dx + dy * dy + dz * dz > limitSq) {
                if (cfg.benchStats) {
                    CullStats.blockEntityCulled();
                }
                ci.cancel();
                return;
            }
        }

        // 2) Phase 2: cached GPU rendering for static chests & signs.
        if (cfg.cacheStaticBlockEntities) {
            BlockEntityRenderer<E> renderer = getRenderer(blockEntity);
            if (renderer != null && StaticBlockEntityRenderer.tryRenderCached(
                    blockEntity, partialTick, poseStack, bufferSource, renderer)) {
                ci.cancel();
            }
        }
    }
}
