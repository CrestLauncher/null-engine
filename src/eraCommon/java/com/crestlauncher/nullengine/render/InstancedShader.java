package com.crestlauncher.nullengine.render;

import com.crestlauncher.nullengine.NullEngineClient;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;

/**
 * Minimal OpenGL 3.3 Core shader program for hardware-instanced static entity
 * and block-entity drawing ({@code glDrawArraysInstanced} with per-instance
 * {@code mat4}).
 *
 * <p>Includes:
 * <ul>
 *   <li>Explicit {@code Sampler0} (unit 0) and {@code Sampler2} (unit 2,
 *       lightmap) binding with safe fallback when lightmap is unbound.</li>
 *   <li>Vanilla linear distance fog parity ({@code FogStart}, {@code FogEnd},
 *       {@code FogColor}) read from {@link RenderSystem}.</li>
 * </ul>
 */
final class InstancedShader {
    private static final String VERT_SRC = """
            #version 330 core
            layout(location = 0) in vec3 Position;
            layout(location = 1) in vec4 Color;
            layout(location = 2) in vec2 UV0;
            layout(location = 3) in ivec2 UV2;
            layout(location = 4) in mat4 InstModelView;

            uniform mat4 ProjMat;

            out vec4 vertexColor;
            out vec2 texCoord0;
            out vec2 texCoord2;
            out float vertexDistance;

            void main() {
                vec4 mvPos = InstModelView * vec4(Position, 1.0);
                gl_Position = ProjMat * mvPos;
                vertexColor = Color;
                texCoord0 = UV0;
                texCoord2 = clamp(vec2(UV2) / 256.0 + (0.5 / 16.0), 0.5 / 16.0, 15.5 / 16.0);
                vertexDistance = length(mvPos.xyz);
            }
            """;

    private static final String FRAG_SRC = """
            #version 330 core
            uniform sampler2D Sampler0;
            uniform sampler2D Sampler2;
            uniform int HasLightmap;
            uniform float FogStart;
            uniform float FogEnd;
            uniform vec4 FogColor;

            in vec4 vertexColor;
            in vec2 texCoord0;
            in vec2 texCoord2;
            in float vertexDistance;

            out vec4 fragColor;

            void main() {
                vec4 tex = texture(Sampler0, texCoord0);
                if (tex.a < 0.1) discard;
                vec4 light = (HasLightmap != 0) ? texture(Sampler2, texCoord2) : vec4(1.0);
                vec4 color = tex * vertexColor * light;
                if (FogEnd > FogStart && vertexDistance > FogStart) {
                    float fogValue = clamp((vertexDistance - FogStart) / (FogEnd - FogStart), 0.0, 1.0);
                    color.rgb = mix(color.rgb, FogColor.rgb, fogValue * FogColor.a);
                }
                fragColor = color;
            }
            """;

    private static int programId;
    private static int projMatLoc = -1;
    private static int sampler0Loc = -1;
    private static int sampler2Loc = -1;
    private static int hasLightmapLoc = -1;
    private static int fogStartLoc = -1;
    private static int fogEndLoc = -1;
    private static int fogColorLoc = -1;
    private static boolean failed;
    private static final float[] PROJ_ARRAY = new float[16];

    private InstancedShader() {
    }

    static int ensureProgram() {
        if (programId != 0) {
            return programId;
        }
        if (failed) {
            return 0;
        }
        int vs = compile(GL20C.GL_VERTEX_SHADER, VERT_SRC);
        int fs = compile(GL20C.GL_FRAGMENT_SHADER, FRAG_SRC);
        if (vs == 0 || fs == 0) {
            if (vs != 0) GL20C.glDeleteShader(vs);
            if (fs != 0) GL20C.glDeleteShader(fs);
            failed = true;
            return 0;
        }
        int prog = GL20C.glCreateProgram();
        GL20C.glAttachShader(prog, vs);
        GL20C.glAttachShader(prog, fs);
        GL30C.glBindFragDataLocation(prog, 0, "fragColor");
        GL20C.glLinkProgram(prog);
        GL20C.glDeleteShader(vs);
        GL20C.glDeleteShader(fs);
        if (GL20C.glGetProgrami(prog, GL20C.GL_LINK_STATUS) == GL11C.GL_FALSE) {
            NullEngineClient.LOGGER.warn("Instanced shader link failed: {}", GL20C.glGetProgramInfoLog(prog));
            GL20C.glDeleteProgram(prog);
            failed = true;
            return 0;
        }
        projMatLoc = GL20C.glGetUniformLocation(prog, "ProjMat");
        sampler0Loc = GL20C.glGetUniformLocation(prog, "Sampler0");
        sampler2Loc = GL20C.glGetUniformLocation(prog, "Sampler2");
        hasLightmapLoc = GL20C.glGetUniformLocation(prog, "HasLightmap");
        fogStartLoc = GL20C.glGetUniformLocation(prog, "FogStart");
        fogEndLoc = GL20C.glGetUniformLocation(prog, "FogEnd");
        fogColorLoc = GL20C.glGetUniformLocation(prog, "FogColor");
        programId = prog;
        return programId;
    }

    // shortcut: RenderSystem shader-fog getters removed in 1.21.2+; reflective
    // lookup with no-fog defaults (era162 instanced draws stay unfogged),
    // upgrade to per-era sources if instanced fog is needed there.
    private static final float[] NO_FOG_COLOR = {0.0f, 0.0f, 0.0f, 1.0f};
    private static final java.lang.reflect.Method FOG_START = lookupRenderSystem("getShaderFogStart");
    private static final java.lang.reflect.Method FOG_END = lookupRenderSystem("getShaderFogEnd");
    private static final java.lang.reflect.Method FOG_COLOR = lookupRenderSystem("getShaderFogColor");

    private static java.lang.reflect.Method lookupRenderSystem(String name) {
        try {
            return RenderSystem.class.getMethod(name);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static float fogStart() {
        if (FOG_START == null) {
            return 0.0f;
        }
        try {
            return (Float) FOG_START.invoke(null);
        } catch (ReflectiveOperationException e) {
            return 0.0f;
        }
    }

    private static float fogEnd() {
        if (FOG_END == null) {
            return Float.POSITIVE_INFINITY;
        }
        try {
            return (Float) FOG_END.invoke(null);
        } catch (ReflectiveOperationException e) {
            return Float.POSITIVE_INFINITY;
        }
    }

    private static float[] fogColor() {
        if (FOG_COLOR == null) {
            return NO_FOG_COLOR;
        }
        try {
            return (float[]) FOG_COLOR.invoke(null);
        } catch (ReflectiveOperationException e) {
            return NO_FOG_COLOR;
        }
    }

    static void uploadUniforms(Matrix4f projection) {
        if (projMatLoc >= 0) {
            projection.get(PROJ_ARRAY);
            GL20C.glUniformMatrix4fv(projMatLoc, false, PROJ_ARRAY);
        }

        // Fog parity with vanilla RenderSystem (best-effort on 1.21.2+).
        if (fogStartLoc >= 0) {
            GL20C.glUniform1f(fogStartLoc, fogStart());
        }
        if (fogEndLoc >= 0) {
            GL20C.glUniform1f(fogEndLoc, fogEnd());
        }
        if (fogColorLoc >= 0) {
            float[] fc = fogColor();
            GL20C.glUniform4f(fogColorLoc, fc[0], fc[1], fc[2], fc[3]);
        }

        int tex0 = RenderSystem.getShaderTexture(0);
        int tex2 = RenderSystem.getShaderTexture(2);
        int prevActive = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);

        GL13C.glActiveTexture(GL13C.GL_TEXTURE0);
        if (tex0 != 0) {
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, tex0);
        }
        if (sampler0Loc >= 0) {
            GL20C.glUniform1i(sampler0Loc, 0);
        }

        GL13C.glActiveTexture(GL13C.GL_TEXTURE2);
        if (tex2 != 0) {
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, tex2);
        }
        if (sampler2Loc >= 0) {
            GL20C.glUniform1i(sampler2Loc, 2);
        }
        if (hasLightmapLoc >= 0) {
            GL20C.glUniform1i(hasLightmapLoc, tex2 != 0 ? 1 : 0);
        }

        GL13C.glActiveTexture(prevActive);
    }

    private static int compile(int type, String src) {
        int id = GL20C.glCreateShader(type);
        GL20C.glShaderSource(id, src);
        GL20C.glCompileShader(id);
        if (GL20C.glGetShaderi(id, GL20C.GL_COMPILE_STATUS) == GL11C.GL_FALSE) {
            NullEngineClient.LOGGER.warn("Instanced shader compile failed: {}", GL20C.glGetShaderInfoLog(id));
            GL20C.glDeleteShader(id);
            return 0;
        }
        return id;
    }
}
