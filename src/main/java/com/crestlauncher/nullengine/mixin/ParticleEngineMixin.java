package com.crestlauncher.nullengine.mixin;

import com.crestlauncher.nullengine.config.Config;
import com.crestlauncher.nullengine.cull.CullMath;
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
 * (default {@code 0} = vanilla lossless). Strictly client-side visual culling.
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
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer == null || mc.gameRenderer.getMainCamera() == null) {
            return;
        }
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        if (CullMath.exceedsDistanceSq(x - cam.x, y - cam.y, z - cam.z, cfg.maxParticleDistance)) {
            cir.setReturnValue(null);
        }
    }
}
