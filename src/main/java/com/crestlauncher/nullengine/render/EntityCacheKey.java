package com.crestlauncher.nullengine.render;

import net.minecraft.core.Direction;
import net.minecraft.core.Rotations;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;

/**
 * State key for cached resting entities (armor stands, item frames).
 *
 * <p><b>Zero-allocation lookup path:</b> callers reuse a thread-confined
 * {@link #lookup()} instance via {@link #setForArmorStand} /
 * {@link #setForItemFrame}. Only cache misses call {@link #copy()} to store
 * an immutable key in the LRU map. Avoids {@code Objects.hash} varargs and
 * per-frame boxing.
 *
 * <p>Era-varying accessors (item tag vs components, armor-stand flag names,
 * {@code Rotations} accessors) go through {@link EntityKeyAccess} direct
 * calls — never reflection-by-name, which Loom does not remap into
 * production (pre-26.x) jars and which therefore silently collapsed
 * differently posed/dyed/equipped stands onto one key.
 */
public final class EntityCacheKey {
    private static final EquipmentSlot[] ARMOR_STAND_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };

    private Class<?> entityClass;
    private int flags;
    private int packedLight;
    private int yawQuantized;
    private int poseHash;
    private int equipmentHash;
    private int hash;

    private EntityCacheKey() {
    }

    // Package-private for unit tests (same-package test constructs keys from parts).
    EntityCacheKey(Class<?> entityClass, int flags, int packedLight,
                   int yawQuantized, int poseHash, int equipmentHash, int hash) {
        this.entityClass = entityClass;
        this.flags = flags;
        this.packedLight = packedLight;
        this.yawQuantized = yawQuantized;
        this.poseHash = poseHash;
        this.equipmentHash = equipmentHash;
        this.hash = hash;
    }

    /** Creates a reusable scratch key for allocation-free lookups. */
    public static EntityCacheKey createScratch() {
        return new EntityCacheKey();
    }

    /** Returns an immutable snapshot of this key suitable for map insertion. */
    public EntityCacheKey copy() {
        return new EntityCacheKey(entityClass, flags, packedLight, yawQuantized, poseHash, equipmentHash, hash);
    }

    public EntityCacheKey setForArmorStand(ArmorStand stand, int packedLight) {
        int f = (stand.isSmall() ? 1 : 0)
                | (EntityKeyAccess.showArms(stand) ? 2 : 0)
                | (EntityKeyAccess.noBasePlate(stand) ? 4 : 0)
                | (stand.isMarker() ? 8 : 0);
        int yawQ = CacheKeyMath.yawQuantized(stand.getYRot());
        int pose = 17;
        pose = mixRotation(pose, stand.getHeadPose());
        pose = mixRotation(pose, stand.getBodyPose());
        pose = mixRotation(pose, stand.getLeftArmPose());
        pose = mixRotation(pose, stand.getRightArmPose());
        pose = mixRotation(pose, stand.getLeftLegPose());
        pose = mixRotation(pose, stand.getRightLegPose());

        int equip = 17;
        for (int i = 0; i < ARMOR_STAND_SLOTS.length; i++) {
            equip = 31 * equip + hashItemStack(stand.getItemBySlot(ARMOR_STAND_SLOTS[i]));
        }
        return set(ArmorStand.class, f, packedLight, yawQ, pose, equip);
    }

    public EntityCacheKey setForItemFrame(ItemFrame frame, int packedLight) {
        Direction dir = frame.getDirection();
        int f = (dir.get3DDataValue() & 7) | ((frame.getRotation() & 7) << 3);
        int equip = hashItemStack(frame.getItem());
        return set(frame.getClass(), f, packedLight, 0, 0, equip);
    }

    private EntityCacheKey set(Class<?> cls, int flags, int packedLight,
                               int yawQ, int poseHash, int equipmentHash) {
        this.entityClass = cls;
        this.flags = flags;
        this.packedLight = packedLight;
        this.yawQuantized = yawQ;
        this.poseHash = poseHash;
        this.equipmentHash = equipmentHash;
        this.hash = CacheKeyMath.combine(cls.hashCode(), flags, packedLight, yawQ, poseHash, equipmentHash);
        return this;
    }

    private static int mixRotation(int acc, Rotations r) {
        return CacheKeyMath.mixRotation(acc,
                EntityKeyAccess.rotX(r), EntityKeyAccess.rotY(r), EntityKeyAccess.rotZ(r));
    }

    private static int hashItemStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        // Identity hash instead of registry id: BuiltInRegistries only
        // exists on 1.19.3+ (cache is in-memory only, cross-restart
        // stability not required; item singletons keep identity stable per run).
        return CacheKeyMath.hashItem(System.identityHashCode(stack.getItem()),
                stack.getDamageValue(), stack.hasFoil(), EntityKeyAccess.tagHash(stack));
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EntityCacheKey other)) return false;
        return this.hash == other.hash
                && this.flags == other.flags
                && this.packedLight == other.packedLight
                && this.yawQuantized == other.yawQuantized
                && this.poseHash == other.poseHash
                && this.equipmentHash == other.equipmentHash
                && this.entityClass == other.entityClass;
    }
}
