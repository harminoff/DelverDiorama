package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.BufferUtils;
import com.interrupt.dungeoneer.gfx.GlRenderer;

import java.nio.IntBuffer;

/**
 * The depth of the finished picture, put the way any camera's is. The world is cut off over the player's head
 * by leaning the near side of the view over (see {@link TopCamera}), and that leaves depths that say how far
 * under the cut a thing is, not how far from the eye. The game itself never looks at them again. Another mod's
 * filter may: one that works out shadows, or mist, or what is in focus from how far away each pixel is. For
 * that, once the world is drawn, every pixel's depth is worked back to its distance from the eye and written
 * again as a camera with a plain near and far side would have left it: the ones {@link TopCamera#tell} gives.
 *
 * Only done where somebody can read the depth at all: the game draws into a picture whose depth is kept in a
 * texture, which the game's own is not. If the graphics card will not have it, it is left off for good.
 */
final class TrueDepth {
    private static final int GL_FRAMEBUFFER_BINDING = 0x8CA6, GL_DEPTH_COMPONENT24 = 0x81A6;

    private static final String VERTEX = "attribute vec4 a_position;\n"
            + "void main() {\n"
            + "    gl_Position = a_position;\n"
            + "}\n";
    /**
     * u_cut is the view's third row as the world was drawn with it, its first two numbers over the lens's own
     * across and up; u_lens the two numbers a plain lens has there.
     */
    private static final String FRAGMENT = "uniform sampler2D u_depth;\n"
            + "uniform vec2 u_size;\n"
            + "uniform vec2 u_from;\n"
            + "uniform vec4 u_cut;\n"
            + "uniform vec2 u_lens;\n"
            + "void main() {\n"
            + "    vec2 at = gl_FragCoord.xy / u_size;\n"
            + "    float depth = texture2D(u_depth, at).r;\n"
            + "    if (depth >= 1.0) discard;\n"
            + "    vec2 n = (gl_FragCoord.xy - u_from) / u_size * 2.0 - 1.0;\n"
            + "    float away = u_cut.w / (depth * 2.0 - 1.0 - u_cut.x * n.x - u_cut.y * n.y + u_cut.z);\n"
            + "    gl_FragDepth = clamp((u_lens.y / away - u_lens.x) * 0.5 + 0.5, 0.0, 1.0);\n"
            + "}\n";

    private ShaderProgram shader;
    private Mesh mesh;
    private int texture = -1, width, height;
    private boolean broken;
    private final IntBuffer ints = BufferUtils.newIntBuffer(16);
    private final java.nio.FloatBuffer floats = BufferUtils.newFloatBuffer(16);

    /** For the dev tools. */
    static boolean on = true;
    String debug = "";

    /**
     * @return whether the picture's depth can be read at all, by anybody
     * @param cut the view's third row as the world was drawn with it, and before those four numbers the
     *            lens's own across and up: see {@link TopCamera#seen}
     */
    boolean draw(float[] cut, float near, float far) {
        GL20 gl = Gdx.gl;
        ints.clear();
        gl.glGetIntegerv(GL_FRAMEBUFFER_BINDING, ints);
        // Drawn straight to the screen: nobody reads that depth.
        if (ints.get(0) == 0) {
            debug = "screen";
            return false;
        }
        ints.clear();
        gl.glGetFramebufferAttachmentParameteriv(GL20.GL_FRAMEBUFFER, GL20.GL_DEPTH_ATTACHMENT, GL20.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE, ints);
        if (ints.get(0) != GL20.GL_TEXTURE) {
            debug = "not kept";
            return false;
        }
        if (broken || !on) return true;
        boolean culling = gl.glIsEnabled(GL20.GL_CULL_FACE), stencil = gl.glIsEnabled(GL20.GL_STENCIL_TEST);
        boolean blending = gl.glIsEnabled(GL20.GL_BLEND);
        try {
            if (shader == null) make();
            ints.clear();
            gl.glGetIntegerv(GL20.GL_VIEWPORT, ints);
            int w = ints.get(2), h = ints.get(3);
            if (w < 16 || h < 16) return true;
            gl.glActiveTexture(GL20.GL_TEXTURE0);
            if (texture < 0) {
                texture = gl.glGenTexture();
                width = 0;
            }
            gl.glBindTexture(GL20.GL_TEXTURE_2D, texture);
            if (w != width || h != height) {
                while (gl.glGetError() != GL20.GL_NO_ERROR) {
                    // Whatever went wrong before this is not this copy's doing.
                }
                gl.glCopyTexImage2D(GL20.GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT24, 0, 0, w, h, 0);
                int error = gl.glGetError();
                if (error != GL20.GL_NO_ERROR) throw new IllegalStateException("the depth cannot be copied (" + error + ")");
                gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_NEAREST);
                gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_NEAREST);
                gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_S, GL20.GL_CLAMP_TO_EDGE);
                gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_T, GL20.GL_CLAMP_TO_EDGE);
                width = w;
                height = h;
            } else {
                gl.glCopyTexSubImage2D(GL20.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
            }
            float before = probe ? read(gl, w / 2, h / 2) : 0f;
            // Depth alone is written, over whatever is there: the picture and its stencil stay as they are.
            gl.glEnable(GL20.GL_DEPTH_TEST);
            gl.glDepthFunc(GL20.GL_ALWAYS);
            gl.glDepthMask(true);
            gl.glColorMask(false, false, false, false);
            gl.glDisable(GL20.GL_BLEND);
            gl.glDisable(GL20.GL_CULL_FACE);
            gl.glDisable(GL20.GL_STENCIL_TEST);
            shader.begin();
            shader.setUniformi("u_depth", 0);
            shader.setUniformf("u_size", w, h);
            // Where the picture's corner is, to a part of a pixel: a mod may draw each frame a little aside.
            floats.clear();
            gl.glGetFloatv(GL20.GL_VIEWPORT, floats);
            float fromX = floats.get(0), fromY = floats.get(1);
            if (Math.abs(fromX) >= 1f || Math.abs(fromY) >= 1f) fromX = fromY = 0f;
            shader.setUniformf("u_from", fromX, fromY);
            shader.setUniformf("u_cut", cut[2] / cut[0], cut[3] / cut[1], cut[4], cut[5]);
            shader.setUniformf("u_lens", (far + near) / (near - far), 2f * far * near / (near - far));
            mesh.render(shader, GL20.GL_TRIANGLE_FAN, 0, 4);
            shader.end();
            debug = "written " + w + "x" + h;
            if (probe) debug += " from " + fromX + "," + fromY + " middle " + before + " to " + read(gl, w / 2, h / 2);
        } catch (Throwable unable) {
            broken = true;
            debug = "broken";
            System.out.println("[Delver Diorama] depth left as it is: " + unable);
        } finally {
            // The game gets its drawing back as it expects to find it.
            gl.glBindTexture(GL20.GL_TEXTURE_2D, 0);
            gl.glColorMask(true, true, true, true);
            gl.glDepthFunc(GL20.GL_LEQUAL);
            if (blending) gl.glEnable(GL20.GL_BLEND);
            if (stencil) gl.glEnable(GL20.GL_STENCIL_TEST);
            if (culling) gl.glEnable(GL20.GL_CULL_FACE);
            GlRenderer.clearBoundTexture();
        }
        return true;
    }

    /** For the dev tools: the depth in the middle of the picture before and after, in {@link #debug}. */
    static boolean probe;
    private final java.nio.FloatBuffer one = BufferUtils.newFloatBuffer(4);

    private float read(GL20 gl, int x, int y) {
        one.clear();
        gl.glReadPixels(x, y, 1, 1, GL20.GL_DEPTH_COMPONENT, GL20.GL_FLOAT, one);
        return one.get(0);
    }

    private void make() {
        ShaderProgram made = new ShaderProgram(VERTEX, FRAGMENT);
        if (!made.isCompiled()) {
            String log = made.getLog();
            made.dispose();
            throw new IllegalStateException("shader: " + log);
        }
        shader = made;
        mesh = new Mesh(true, 4, 0, VertexAttribute.Position());
        mesh.setVertices(new float[] {-1f, -1f, 0f, 1f, -1f, 0f, 1f, 1f, 0f, -1f, 1f, 0f});
    }
}
