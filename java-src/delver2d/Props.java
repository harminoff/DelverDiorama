package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.interrupt.dungeoneer.entities.Entity;
import com.interrupt.dungeoneer.gfx.drawables.DrawableMesh;

import java.lang.reflect.Field;

/**
 * The shapes of the things that stand on the ground, drawn once more where the game has drawn them: to mark the
 * points of the picture that are theirs, or to put a thing somewhere else in the colours it has in the picture.
 *
 * The game's pillars stand on the corners where tiles meet, its trees hang over the tiles beside them, and its
 * flat pictures lean back over the tile behind. Ground is cut out of the picture tile by tile (see {@link World}),
 * and each of those things would be cut up along with it. A thing stays whole: it goes with the ground it stands on.
 */
final class Props {
    private static final String VERTEX = "attribute vec4 a_position;\nattribute vec2 a_texCoord0;\n"
            + "uniform mat4 u_model, u_move, u_view, u_taken;\nvarying vec2 v_look;\nvarying vec4 v_taken;\nvarying float v_height;\n"
            + "void main() {\n  vec4 at = u_model * vec4(a_position.xyz, 1.0);\n  v_look = a_texCoord0;\n  v_height = at.y;\n"
            + "  v_taken = u_taken * at;\n  gl_Position = u_view * (u_move * at);\n}\n";
    private static final String FRAGMENT = "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            + "uniform sampler2D u_look, u_picture;\nuniform float u_cut, u_from;\nuniform vec4 u_tone;\n"
            + "varying vec2 v_look;\nvarying vec4 v_taken;\nvarying float v_height;\n"
            // What was over the cut is not in the picture, and nor is what is clear in the thing's own look.
            + "void main() {\n  if (v_height > u_cut || v_height < u_from || texture2D(u_look, v_look).a < 0.5) discard;\n"
            + "  vec2 at = v_taken.xy / v_taken.w * 0.5 + 0.5;\n"
            // Nor is what was off the screen.
            + "  if (at.x < 0.0 || at.y < 0.0 || at.x > 1.0 || at.y > 1.0) discard;\n"
            + "  gl_FragColor = vec4(texture2D(u_picture, at).rgb * u_tone.rgb, u_tone.a);\n}\n";

    private ShaderProgram shader;
    private boolean broken;
    /** Where the game keeps how a thing that is not built into the level is placed, and the shape it has lit for it. */
    private Field placed, baked;
    private Mesh board;
    private final float[] corners = new float[20];
    private final Matrix4 model = new Matrix4(), turn = new Matrix4(), none = new Matrix4();

    /** Whether things can be drawn at all. */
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
            board = new Mesh(false, 4, 6, VertexAttribute.Position(), VertexAttribute.TexCoords(0));
            board.setIndices(new short[] {0, 1, 2, 2, 3, 0});
        } catch (Exception unable) {
            broken = true;
            System.out.println("[Delver Diorama] things are cut up with the ground: " + unable);
        }
        return !broken;
    }

    /**
     * Begins drawing things.
     *
     * @param view what they are drawn with
     * @param taken what the picture was taken with
     * @param picture the picture, or anything at all while only marking
     */
    void begin(Matrix4 view, Matrix4 taken, Texture picture, float cut) {
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE1);
        picture.bind();
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        shader.begin();
        shader.setUniformi("u_look", 0);
        shader.setUniformi("u_picture", 1);
        shader.setUniformMatrix("u_view", view);
        shader.setUniformMatrix("u_taken", taken);
        shader.setUniformf("u_cut", cut);
        from(-1000f);
        move(null, 1f, 1f);
    }

    void end() {
        shader.end();
    }

    /** Where what is drawn next has got to (null: it is in its place), how light it is and how solid. */
    void move(Matrix4 to, float tone, float alpha) {
        shader.setUniformMatrix("u_move", to == null ? none : to);
        shader.setUniformf("u_tone", tone, tone, tone, alpha);
    }

    /** How far down things are drawn, by where they stand in the picture. */
    void from(float height) {
        shader.setUniformf("u_from", height);
    }

    /** A thing with a shape. */
    void solid(Entity e, Texture white) {
        DrawableMesh d = (DrawableMesh) e.drawable;
        Mesh mesh = d.loadedMesh;
        if (mesh == null) return;
        if (d.isStaticMesh) {
            // As the game places what it builds into the level.
            model.setToTranslation(e.x, e.z - 0.5f, e.y).scale(d.scale, d.scale, d.scale).mul(turn.setToRotation(Vector3.X, d.dir.y * -90f));
            model.rotate(Vector3.Y, d.rotZ).rotate(Vector3.X, d.rotX).rotate(Vector3.Z, d.rotY);
        } else {
            try {
                Matrix4 at = (Matrix4) placed.get(d);
                if (at == null) return;
                model.set(at);
                if (baked.get(d) != null) mesh = (Mesh) baked.get(d);
            } catch (IllegalAccessException never) {
                return;
            }
        }
        (d.loadedTexture == null ? white : d.loadedTexture).bind();
        shader.setUniformMatrix("u_model", model);
        mesh.render(shader, GL20.GL_TRIANGLES);
    }

    /** A thing that is a flat picture on a board: its middle, and from there to its right edge and to its top. */
    void flat(TextureRegion look, float x, float h, float y, float rx, float ry, float ux, float uh, float uy) {
        corner(0, x - rx + ux, h + uh, y - ry + uy, look.getU(), look.getV());
        corner(1, x + rx + ux, h + uh, y + ry + uy, look.getU2(), look.getV());
        corner(2, x + rx - ux, h - uh, y + ry - uy, look.getU2(), look.getV2());
        corner(3, x - rx - ux, h - uh, y - ry - uy, look.getU(), look.getV2());
        board.setVertices(corners);
        look.getTexture().bind();
        shader.setUniformMatrix("u_model", none);
        board.render(shader, GL20.GL_TRIANGLES);
    }

    private void corner(int k, float x, float h, float y, float u, float v) {
        corners[k * 5] = x;
        corners[k * 5 + 1] = h;
        corners[k * 5 + 2] = y;
        corners[k * 5 + 3] = u;
        corners[k * 5 + 4] = v;
    }

    void dispose() {
        if (shader != null) shader.dispose();
        if (board != null) board.dispose();
        shader = null;
        board = null;
    }
}
