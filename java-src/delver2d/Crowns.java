package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.interrupt.dungeoneer.entities.Entity;
import com.interrupt.dungeoneer.gfx.drawables.DrawableMesh;

import java.lang.reflect.Field;
import java.util.IdentityHashMap;

/**
 * The tops of trees. The world is cut off a little over the player's head, and a tree is taller than that: the
 * game draws its trunk and the lower ends of its boughs, cut through, a hollow cross of boards with nothing on
 * it. What it lost is drawn here, over the picture, from where the cut went through it up: nothing under the
 * cut lies between the eye, far overhead, and anything over the cut, so the tops need no depth to be right.
 * The trunk is still the game's, and the two meet at the cut.
 *
 * A tree is a thing with a shape whose file is named as one (tree, pine, palm, bush, shrub): that holds for the
 * game's own and for other mods' that name theirs so.
 */
final class Crowns {
    /** As many windows as the near walls have: see Quads. */
    private static final int WINDOWS = Quads.WINDOWS;
    private final float[] none = new float[WINDOWS * 4], one = new float[WINDOWS * 4];
    private static final String VERTEX = "attribute vec4 a_position;\nattribute vec2 a_texCoord0;\n"
            + "uniform mat4 u_model, u_view;\nuniform float u_lift;\nvarying vec2 v_look;\nvarying float v_height;\nvarying vec4 v_at;\n"
            + "void main() {\n  vec4 at = u_model * vec4(a_position.xyz, 1.0);\n  v_look = a_texCoord0;\n  v_height = at.y;\n"
            + "  at.y += u_lift;\n  gl_Position = u_view * at;\n  v_at = gl_Position;\n}\n";
    private static final String FRAGMENT = "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            + "uniform sampler2D u_look;\nuniform float u_from;\nuniform vec4 u_tone;\nuniform vec4 u_window[" + WINDOWS + "];\nuniform float u_wide;\n"
            + "varying vec2 v_look;\nvarying float v_height;\nvarying vec4 v_at;\n"
            // Only what was over the cut, and not what is clear in the tree's own look.
            + "void main() {\n  vec4 c = texture2D(u_look, v_look);\n  if (v_height < u_from || c.a < 0.5) discard;\n"
            // Round a place in the picture it is clearer, the more the nearer: a window on who stands under it.
            + "  float solid = 1.0;\n  vec2 here = v_at.xy / v_at.w;\n"
            + "  for (int i = 0; i < " + WINDOWS + "; i++) {\n    vec4 w = u_window[i];\n    if (w.z > 0.0) {\n"
            + "      vec2 off = (here - w.xy) * vec2(u_wide, 1.0);\n"
            + "      solid = min(solid, mix(w.w, 1.0, smoothstep(0.45, 1.0, length(off) / w.z)));\n    }\n  }\n"
            + "  gl_FragColor = vec4(c.rgb * u_tone.rgb, u_tone.a * solid);\n}\n";

    private ShaderProgram shader;
    private boolean broken;
    private Field placed, baked;
    private final Matrix4 model = new Matrix4(), turn = new Matrix4();
    private final BoundingBox box = new BoundingBox();
    /** How high each shape goes over its own foot, as it is built: worked out once a shape. */
    private final IdentityHashMap<Mesh, Float> heights = new IdentityHashMap<Mesh, Float>();

    /**
     * Another level: the shapes of the one before are the game's to throw away, and what was measured of them
     * here would keep them, and each level's after them, for as long as the game runs.
     */
    void forget() {
        heights.clear();
    }
    /**
     * By the name itself, not by the String that holds it: another mod may give a thing a newly made String of
     * the same name every frame, and each would be remembered for good, until there is no memory left.
     */
    private final java.util.HashMap<String, Boolean> named = new java.util.HashMap<String, Boolean>();

    /** Whether the thing is a tree, by the name of its shape. */
    boolean tree(Entity e) {
        if (!(e.drawable instanceof DrawableMesh)) return false;
        String file = ((DrawableMesh) e.drawable).meshFile;
        if (file == null) return false;
        Boolean known = named.get(file);
        if (known == null) {
            known = treeName(file);
            named.put(file, known);
        }
        return known;
    }

    /** Whether a shape's file is named as a tree's. */
    static boolean treeName(String file) {
        if (file == null) return false;
        String name = file.toLowerCase();
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);
        return name.contains("tree") || name.contains("pine") || name.contains("palm") || name.contains("bush") || name.contains("shrub");
    }

    boolean ready() {
        if (shader != null || broken) return !broken;
        try {
            ShaderProgram made = new ShaderProgram(VERTEX, FRAGMENT);
            if (!made.isCompiled()) throw new IllegalStateException(made.getLog());
            shader = made;
            placed = DrawableMesh.class.getDeclaredField("modelView");
            placed.setAccessible(true);
            baked = DrawableMesh.class.getDeclaredField("bakedMesh");
            baked.setAccessible(true);
        } catch (Exception unable) {
            broken = true;
            System.out.println("[Delver Diorama] the tops of trees are not drawn: " + unable);
        }
        return !broken;
    }

    void begin(Matrix4 view) {
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        shader.begin();
        shader.setUniformi("u_look", 0);
        shader.setUniformMatrix("u_view", view);
        shader.setUniform4fv("u_window[0]", none, 0, none.length);
        shader.setUniformf("u_wide", 1f);
    }

    /**
     * What is drawn from now on is clearer round a place in the picture: x and y as the picture runs from -1 to
     * 1, how far the window reaches (as its height runs), how solid its middle is, and how wide the picture is
     * for its height.
     */
    void window(float x, float y, float reach, float solid, float wide) {
        one[0] = x;
        one[1] = y;
        one[2] = reach;
        one[3] = solid;
        shader.setUniform4fv("u_window[0]", one, 0, one.length);
        shader.setUniformf("u_wide", wide);
    }

    /** The same with several windows: four numbers each, as for the one, those with no reach left out. */
    void windows(float[] four, float wide) {
        shader.setUniform4fv("u_window[0]", four, 0, Math.min(four.length, WINDOWS * 4));
        shader.setUniformf("u_wide", wide);
    }

    void end() {
        shader.end();
    }

    /**
     * Where the tree is placed and the shape it is drawn with: false if it has none. After this, {@link #top} is
     * how high it reaches in the world.
     */
    boolean place(Entity e) {
        DrawableMesh d = (DrawableMesh) e.drawable;
        shape = d.loadedMesh;
        if (shape == null) return false;
        if (d.isStaticMesh) {
            // As the game places what it builds into the level.
            model.setToTranslation(e.x, e.z - 0.5f, e.y).scale(d.scale, d.scale, d.scale).mul(turn.setToRotation(Vector3.X, d.dir.y * -90f));
            model.rotate(Vector3.Y, d.rotZ).rotate(Vector3.X, d.rotX).rotate(Vector3.Z, d.rotY);
        } else {
            try {
                Matrix4 at = (Matrix4) placed.get(d);
                if (at == null) return false;
                model.set(at);
                if (baked.get(d) != null) shape = (Mesh) baked.get(d);
            } catch (IllegalAccessException never) {
                return false;
            }
        }
        look = d.loadedTexture;
        Float high = heights.get(shape);
        if (high == null) {
            shape.calculateBoundingBox(box);
            high = box.max.y;
            heights.put(shape, high);
        }
        // Upright, as trees stand: its height in the world is its own, scaled.
        top = model.getValues()[Matrix4.M13] + high * (d.isStaticMesh ? d.scale : model.getScaleY());
        return look != null;
    }

    /** Set by place(). */
    float top;
    private Mesh shape;
    private Texture look;

    /** Draws the tree placed last, from that height up, lifted by that much, in that light and that solid. */
    void draw(float from, float lift, float r, float g, float b, float alpha) {
        look.bind();
        shader.setUniformMatrix("u_model", model);
        shader.setUniformf("u_from", from);
        shader.setUniformf("u_lift", lift);
        shader.setUniformf("u_tone", r, g, b, alpha);
        shape.render(shader, GL20.GL_TRIANGLES);
    }

    void dispose() {
        if (shader != null) shader.dispose();
        shader = null;
    }
}
