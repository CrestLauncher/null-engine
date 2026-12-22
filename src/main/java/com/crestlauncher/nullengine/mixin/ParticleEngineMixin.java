package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.render.GameCompat;
import com.crestlauncher.nullengine.render.CameraCompat;
import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.render.FrameState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Optional zero-allocation particle distance gate.
 *
 * <p>Skips spawning particles beyond {@link Config#maxParticleDistance}
 * (default {@code 0} = vanilla lossless). Uses {@link FrameState} cached
 * camera coordinates when available to avoid per-particle lookups.
 */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {

    @Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
    private void nullengine$cullParticle(ParticleOptions options,
                                         double x, double y, double z,
                                         double xSpeed, double ySpeed, double zSpeed,
                                         CallbackInfoReturnable<Particle> cir) {
        Config cfg = Config.get();
        if (!cfg.enabled || cfg.maxParticleDistance <= 0.0) {
            return;
        }
        double camX;
        double camY;
        double camZ;
        double limitSq;
        if (FrameState.isValid()) {
            camX = FrameState.camX();
            camY = FrameState.camY();
            camZ = FrameState.camZ();
            limitSq = FrameState.maxParticleDistSq();
        } else {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gameRenderer == null || GameCompat.mainCamera(mc) == null) {
                return;
            }
            Vec3 cam = CameraCompat.position(GameCompat.mainCamera(mc));
            camX = cam.x;
            camY = cam.y;
            camZ = cam.z;
            limitSq = cfg.maxParticleDistance * cfg.maxParticleDistance;
        }
        if (limitSq <= 0.0) {
            return;
        }
        double dx = x - camX;
        double dy = y - camY;
        double dz = z - camZ;
        if (dx * dx + dy * dy + dz * dz > limitSq) {
            cir.setReturnValue(null);
        }
    }
}
