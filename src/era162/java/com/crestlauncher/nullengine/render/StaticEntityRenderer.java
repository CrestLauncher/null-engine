package com.crestlauncher.nullengine.render;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.stats.CullStats;
import com.crestlauncher.nullengine.util.ObjectPool;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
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
 * <p><b>Two-tier zero-allocation cache (v1.2.0):</b>
 * <ol>
 *   <li><b>Direct per-entity tick cache</b> ({@code FAST_ENTITY_CACHE}): backed by
 *       fastutil's {@link Int2ObjectOpenHashMap} to eliminate boxed {@code Integer}
 *       allocations on every frame.</li>
 *   <li><b>Shared LRU geometry cache</b> ({@link RenderCacheManager}): key-based
 *       lookup using a reusable scratch {@link EntityCacheKey} so identical
 *       resting entities share one GPU buffer for hardware instancing.</li>
 * </ol>
 */
public final class StaticEntityRenderer {
    private static final long ARMOR_STAND_HIT_COOLDOWN_TICKS = 10L;
    private static final int MAX_FAST_ENTRIES = 16_384;

    private static final EquipmentSlot[] ARMOR_STAND_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };

    private static final EntityCacheKey LOOKUP_KEY = EntityCacheKey.createScratch();
    private static final Matrix4f SCRATCH_MV = new Matrix4f();
    private static final ObjectPool<PoseStack> POSE_STACK_POOL = new ObjectPool<>(8, PoseStack::new);
    private static final Int2ObjectOpenHashMap<DirectEntry> FAST_ENTITY_CACHE = new Int2ObjectOpenHashMap<>(512);
    private static long lastClearTick = Long.MIN_VALUE;
    private static net.minecraft.world.level.Level lastLevel;
    private static boolean baking;

    private StaticEntityRenderer() {
    }

    public static void clearFastCache() {
        FAST_ENTITY_CACHE.clear();
        POSE_STACK_POOL.clear();
        lastClearTick = Long.MIN_VALUE;
        lastLevel = null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static boolean tryRenderCached(Entity entity, float yaw, float partialTick,
                                          PoseStack poseStack, double x, double y, double z,
                                          MultiBufferSource bufferSource, int packedLight,
                                          EntityRenderer renderer) {
        if (baking) {
            return false;
        }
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
        long gameTime = mc.level.getGameTime();
        if (mc.level != lastLevel) {
            FAST_ENTITY_CACHE.clear();
            lastLevel = mc.level;
        }
        RenderCacheManager.checkLevel(mc.level);

        if (gameTime != lastClearTick && FAST_ENTITY_CACHE.size() > MAX_FAST_ENTRIES) {
            FAST_ENTITY_CACHE.clear();
            lastClearTick = gameTime;
        }

        // Tier 1: Direct per-entity ID cache within the same game tick (0 boxing, 0 equipment/pose reads).
        int entityId = entity.getId();
        DirectEntry direct = FAST_ENTITY_CACHE.get(entityId);
        List<CachedGeometry> cached = null;
        if (direct != null
                && direct.gameTime == gameTime
                && direct.packedLight == packedLight
                && direct.yaw == yaw
                && direct.rendererClass == renderer.getClass()
                && !direct.geometries.isEmpty()
                && !direct.geometries.get(0).isClosed()) {
            cached = direct.geometries;
            if (cfg.benchStats) {
                CullStats.entityCacheHit();
            }
        } else {
            if (entity instanceof ArmorStand stand) {
                if (!canCacheArmorStand(stand, renderer, gameTime)) {
                    FAST_ENTITY_CACHE.remove(entityId);
                    if (cfg.benchStats) {
                        CullStats.entityCacheFallback();
                    }
                    return false;
                }
                LOOKUP_KEY.setForArmorStand(stand, packedLight);
            } else if (entity instanceof ItemFrame frame) {
                if (!canCacheItemFrame(frame, renderer)) {
                    FAST_ENTITY_CACHE.remove(entityId);
                    if (cfg.benchStats) {
                        CullStats.entityCacheFallback();
                    }
                    return false;
                }
                LOOKUP_KEY.setForItemFrame(frame, packedLight);
            } else {
                return false;
            }

            // Tier 2: Shared LRU geometry cache (hardware-instanced across identical entities).
            cached = RenderCacheManager.getEntity(LOOKUP_KEY);
            if (cached == null) {
                if (cfg.benchStats) {
                    CullStats.entityCacheMiss();
                }
                PoseStack bakeStack = POSE_STACK_POOL.acquire();
                bakeStack.setIdentity();
                RecordingMultiBufferSource recorder = new RecordingMultiBufferSource();
                baking = true;
                try {
                    Minecraft.getInstance().getEntityRenderDispatcher()
                            .render(entity, 0.0, 0.0, 0.0, yaw, bakeStack, recorder, packedLight);
                } catch (RuntimeException e) {
                    recorder.discardAll();
                    if (cfg.benchStats) {
                        CullStats.entityCacheFallback();
                    }
                    return false;
                } finally {
                    baking = false;
                    bakeStack.setIdentity();
                    POSE_STACK_POOL.release(bakeStack);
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

            if (direct == null) {
                if (FAST_ENTITY_CACHE.size() < MAX_FAST_ENTRIES) {
                    FAST_ENTITY_CACHE.put(entityId, new DirectEntry(gameTime, packedLight, yaw, renderer.getClass(), cached));
                }
            } else {
                direct.gameTime = gameTime;
                direct.packedLight = packedLight;
                direct.yaw = yaw;
                direct.rendererClass = renderer.getClass();
                direct.geometries = cached;
            }
        }

        if (cfg.batchStaticRegions) {
            EntityRegionCache.recordStatic(entity.getX(), entity.getZ(), gameTime);
        }
        Matrix4f modelView = SCRATCH_MV.set(poseStack.last().pose()).translate((float) x, (float) y, (float) z);
        if (cfg.entityInstancing) {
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

    private static boolean canCacheArmorStand(ArmorStand stand, EntityRenderer<?, ?> renderer, long gameTime) {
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

    private static boolean canCacheItemFrame(ItemFrame frame, EntityRenderer<?, ?> renderer) {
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

    private static final class DirectEntry {
        long gameTime;
        int packedLight;
        float yaw;
        Class<?> rendererClass;
        List<CachedGeometry> geometries;

        DirectEntry(long gameTime, int packedLight, float yaw,
                    Class<?> rendererClass, List<CachedGeometry> geometries) {
            this.gameTime = gameTime;
            this.packedLight = packedLight;
            this.yaw = yaw;
            this.rendererClass = rendererClass;
            this.geometries = geometries;
        }
    }
}
