package com.crestlauncher.nullengine.render;

import net.minecraft.core.Direction;
import net.minecraft.core.Rotations;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/**
 * Immutable state key for cached resting entities (armor stands, item frames).
 *
 * <p>Captures every visual attribute that affects vertex geometry, UVs,
 * texture selection, or lighting — pose rotations, body flags, equipment
 * hashes, facing, yaw, and packed light. Two identical resting entities share
 * the exact same key (enabling shared-VBO mesh instancing automatically).
 */
public final class EntityCacheKey {
    private static final EquipmentSlot[] ARMOR_STAND_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
    };

    private final Class<?> entityClass;
    private final int flags;
    private final int packedLight;
    private final int yawQuantized;
    private final int poseHash;
    private final int equipmentHash;
    private final int hash;

    private EntityCacheKey(Class<?> entityClass, int flags, int packedLight,
                           int yawQuantized, int poseHash, int equipmentHash) {
        this.entityClass = entityClass;
        this.flags = flags;
        this.packedLight = packedLight;
        this.yawQuantized = yawQuantized;
        this.poseHash = poseHash;
        this.equipmentHash = equipmentHash;
        this.hash = Objects.hash(entityClass, flags, packedLight, yawQuantized, poseHash, equipmentHash);
    }

    public static EntityCacheKey forArmorStand(ArmorStand stand, int packedLight) {
        int flags = (stand.isSmall() ? 1 : 0)
                | (stand.isShowArms() ? 2 : 0)
                | (stand.isNoBasePlate() ? 4 : 0)
                | (stand.isMarker() ? 8 : 0);
        // Quantize yaw to 1/4 degree increments so rotating stands invalidate immediately.
        int yawQ = Math.round(stand.getYRot() * 4.0f);
        int pose = 17;
        pose = mixRotation(pose, stand.getHeadPose());
        pose = mixRotation(pose, stand.getBodyPose());
        pose = mixRotation(pose, stand.getLeftArmPose());
        pose = mixRotation(pose, stand.getRightArmPose());
        pose = mixRotation(pose, stand.getLeftLegPose());
        pose = mixRotation(pose, stand.getRightLegPose());

        int equip = 17;
        for (EquipmentSlot slot : ARMOR_STAND_SLOTS) {
            equip = 31 * equip + hashItemStack(stand.getItemBySlot(slot));
        }
        return new EntityCacheKey(ArmorStand.class, flags, packedLight, yawQ, pose, equip);
    }

    public static EntityCacheKey forItemFrame(ItemFrame frame, int packedLight) {
        Direction dir = frame.getDirection();
        int flags = (dir.get3DDataValue() & 7) | ((frame.getRotation() & 7) << 3);
        int equip = hashItemStack(frame.getItem());
        return new EntityCacheKey(frame.getClass(), flags, packedLight, 0, 0, equip);
    }

    private static int mixRotation(int acc, Rotations r) {
        acc = 31 * acc + Float.floatToRawIntBits(r.getX());
        acc = 31 * acc + Float.floatToRawIntBits(r.getY());
        acc = 31 * acc + Float.floatToRawIntBits(r.getZ());
        return acc;
    }

    private static int hashItemStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        int h = BuiltInRegistries.ITEM.getId(stack.getItem());
        h = 31 * h + stack.getDamageValue();
        h = 31 * h + (stack.hasFoil() ? 1 : 0);
        if (stack.getTag() != null) {
            h = 31 * h + stack.getTag().hashCode();
        }
        return h;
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
