package com.crestlauncher.nullengine.render;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Method;

/**
 * Runtime compatibility guards for Iris shaders and Sodium 0.5.x.
 *
 * <p>Uses reflection to detect active Iris shader packs without adding a hard
 * compile-time dependency. Supports both Iris 1.7+ ({@code net.irisshaders.iris})
 * and Iris 1.6.x ({@code net.coderbot.iris}). When a shader pack is active,
 * the custom GPU vertex-buffer cache disables itself so nothing disappears
 * under custom shadow/gbuffers programs.
 */
public final class RenderCompat {
    private static final boolean IRIS_LOADED;
    private static final boolean SODIUM_LOADED;
    private static final boolean ENTITY_CULLING_LOADED;
    private static final Object IRIS_API_INSTANCE;
    private static final Method IS_SHADER_PACK_IN_USE;

    static {
        FabricLoader loader = FabricLoader.getInstance();
        IRIS_LOADED = loader.isModLoaded("iris") || loader.isModLoaded("oculus");
        SODIUM_LOADED = loader.isModLoaded("sodium") || loader.isModLoaded("embeddium") || loader.isModLoaded("rubidium");
        ENTITY_CULLING_LOADED = loader.isModLoaded("entityculling");

        Object api = null;
        Method method = null;
        if (IRIS_LOADED) {
            String[] candidates = {
                    "net.irisshaders.iris.api.v0.IrisApi",
                    "net.coderbot.iris.api.v0.IrisApi"
            };
            for (String className : candidates) {
                try {
                    Class<?> cls = Class.forName(className);
                    Method getInstance = cls.getMethod("getInstance");
                    api = getInstance.invoke(null);
                    method = cls.getMethod("isShaderPackInUse");
                    break;
                } catch (ReflectiveOperationException ignored) {
                    api = null;
                    method = null;
                }
            }
        }
        IRIS_API_INSTANCE = api;
        IS_SHADER_PACK_IN_USE = method;
    }

    private RenderCompat() {
    }

    public static boolean isIrisLoaded() {
        return IRIS_LOADED;
    }

    public static boolean isSodiumLoaded() {
        return SODIUM_LOADED;
    }

    public static boolean isEntityCullingLoaded() {
        return ENTITY_CULLING_LOADED;
    }

    /**
     * True when EntityCulling is loaded: by policy NULL's occlusion and tick
     * culling are disabled at runtime (whatever the config says) to avoid
     * double raycasts/tick work. Saved config values are left untouched.
     */
    public static boolean suppressedByEntityCulling() {
        return ENTITY_CULLING_LOADED;
    }

    /**
     * Returns {@code true} if an Iris shader pack is currently active.
     * Fails safe to {@code false} if Iris is absent or reflection failed.
     */
    public static boolean isIrisShaderPackActive() {
        if (IRIS_API_INSTANCE == null || IS_SHADER_PACK_IN_USE == null) {
            return false;
        }
        try {
            Object result = IS_SHADER_PACK_IN_USE.invoke(IRIS_API_INSTANCE);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    /** Returns {@code true} when custom GPU cached pipelines are safe to run (uses per-frame cached state). */
    public static boolean canUseCustomPipeline() {
        return FrameState.canUseCustomPipeline();
    }
}
