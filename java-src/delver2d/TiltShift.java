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
 * The look of a small model photographed from close by: a band across the picture, where the player is, stays
 * sharp, and what lies up the screen and down it from there goes soft, the more the further off. It is done to
 * the picture as it stands once the world is drawn and before the game puts its own finish and its interface
 * over it: the picture is copied, and drawn back blurred sideways, then copied and drawn back blurred up and down.
 * Nothing is kept from one frame to the next. If the graphics card will not have it, it is left off for good.
 */
final class TiltShift {
    /** How much of half the screen's height, either side of the player, stays sharp; how much more until it is at its softest. */
    static float band = 0.16f, reach = 0.62f;
    /** How soft that is: the blur's reach in pixels on a screen 1080 high. */
    static float strength = 7f;

    private static final String VERTEX = "attribute vec4 a_position;\n"
            + "attribute vec2 a_texCoord0;\n"
            + "varying vec2 v_at;\n"
            + "void main() {\n"
            + "    v_at = a_texCoord0;\n"
            + "    gl_Position = a_position;\n"
            + "}\n";
    /** Nine points of a bell curve, taken as five between the pixels; spread out by how far the place is from the band. */
    private static final String FRAGMENT = "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            + "uniform sampler2D u_texture;\n"
            + "uniform vec2 u_step;\n"
            + "uniform float u_focus;\n"
            + "uniform float u_band;\n"
            + "uniform float u_reach;\n"
            + "varying vec2 v_at;\n"
            + "void main() {\n"
            + "    float soft = smoothstep(u_band, u_band + u_reach, abs(v_at.y - u_focus));\n"
            + "    vec2 s = u_step * soft;\n"
            + "    vec4 c = texture2D(u_texture, v_at) * 0.2270270270;\n"
            + "    c += (texture2D(u_texture, v_at + s * 1.3846153846) + texture2D(u_texture, v_at - s * 1.3846153846)) * 0.3162162162;\n"
            + "    c += (texture2D(u_texture, v_at + s * 3.2307692308) + texture2D(u_texture, v_at - s * 3.2307692308)) * 0.0702702703;\n"
            + "    gl_FragColor = c;\n"
            + "}\n";

    private ShaderProgram shader;
    private Mesh mesh;
    private int texture = -1, width, height;
    private boolean broken;
    private final IntBuffer view = BufferUtils.newIntBuffer(16);

    /**
     * @param focus where up the picture the sharp band's middle is: 0 its bottom, 1 its top
     */
    void draw(float focus) {
        if (broken) return;
        GL20 gl = Gdx.gl;
        boolean culling = gl.glIsEnabled(GL20.GL_CULL_FACE), stencil = gl.glIsEnabled(GL20.GL_STENCIL_TEST);
        try {
            if (shader == null) make();
            view.clear();
            gl.glGetIntegerv(GL20.GL_VIEWPORT, view);
            int x = view.get(0), y = view.get(1), w = view.get(2), h = view.get(3);
            if (w < 16 || h < 16) return;
            gl.glDisable(GL20.GL_DEPTH_TEST);
            gl.glDepthMask(false);
            gl.glDisable(GL20.GL_BLEND);
            gl.glDisable(GL20.GL_CULL_FACE);
            gl.glDisable(GL20.GL_STENCIL_TEST);
            gl.glActiveTexture(GL20.GL_TEXTURE0);
            if (texture < 0) {
                texture = gl.glGenTexture();
                width = 0;
            }
            gl.glBindTexture(GL20.GL_TEXTURE_2D, texture);
            // A pixel's reach on this screen, as a part of half its height: the same look on a small window as on a large one.
            float pixels = strength * h / 1080f / 3.23f;
            shader.begin();
            shader.setUniformi("u_texture", 0);
            shader.setUniformf("u_focus", focus);
            shader.setUniformf("u_band", band * 0.5f);
            shader.setUniformf("u_reach", reach * 0.5f);
            for (int pass = 0; pass < 2; pass++) {
                if (w != width || h != height) {
                    gl.glCopyTexImage2D(GL20.GL_TEXTURE_2D, 0, GL20.GL_RGBA, x, y, w, h, 0);
                    gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MIN_FILTER, GL20.GL_LINEAR);
                    gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_MAG_FILTER, GL20.GL_LINEAR);
                    gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_S, GL20.GL_CLAMP_TO_EDGE);
                    gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL20.GL_TEXTURE_WRAP_T, GL20.GL_CLAMP_TO_EDGE);
                    width = w;
                    height = h;
                } else {
                    gl.glCopyTexSubImage2D(GL20.GL_TEXTURE_2D, 0, 0, 0, x, y, w, h);
                }
                if (pass == 0) shader.setUniformf("u_step", pixels / w, 0f);
                else shader.setUniformf("u_step", 0f, pixels / h);
                mesh.render(shader, GL20.GL_TRIANGLE_FAN, 0, 4);
            }
            shader.end();
        } catch (Throwable unable) {
            broken = true;
            System.out.println("[Delver Diorama] tilt-shift left off: " + unable);
        } finally {
            // The game gets its drawing back as it expects to find it.
            gl.glBindTexture(GL20.GL_TEXTURE_2D, 0);
            gl.glDepthMask(true);
            gl.glEnable(GL20.GL_DEPTH_TEST);
            if (stencil) gl.glEnable(GL20.GL_STENCIL_TEST);
            if (culling) gl.glEnable(GL20.GL_CULL_FACE);
            GlRenderer.clearBoundTexture();
        }
    }

    private void make() {
        ShaderProgram made = new ShaderProgram(VERTEX, FRAGMENT);
        if (!made.isCompiled()) {
            String log = made.getLog();
            made.dispose();
            throw new IllegalStateException("shader: " + log);
        }
        shader = made;
        mesh = new Mesh(true, 4, 0, VertexAttribute.Position(), VertexAttribute.TexCoords(0));
        mesh.setVertices(new float[] {-1f, -1f, 0f, 0f, 0f, 1f, -1f, 0f, 1f, 0f, 1f, 1f, 0f, 1f, 1f, -1f, 1f, 0f, 0f, 1f});
    }
}
