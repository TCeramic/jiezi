package dev.jiezi.client.gl;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexBuffer;
import dev.jiezi.Jiezi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** 一层很薄的 OpenGL 3.2 封装。绘制前后都把原版的状态缓存交代清楚。 */
public final class Gl {
    private static final FloatBuffer M = BufferUtils.createFloatBuffer(16);
    private static final FloatBuffer BONES = BufferUtils.createFloatBuffer(16 * 8);
    private Gl() {}

    public static byte[] bytes(String path) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(Jiezi.id(path))) { return in.readAllBytes(); }
        catch (IOException e) { throw new IllegalStateException("缺少资源 " + path, e); }
    }

    public static final class Prog {
        public final int id; private final Map<String, Integer> loc = new HashMap<>();
        public Prog(String vs, String fs, String... attribs) {
            int v = shader(GL20.GL_VERTEX_SHADER, vs + ".vsh"), f = shader(GL20.GL_FRAGMENT_SHADER, fs + ".fsh");
            id = GL20.glCreateProgram(); GL20.glAttachShader(id, v); GL20.glAttachShader(id, f);
            for (int i = 0; i < attribs.length; i++) GL20.glBindAttribLocation(id, i, attribs[i]);
            GL30.glBindFragDataLocation(id, 0, "outColor"); GL20.glLinkProgram(id);
            if (GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) == 0) throw new IllegalStateException(vs + "/" + fs + ": " + GL20.glGetProgramInfoLog(id));
            GL20.glDeleteShader(v); GL20.glDeleteShader(f);
        }
        private static int shader(int type, String file) {
            String src = new String(bytes("glsl/" + file), StandardCharsets.UTF_8).replace("//#common", new String(bytes("glsl/common.glsl"), StandardCharsets.UTF_8));
            int s = GL20.glCreateShader(type); GL20.glShaderSource(s, src); GL20.glCompileShader(s);
            if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) throw new IllegalStateException(file + ": " + GL20.glGetShaderInfoLog(s));
            return s;
        }
        private int at(String n) { return loc.computeIfAbsent(n, k -> GL20.glGetUniformLocation(id, k)); }
        public Prog use() { GL20.glUseProgram(id); return this; }
        public Prog f(String n, float x) { GL20.glUniform1f(at(n), x); return this; }
        public Prog i(String n, int x) { GL20.glUniform1i(at(n), x); return this; }
        public Prog v(String n, float x, float y) { GL20.glUniform2f(at(n), x, y); return this; }
        public Prog v(String n, double x, double y, double z) { GL20.glUniform3f(at(n), (float) x, (float) y, (float) z); return this; }
        public Prog v(String n, Vector3f a) { GL20.glUniform3f(at(n), a.x, a.y, a.z); return this; }
        public Prog v(String n, float x, float y, float z, float w) { GL20.glUniform4f(at(n), x, y, z, w); return this; }
        public Prog m(String n, Matrix4f m) { m.get(0, M); GL20.glUniformMatrix4fv(at(n), false, M); return this; }
        public Prog bones(String n, Matrix4f[] ms) { for (int i = 0; i < ms.length; i++) ms[i].get(i * 16, BONES); BONES.limit(ms.length * 16); GL20.glUniformMatrix4fv(at(n), false, BONES); BONES.limit(BONES.capacity()); return this; }
        public void close() { GL20.glDeleteProgram(id); }
    }

    public static int texture(String path, boolean repeat) {
        try (NativeImage im = NativeImage.read(new java.io.ByteArrayInputStream(bytes(path)))) {
            int id = TextureUtil.generateTextureId(), levels = Math.min(8, 31 - Integer.numberOfLeadingZeros(Math.min(im.getWidth(), im.getHeight())));
            TextureUtil.prepareImage(NativeImage.InternalGlFormat.RGBA, id, levels, im.getWidth(), im.getHeight());
            im.upload(0, 0, 0, 0, 0, im.getWidth(), im.getHeight(), false, true, false, false);
            GlStateManager._bindTexture(id); GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            GlStateManager._texParameter(3553, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR); GlStateManager._texParameter(3553, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            int w = repeat ? GL11.GL_REPEAT : GL12.GL_CLAMP_TO_EDGE; GlStateManager._texParameter(3553, GL11.GL_TEXTURE_WRAP_S, w); GlStateManager._texParameter(3553, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            if (GL.getCapabilities().GL_EXT_texture_filter_anisotropic) GL11.glTexParameterf(3553, EXTTextureFilterAnisotropic.GL_TEXTURE_MAX_ANISOTROPY_EXT, 8F);
            return id;
        } catch (IOException e) { throw new IllegalStateException(path, e); }
    }

    /** Blender 导出的网格：pos3f uv2f normal4b tangent4b bones2ub weights2ub。 */
    public static final class Mesh {
        private final int vao, vbo, ebo, count;
        public Mesh(String name) {
            byte[] d = bytes("model/" + name + ".jzm"); ByteBuffer b = BufferUtils.createByteBuffer(d.length).put(d).flip();
            b.position(4); int nv = b.getInt(), ni = b.getInt(); vao = GlStateManager._glGenVertexArrays(); vbo = GlStateManager._glGenBuffers(); ebo = GlStateManager._glGenBuffers(); count = ni;
            BufferUploader.invalidate(); GlStateManager._glBindVertexArray(vao);
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo); ByteBuffer v = b.slice(12, nv * 32); GL15.glBufferData(GL15.GL_ARRAY_BUFFER, v, GL15.GL_STATIC_DRAW);
            GlStateManager._glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ebo); GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, b.slice(12 + nv * 32, ni * 4), GL15.GL_STATIC_DRAW);
            attr(0, 3, GL11.GL_FLOAT, false, 0); attr(1, 2, GL11.GL_FLOAT, false, 12); attr(2, 4, GL11.GL_BYTE, true, 20); attr(3, 4, GL11.GL_BYTE, true, 24); attr(5, 2, GL11.GL_UNSIGNED_BYTE, true, 30);
            GL20.glEnableVertexAttribArray(4); GL30.glVertexAttribIPointer(4, 2, GL11.GL_UNSIGNED_BYTE, 32, 28);
            GlStateManager._glBindVertexArray(0); GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        }
        private static void attr(int i, int n, int t, boolean norm, int off) { GL20.glEnableVertexAttribArray(i); GL20.glVertexAttribPointer(i, n, t, norm, 32, off); }
        public void draw() { GlStateManager._glBindVertexArray(vao); GL11.glDrawElements(GL11.GL_TRIANGLES, count, GL11.GL_UNSIGNED_INT, 0); }
        public void close() { GlStateManager._glDeleteVertexArrays(vao); GlStateManager._glDeleteBuffers(vbo); GlStateManager._glDeleteBuffers(ebo); }
    }

    /** 每帧现填的小网格：pos3f color4f uv2f，用于光丝、光晕。 */
    public static final class Strip {
        private final int vao = GlStateManager._glGenVertexArrays(), vbo = GlStateManager._glGenBuffers(); private FloatBuffer buf = BufferUtils.createFloatBuffer(9 * 4096);
        public Strip() {
            BufferUploader.invalidate(); GlStateManager._glBindVertexArray(vao); GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL20.glEnableVertexAttribArray(0); GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 36, 0); GL20.glEnableVertexAttribArray(1); GL20.glVertexAttribPointer(1, 4, GL11.GL_FLOAT, false, 36, 12); GL20.glEnableVertexAttribArray(2); GL20.glVertexAttribPointer(2, 2, GL11.GL_FLOAT, false, 36, 28);
            GlStateManager._glBindVertexArray(0); GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        }
        public void v(double x, double y, double z, float r, float g, float b, float a, float u, float w) {
            if (buf.remaining() < 9) { FloatBuffer n = BufferUtils.createFloatBuffer(buf.capacity() * 2); buf.flip(); n.put(buf); buf = n; }
            buf.put((float) x).put((float) y).put((float) z).put(r).put(g).put(b).put(a).put(u).put(w);
        }
        public boolean empty() { return buf.position() == 0; }
        public void flush() {
            int n = buf.position() / 9; buf.flip();
            if (n > 0) { GlStateManager._glBindVertexArray(vao); GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo); GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buf, GL15.GL_STREAM_DRAW); GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, n); GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0); }
            buf.clear();
        }
        public void close() { GlStateManager._glDeleteVertexArrays(vao); GlStateManager._glDeleteBuffers(vbo); }
    }

    public static void bind(int unit, int tex) { GlStateManager._activeTexture(GL13.GL_TEXTURE0 + unit); GlStateManager._bindTexture(tex); }

    public static void begin() { BufferUploader.reset(); RenderSystem.disableBlend(); RenderSystem.enableDepthTest(); RenderSystem.depthFunc(GL11.GL_LEQUAL); RenderSystem.depthMask(true); RenderSystem.colorMask(true, true, true, true); RenderSystem.disableCull(); }
    public static void end() {
        GL20.glUseProgram(0); ShaderInstance.lastProgramId = -1; EffectInstance.lastProgramId = -1; VertexBuffer.unbind();
        for (int u = 8; u >= 0; u--) bind(u, 0);
        RenderSystem.enableCull(); RenderSystem.disableBlend(); RenderSystem.defaultBlendFunc(); RenderSystem.enableDepthTest(); RenderSystem.depthFunc(GL11.GL_LEQUAL); RenderSystem.depthMask(true);
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    /** 任意附件组合的离屏缓冲。 */
    public static final class Target {
        public final int w, h, fbo; public int color = -1, depth = -1; private int rbColor = -1, rbDepth = -1;
        private Target(int w, int h) { this.w = w; this.h = h; fbo = GlStateManager.glGenFramebuffers(); GlStateManager._glBindFramebuffer(36160, fbo); }
        private static int tex(int w, int h, int internal, int fmt, int type, int filter) {
            int t = TextureUtil.generateTextureId(); GlStateManager._bindTexture(t); GL11.glTexImage2D(3553, 0, internal, w, h, 0, fmt, type, (ByteBuffer) null);
            GlStateManager._texParameter(3553, 10241, filter); GlStateManager._texParameter(3553, 10240, filter); GlStateManager._texParameter(3553, 10242, 33071); GlStateManager._texParameter(3553, 10243, 33071); return t;
        }
        public static Target hdr(int w, int h, boolean depth) {
            Target t = new Target(w, h); t.color = tex(w, h, GL30.GL_RGBA16F, GL11.GL_RGBA, GL30.GL_HALF_FLOAT, 9729); GL30.glFramebufferTexture2D(36160, 36064, 3553, t.color, 0);
            if (depth) { t.depth = tex(w, h, GL30.GL_DEPTH_COMPONENT32F, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, 9728); GL30.glFramebufferTexture2D(36160, 36096, 3553, t.depth, 0); }
            return t.check();
        }
        public static Target multi(int w, int h, int samples) {
            Target t = new Target(w, h); t.rbColor = GL30.glGenRenderbuffers(); GL30.glBindRenderbuffer(36161, t.rbColor); GL30.glRenderbufferStorageMultisample(36161, samples, GL30.GL_RGBA16F, w, h); GL30.glFramebufferRenderbuffer(36160, 36064, 36161, t.rbColor);
            t.rbDepth = GL30.glGenRenderbuffers(); GL30.glBindRenderbuffer(36161, t.rbDepth); GL30.glRenderbufferStorageMultisample(36161, samples, GL30.GL_DEPTH_COMPONENT32F, w, h); GL30.glFramebufferRenderbuffer(36160, 36096, 36161, t.rbDepth); GL30.glBindRenderbuffer(36161, 0); return t.check();
        }
        public static Target shadow(int n) {
            Target t = new Target(n, n); t.depth = tex(n, n, GL30.GL_DEPTH_COMPONENT32F, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, 9729); GlStateManager._texParameter(3553, GL14.GL_TEXTURE_COMPARE_MODE, GL30.GL_COMPARE_REF_TO_TEXTURE); GlStateManager._texParameter(3553, GL14.GL_TEXTURE_COMPARE_FUNC, GL11.GL_LEQUAL);
            GL30.glFramebufferTexture2D(36160, 36096, 3553, t.depth, 0); GL11.glDrawBuffer(0); GL11.glReadBuffer(0); return t.check();
        }
        private Target check() { int s = GL30.glCheckFramebufferStatus(36160); GlStateManager._glBindFramebuffer(36160, 0); if (s != GL30.GL_FRAMEBUFFER_COMPLETE) throw new IllegalStateException("帧缓冲不完整 " + s); return this; }
        public void bind() { GlStateManager._glBindFramebuffer(36160, fbo); GlStateManager._viewport(0, 0, w, h); }
        public void clear(float a) { bind(); RenderSystem.depthMask(true); RenderSystem.clearColor(0, 0, 0, a); GlStateManager._clearDepth(1); GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT); }
        public void resolveTo(Target o) {
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo); GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, o.fbo);
            GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, o.w, o.h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST); GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, o.w, o.h, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        }
        public void close() { GlStateManager._glDeleteFramebuffers(fbo); if (color >= 0) TextureUtil.releaseTextureId(color); if (depth >= 0) TextureUtil.releaseTextureId(depth); if (rbColor >= 0) { GL30.glDeleteRenderbuffers(rbColor); GL30.glDeleteRenderbuffers(rbDepth); } }
    }
}
