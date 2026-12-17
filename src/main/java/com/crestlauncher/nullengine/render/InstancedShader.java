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
 * drawing ({@code glDrawArraysInstanced} with per-instance {@code mat4}).
 *
 * <p>Explicitly binds {@code Sampler0} (unit 0, entity texture) and
 * {@code Sampler2} (unit 2, lightmap) from {@link RenderSystem#getShaderTexture}
 * so entities never render solid black when {@code RenderType.setupRenderState}
 * leaves a different texture unit active.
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

            void main() {
                gl_Position = ProjMat * (InstModelView * vec4(Position, 1.0));
                vertexColor = Color;
                texCoord0 = UV0;
                // Vanilla 1.20.1 lightmap UV mapping (texel center at 0.5..15.5 / 16).
                texCoord2 = clamp(vec2(UV2) / 256.0 + (0.5 / 16.0), 0.5 / 16.0, 15.5 / 16.0);
            }
            """;

    private static final String FRAG_SRC = """
            #version 330 core
            uniform sampler2D Sampler0;
            uniform sampler2D Sampler2;
            uniform int HasLightmap;

            in vec4 vertexColor;
            in vec2 texCoord0;
            in vec2 texCoord2;

            out vec4 fragColor;

            void main() {
                vec4 tex = texture(Sampler0, texCoord0);
                if (tex.a < 0.1) discard;
                vec4 light = (HasLightmap != 0) ? texture(Sampler2, texCoord2) : vec4(1.0);
                fragColor = tex * vertexColor * light;
            }
            """;

    private static int programId;
    private static int projMatLoc = -1;
    private static int sampler0Loc = -1;
    private static int sampler2Loc = -1;
    private static int hasLightmapLoc = -1;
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
        programId = prog;
        return programId;
    }

    static void uploadUniforms(Matrix4f projection) {
        if (projMatLoc >= 0) {
            projection.get(PROJ_ARRAY);
            GL20C.glUniformMatrix4fv(projMatLoc, false, PROJ_ARRAY);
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
