package com.crestlauncher.nullengine.render;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.stats.CullStats;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Cached GPU rendering path for resting entities (armor stands and item frames).
 *
 * <p><b>Zero-allocation cache hits:</b> uses a shared scratch
 * {@link EntityCacheKey} for lookups and writes instance matrices directly into
 * {@link InstancedBatchQueue}'s flat {@code float[]} buffer. Only cache misses
 * allocate an immutable key copy and bake the GPU buffer.
 *
 * <p>Falls back cleanly to vanilla for invisibility, glowing, hurt overlay,
 * fire, wobble/hit animation, movement, enchantment glint, filled maps, custom
 * non-vanilla renderers, or active Iris shader packs.
 */
public final class StaticEntityRenderer {
    private static final long ARMOR_STAND_HIT_COOLDOWN_TICKS = 10L;

    private static final EquipmentSlot[] ARMOR_STAND_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };

    private static final EntityCacheKey LOOKUP_KEY = EntityCacheKey.createScratch();

    private StaticEntityRenderer() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean tryRenderCached(Entity entity, float yaw, float partialTick,
                                          PoseStack poseStack, MultiBufferSource bufferSource,
                                          int packedLight, EntityRenderer renderer) {
        Config cfg = Config.get();
        if (!cfg.enabled || !cfg.cacheStaticEntities || !RenderCompat.canUseCustomPipeline()) {
            return false;
        }
        if (entity.isInvisible() || entity.isCurrentlyGlowing() || entity.isOnFire()
                || entity.isVehicle() || entity.isPassenger() || entity.hasCustomName()) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return false;
        }
        RenderCacheManager.checkLevel(mc.level);

        if (entity instanceof ArmorStand stand) {
            if (!canCacheArmorStand(stand, renderer, mc.level.getGameTime())) {
                if (cfg.benchStats) {
                    CullStats.entityCacheFallback();
                }
                return false;
            }
            LOOKUP_KEY.setForArmorStand(stand, packedLight);
        } else if (entity instanceof ItemFrame frame) {
            if (!canCacheItemFrame(frame, renderer)) {
                if (cfg.benchStats) {
                    CullStats.entityCacheFallback();
                }
                return false;
            }
            LOOKUP_KEY.setForItemFrame(frame, packedLight);
        } else {
            return false;
        }

        List<CachedGeometry> cached = RenderCacheManager.getEntity(LOOKUP_KEY);
        if (cached == null) {
            if (cfg.benchStats) {
                CullStats.entityCacheMiss();
            }
            PoseStack bakeStack = new PoseStack();
            RecordingMultiBufferSource recorder = new RecordingMultiBufferSource();
            try {
                renderer.render(entity, yaw, 0.0f, bakeStack, recorder, packedLight);
            } catch (RuntimeException e) {
                recorder.discardAll();
                if (cfg.benchStats) {
                    CullStats.entityCacheFallback();
                }
                return false;
            }
            if (recorder.isAborted()) {
                recorder.discardAll();
                if (cfg.benchStats) {
                    CullStats.entityCacheFallback();
                }
                return false;
            }
            cached = recorder.bakeAndUpload();
            if (cached.isEmpty()) {
                return false;
            }
            RenderCacheManager.putEntity(LOOKUP_KEY.copy(), cached);
        } else if (cfg.benchStats) {
            CullStats.entityCacheHit();
        }

        Matrix4f modelView = poseStack.last().pose();
        if (cfg.entityInstancing) {
            for (int i = 0; i < cached.size(); i++) {
                InstancedBatchQueue.enqueue(cached.get(i), modelView);
            }
        } else {
            Matrix4f projection = RenderSystem.getProjectionMatrix();
            for (int i = 0; i < cached.size(); i++) {
                cached.get(i).draw(modelView, projection);
            }
        }
        return true;
    }

    private static boolean canCacheArmorStand(ArmorStand stand, EntityRenderer<?> renderer, long gameTime) {
        if (renderer.getClass() != ArmorStandRenderer.class) {
            return false;
        }
        if (stand.hurtTime > 0 || (gameTime - stand.lastHit) < ARMOR_STAND_HIT_COOLDOWN_TICKS) {
            return false;
        }
        if (stand.getX() != stand.xOld || stand.getY() != stand.yOld || stand.getZ() != stand.zOld
                || stand.getYRot() != stand.yRotO) {
            return false;
        }
        for (int i = 0; i < ARMOR_STAND_SLOTS.length; i++) {
            ItemStack stack = stand.getItemBySlot(ARMOR_STAND_SLOTS[i]);
            if (!stack.isEmpty() && stack.hasFoil()) {
                return false;
            }
        }
        return true;
    }

    private static boolean canCacheItemFrame(ItemFrame frame, EntityRenderer<?> renderer) {
        if (renderer.getClass() != ItemFrameRenderer.class) {
            return false;
        }
        if (frame.getX() != frame.xOld || frame.getY() != frame.yOld || frame.getZ() != frame.zOld) {
            return false;
        }
        ItemStack stack = frame.getItem();
        if (!stack.isEmpty() && (stack.hasFoil() || stack.is(Items.FILLED_MAP))) {
            return false;
        }
        return true;
    }
}
