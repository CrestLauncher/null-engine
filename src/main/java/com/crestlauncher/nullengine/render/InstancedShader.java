package com.crestlauncher.nullengine.render;

import com.crestlauncher.nullengine.NullEngineClient;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;

/**
 * Minimal OpenGL 3.3 Core shader program for hardware-instanced static entity
 * drawing ({@code glDrawArraysInstanced} with per-instance {@code mat4}).
 *
 * <p>Uses the texture units already bound by vanilla {@code RenderType}:
 * {@code Sampler0} (unit 0, entity texture) and {@code Sampler2} (unit 2,
 * lightmap). No external asset files required.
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
                texCoord2 = clamp((vec2(UV2) + 8.0) / 256.0, 0.0, 1.0);
            }
            """;

    private static final String FRAG_SRC = """
            #version 330 core
            uniform sampler2D Sampler0;
            uniform sampler2D Sampler2;

            in vec4 vertexColor;
            in vec2 texCoord0;
            in vec2 texCoord2;

            out vec4 fragColor;

            void main() {
                vec4 tex = texture(Sampler0, texCoord0);
                if (tex.a < 0.1) discard;
                vec4 light = texture(Sampler2, texCoord2);
                fragColor = tex * vertexColor * light;
            }
            """;

    private static int programId;
    private static int projMatLoc = -1;
    private static int sampler0Loc = -1;
    private static int sampler2Loc = -1;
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
        programId = prog;
        return programId;
    }

    static void uploadUniforms(Matrix4f projection) {
        if (projMatLoc >= 0) {
            projection.get(PROJ_ARRAY);
            GL20C.glUniformMatrix4fv(projMatLoc, false, PROJ_ARRAY);
        }
        if (sampler0Loc >= 0) {
            GL20C.glUniform1i(sampler0Loc, 0);
        }
        if (sampler2Loc >= 0) {
            GL20C.glUniform1i(sampler2Loc, 2);
        }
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
