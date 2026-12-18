package com.crestlauncher.nullengine.render;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.stats.CullStats;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.HangingSignRenderer;
import net.minecraft.client.renderer.blockentity.SignRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Cached GPU rendering path for static block entities (closed chests and
 * signs including their front and back text).
 *
 * <p>Falls back cleanly to vanilla rendering when an Iris shader pack is
 * active, when a chest lid is animating/open, when a sign edit screen is open,
 * or when a block entity uses a custom non-vanilla renderer from another mod.
 */
public final class StaticBlockEntityRenderer {
    private static final BlockEntityCacheKey LOOKUP_KEY = BlockEntityCacheKey.createScratch();
    private static boolean baking;

    private StaticBlockEntityRenderer() {
    }

    /**
     * Attempts to render a static block entity from the GPU vertex buffer cache.
     *
     * @return {@code true} if rendered from cache, {@code false} to fall back
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean tryRenderCached(BlockEntity blockEntity, float partialTick,
                                          PoseStack poseStack, MultiBufferSource bufferSource,
                                          BlockEntityRenderer renderer) {
        if (baking) {
            return false;
        }
        Config cfg = Config.get();
        if (!cfg.enabled || !cfg.cacheStaticBlockEntities || !RenderCompat.canUseCustomPipeline()) {
            return false;
        }
        if (blockEntity == null || blockEntity.isRemoved()) {
            return false;
        }
        Level level = blockEntity.getLevel();
        if (level == null) {
            return false;
        }
        RenderCacheManager.checkLevel(level);

        int packedLight = LevelRenderer.getLightColor(level, blockEntity.getBlockPos());
        int packedOverlay = OverlayTexture.NO_OVERLAY;

        if (blockEntity instanceof ChestBlockEntity chest) {
            if (renderer.getClass() != ChestRenderer.class || chest.getOpenNess(partialTick) > 0.0f
                    || chest.getBlockState().getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                if (cfg.benchStats) {
                    CullStats.blockEntityCacheFallback();
                }
                return false;
            }
            LOOKUP_KEY.setForChest(chest, packedLight, packedOverlay);
        } else if (blockEntity instanceof HangingSignBlockEntity hangingSign) {
            if (renderer.getClass() != HangingSignRenderer.class
                    || Minecraft.getInstance().screen instanceof AbstractSignEditScreen) {
                if (cfg.benchStats) {
                    CullStats.blockEntityCacheFallback();
                }
                return false;
            }
            LOOKUP_KEY.setForSign(hangingSign, packedLight, packedOverlay);
        } else if (blockEntity instanceof SignBlockEntity sign) {
            if (renderer.getClass() != SignRenderer.class
                    || Minecraft.getInstance().screen instanceof AbstractSignEditScreen) {
                if (cfg.benchStats) {
                    CullStats.blockEntityCacheFallback();
                }
                return false;
            }
            LOOKUP_KEY.setForSign(sign, packedLight, packedOverlay);
        } else {
            return false;
        }

        List<CachedGeometry> cached = RenderCacheManager.getBlockEntity(LOOKUP_KEY);
        if (cached == null) {
            if (cfg.benchStats) {
                CullStats.blockEntityCacheMiss();
            }
            PoseStack bakeStack = new PoseStack();
            RecordingMultiBufferSource recorder = new RecordingMultiBufferSource();
            baking = true;
            try {
                Minecraft.getInstance().getBlockEntityRenderDispatcher().render(blockEntity, 0.0f, bakeStack, recorder);
            } catch (RuntimeException e) {
                recorder.discardAll();
                if (cfg.benchStats) {
                    CullStats.blockEntityCacheFallback();
                }
                return false;
            } finally {
                baking = false;
            }
            if (recorder.isAborted()) {
                recorder.discardAll();
                if (cfg.benchStats) {
                    CullStats.blockEntityCacheFallback();
                }
                return false;
            }
            cached = recorder.bakeAndUpload();
            if (cached.isEmpty()) {
                return false;
            }
            RenderCacheManager.putBlockEntity(LOOKUP_KEY.copy(), cached);
        } else if (cfg.benchStats) {
            CullStats.blockEntityCacheHit();
        }

        Matrix4f modelView = poseStack.last().pose();
        if (cfg.blockEntityInstancing) {
            for (int i = 0; i < cached.size(); i++) {
                InstancedBatchQueue.enqueue(cached.get(i), modelView);
            }
        } else {
            Matrix4f projection = Minecraft.getInstance().gameRenderer.getProjectionMatrix(Minecraft.getInstance().options.fov().get());
            for (int i = 0; i < cached.size(); i++) {
                cached.get(i).draw(modelView, projection);
            }
        }
        return true;
    }
}
