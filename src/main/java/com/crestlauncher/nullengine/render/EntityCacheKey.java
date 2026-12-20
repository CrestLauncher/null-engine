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
 */
public final class EntityCacheKey {
    private static final EquipmentSlot[] ARMOR_STAND_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };

    // shortcut: getTag() (<=1.20.4) vs getComponents() (1.20.5+) via reflection
    // so one source compiles on both eras; upgrade to per-era sources if profiling shows cost.
    private static final java.lang.reflect.Method STACK_TAG = lookupMethod("getTag");
    private static final java.lang.reflect.Method STACK_COMPONENTS = lookupMethod("getComponents");

    private static java.lang.reflect.Method lookupMethod(String name) {
        try {
            return ItemStack.class.getMethod(name);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    // shortcut: isShowArms()/isNoBasePlate() (<=1.21.1) renamed/inverted
    // (showArms()/showBasePlate(), 1.21.2+); reflective lookups so one
    // source compiles on both eras.
    private static final java.lang.reflect.Method SHOW_ARMS = lookupStandMethod("isShowArms", "showArms");
    private static final java.lang.reflect.Method IS_NO_BASE_PLATE = lookupStandMethod("isNoBasePlate");
    private static final java.lang.reflect.Method SHOW_BASE_PLATE = lookupStandMethod("showBasePlate");

    private static java.lang.reflect.Method lookupStandMethod(String... names) {
        for (String name : names) {
            try {
                return ArmorStand.class.getMethod(name);
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }

    private static boolean showArms(ArmorStand stand) {
        if (SHOW_ARMS == null) {
            return false;
        }
        try {
            return (Boolean) SHOW_ARMS.invoke(stand);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static boolean noBasePlate(ArmorStand stand) {
        try {
            if (IS_NO_BASE_PLATE != null) {
                return (Boolean) IS_NO_BASE_PLATE.invoke(stand);
            }
            if (SHOW_BASE_PLATE != null) {
                return !(Boolean) SHOW_BASE_PLATE.invoke(stand);
            }
        } catch (ReflectiveOperationException e) {
            // fall through to default
        }
        return false;
    }

    private Class<?> entityClass;
    private int flags;
    private int packedLight;
    private int yawQuantized;
    private int poseHash;
    private int equipmentHash;
    private int hash;

    private EntityCacheKey() {
    }

    private EntityCacheKey(Class<?> entityClass, int flags, int packedLight,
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
                | (showArms(stand) ? 2 : 0)
                | (noBasePlate(stand) ? 4 : 0)
                | (stand.isMarker() ? 8 : 0);
        int yawQ = Math.round(stand.getYRot() * 4.0f);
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
        int h = cls.hashCode();
        h = 31 * h + flags;
        h = 31 * h + packedLight;
        h = 31 * h + yawQ;
        h = 31 * h + poseHash;
        h = 31 * h + equipmentHash;
        this.hash = h;
        return this;
    }

    // shortcut: Rotations.getX/Y/Z() (<=1.21.4) renamed x()/y()/z() in
    // 1.21.5 (now a record); reflective lookup keeps one source for both.
    private static final java.lang.reflect.Method ROT_X = lookupRotationMethod("getX", "x");
    private static final java.lang.reflect.Method ROT_Y = lookupRotationMethod("getY", "y");
    private static final java.lang.reflect.Method ROT_Z = lookupRotationMethod("getZ", "z");

    private static java.lang.reflect.Method lookupRotationMethod(String... names) {
        for (String name : names) {
            try {
                return Rotations.class.getMethod(name);
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }

    private static int mixRotation(int acc, Rotations r) {
        acc = 31 * acc + Float.floatToRawIntBits(rotationValue(ROT_X, r));
        acc = 31 * acc + Float.floatToRawIntBits(rotationValue(ROT_Y, r));
        acc = 31 * acc + Float.floatToRawIntBits(rotationValue(ROT_Z, r));
        return acc;
    }

    private static float rotationValue(java.lang.reflect.Method method, Rotations r) {
        if (method == null) {
            return 0.0f;
        }
        try {
            return (Float) method.invoke(r);
        } catch (ReflectiveOperationException e) {
            return 0.0f;
        }
    }

    private static int hashItemStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        // Identity hash instead of registry id: BuiltInRegistries only
        // exists on 1.19.3+ (cache is in-memory only, cross-restart
        // stability not required; item singletons keep identity stable per run).
        int h = System.identityHashCode(stack.getItem());
        h = 31 * h + stack.getDamageValue();
        h = 31 * h + (stack.hasFoil() ? 1 : 0);
        Object tagLike = invokeTag(stack);
        if (tagLike != null) {
            h = 31 * h + tagLike.hashCode();
        }
        return h;
    }

    private static Object invokeTag(ItemStack stack) {
        java.lang.reflect.Method method = STACK_TAG != null ? STACK_TAG : STACK_COMPONENTS;
        if (method == null) {
            return null;
        }
        try {
            return method.invoke(stack);
        } catch (ReflectiveOperationException e) {
            return null;
        }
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
