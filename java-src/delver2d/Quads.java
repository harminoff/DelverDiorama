package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.interrupt.dungeoneer.gfx.TextureAtlas;

/** Draws textured, tinted four-cornered pieces in the world: a sprite batch with a height. */
final class Quads {
    private static final int MAX = 1024, SIZE = 6;
    private final float[] vertices = new float[MAX * 4 * SIZE];
    private Mesh mesh;
    private ShaderProgram shader, outline, strong, pierced;
    private boolean flat, lit, windowed, unpierced;
    /** The windows: for each, where it is in the picture (x and y from -1 to 1), how far it reaches, how solid its middle is. */
    static final int WINDOWS = 12;
    private final float[] windows = new float[WINDOWS * 4];
    private float wide = 1f;
    /**
     * How a sheet of the level's textures is read. Another mod (Delver HD) has those sheets read smoothly and keeps
     * each texture pixel crisp in its own shaders; read plainly, as here before, such a sheet came out blurred, each
     * pixel of a texture run into the next. So the same is done here: inside a texture pixel the read lands on its
     * middle and is that pixel's colour, and only within a screen pixel of the line to the next does it slide
     * across, blending the two. It is kept inside the texture's own place on the sheet, so nothing of the texture
     * beside it shows along an edge. A sheet of no size is read as it is.
     */
    private static final String LOOK = "uniform vec3 u_sheet;\nvec4 look(vec2 at) {\n  if (u_sheet.x <= 0.0) return texture2D(u_texture, at);\n"
            + "  vec2 texel = at * u_sheet.xy;\n  vec2 seam = floor(texel + 0.5);\n  vec2 across = max(fwidth(texel), vec2(0.0001));\n"
            + "  vec2 inside = seam + clamp((texel - seam) / across, -0.5, 0.5);\n"
            + "  float first = floor(texel.x / u_sheet.z) * u_sheet.z;\n  inside.x = clamp(inside.x, first + 0.5, first + u_sheet.z - 0.5);\n"
            + "  return texture2D(u_texture, inside / u_sheet.xy);\n}\n";
    /** False: sheets are read as they are, to see what the crisp read does (the dev server's /crisp). */
    static boolean crisp = true;
    /** The sheet each texture seen is of, or NONE: looked up once. */
    private final java.util.IdentityHashMap<Texture, Object> sheets = new java.util.IdentityHashMap<Texture, Object>();
    private static final Object NONE = new Object();
    private Texture texture;
    private int count;
    private final Matrix4 matrix = new Matrix4();

    private void make() {
        mesh = new Mesh(false, MAX * 4, MAX * 6, VertexAttribute.Position(), VertexAttribute.ColorPacked(), VertexAttribute.TexCoords(0));
        short[] indices = new short[MAX * 6];
        for (int i = 0, v = 0; i < indices.length; i += 6, v += 4) {
            indices[i] = (short) v;
            indices[i + 1] = (short) (v + 1);
            indices[i + 2] = (short) (v + 2);
            indices[i + 3] = (short) (v + 2);
            indices[i + 4] = (short) (v + 3);
            indices[i + 5] = (short) v;
        }
        mesh.setIndices(indices);
        String each = "attribute vec4 a_position;\nattribute vec4 a_color;\nattribute vec2 a_texCoord0;\nuniform mat4 u_projTrans;\n"
                + "varying vec4 v_color;\nvarying vec2 v_at;\nvoid main() {\n  v_color = a_color;\n  v_at = a_texCoord0;\n  gl_Position = u_projTrans * a_position;\n}\n";
        String dot = "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec4 v_color;\nvarying vec2 v_at;\nuniform sampler2D u_texture;\n"
                + "void main() {\n  if (texture2D(u_texture, v_at).a < 0.5) discard;\n  gl_FragColor = v_color;\n}\n";
        outline = new ShaderProgram(each, dot);
        if (!outline.isCompiled()) {
            System.out.println("[Delver Diorama] no flashes: " + outline.getLog());
            outline.dispose();
            outline = null;
        }
        // A tint's alpha comes a shade short of full (see windows below, and the game's own batch): made up here.
        String whole = "attribute vec4 a_position;\nattribute vec4 a_color;\nattribute vec2 a_texCoord0;\nuniform mat4 u_projTrans;\n"
                + "varying vec4 v_color;\nvarying vec2 v_at;\nvoid main() {\n  v_color = a_color;\n  v_color.a = v_color.a * (255.0 / 254.0);\n"
                + "  v_at = a_texCoord0;\n  gl_Position = u_projTrans * a_position;\n}\n";
        String plain = "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec4 v_color;\nvarying vec2 v_at;\nuniform sampler2D u_texture;\n" + LOOK
                + "void main() {\n  gl_FragColor = v_color * look(v_at);\n}\n";
        shader = new ShaderProgram(whole, plain);
        if (!shader.isCompiled()) {
            System.out.println("[Delver Diorama] textures read as they are: " + shader.getLog());
            shader.dispose();
            shader = SpriteBatch.createDefaultShader();
        }
        String twice = "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec4 v_color;\nvarying vec2 v_at;\nuniform sampler2D u_texture;\n" + LOOK
                + "void main() {\n  vec4 c = look(v_at);\n  gl_FragColor = vec4(c.rgb * v_color.rgb * 2.0, c.a * v_color.a);\n}\n";
        strong = new ShaderProgram(each, twice);
        if (!strong.isCompiled()) {
            System.out.println("[Delver Diorama] no light on the player over their picture's own: " + strong.getLog());
            strong.dispose();
            strong = null;
        }
    }

    /**
     * From now on a tint counts twice: half of white leaves a picture as it is, and more lights it up. A tint can
     * say no more than white, and the floor is often lit brighter than that. False if that cannot be done.
     */
    boolean lit(boolean on) {
        flush();
        lit = on && strong != null;
        return lit;
    }

    /**
     * From now on, until the next begin, what is drawn is clearer round some places in the picture, the more
     * the nearer to one: windows on who stands behind it. Four numbers a window (see above), a reach of nothing
     * for one that is not there; and how wide the picture is for its height. False if that cannot be done.
     */
    boolean windows(float[] four, float aspect) {
        flush();
        if (mesh == null) make();
        if (pierced == null && !unpierced) {
            String each = "attribute vec4 a_position;\nattribute vec4 a_color;\nattribute vec2 a_texCoord0;\nuniform mat4 u_projTrans;\n"
                    + "varying vec4 v_color;\nvarying vec2 v_at;\nvarying vec4 v_where;\nvoid main() {\n  v_color = a_color;\n  v_color.a = v_color.a * (255.0 / 254.0);\n"
                    + "  v_at = a_texCoord0;\n  gl_Position = u_projTrans * a_position;\n  v_where = gl_Position;\n}\n";
            String holed = "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec4 v_color;\nvarying vec2 v_at;\nvarying vec4 v_where;\n"
                    + "uniform sampler2D u_texture;\nuniform vec4 u_window[" + WINDOWS + "];\nuniform float u_wide;\n" + LOOK
                    + "void main() {\n  vec4 c = v_color * look(v_at);\n  vec2 here = v_where.xy / v_where.w;\n  float solid = 1.0;\n"
                    + "  for (int i = 0; i < " + WINDOWS + "; i++) {\n    vec4 w = u_window[i];\n    if (w.z > 0.0) {\n"
                    + "      vec2 off = (here - w.xy) * vec2(u_wide, 1.0);\n"
                    + "      solid = min(solid, mix(w.w, 1.0, smoothstep(0.45, 1.0, length(off) / w.z)));\n    }\n  }\n"
                    + "  gl_FragColor = vec4(c.rgb, c.a * solid);\n}\n";
            pierced = new ShaderProgram(each, holed);
            if (!pierced.isCompiled()) {
                System.out.println("[Delver Diorama] no windows in the near walls: " + pierced.getLog());
                pierced.dispose();
                pierced = null;
                unpierced = true;
            }
        }
        if (pierced == null) return false;
        System.arraycopy(four, 0, windows, 0, windows.length);
        wide = aspect;
        windowed = true;
        return true;
    }

    /** From now on pictures are filled with their tint alone, in their own outline. False if that cannot be done. */
    boolean flat(boolean on) {
        flush();
        flat = on && outline != null;
        return flat;
    }

    void begin(Matrix4 projectionView) {
        if (mesh == null) make();
        matrix.set(projectionView);
        texture = null;
        count = 0;
        flat = lit = windowed = false;
    }

    /** A level-aligned square piece: x and y are the level's, h the height. North (smaller y) is the region's top. */
    void tile(TextureRegion region, float x0, float y0, float x1, float y1, float h, float color) {
        quad(region, x0, y0, x1, y0, x1, y1, x0, y1, h, color);
    }

    /** As {@link #tile}, with a colour for each corner: north-west, north-east, south-east, south-west. */
    void blend(TextureRegion region, float x0, float y0, float x1, float y1, float h, float nw, float ne, float se, float sw) {
        tile(region, x0, y0, x1, y1, h, nw);
        int i = (count - 1) * 4 * SIZE;
        vertices[i + SIZE + 3] = ne;
        vertices[i + SIZE * 2 + 3] = se;
        vertices[i + SIZE * 3 + 3] = sw;
    }

    /** As {@link #tile}, showing only the part of the region between two heights of it (0 its top, 1 its bottom). */
    void strip(TextureRegion region, float x0, float y0, float x1, float y1, float h, float color, float from, float to) {
        float v = region.getV(), dv = region.getV2() - v;
        put(region.getTexture(), x0, y0, x1, y0, x1, y1, x0, y1, h, color, region.getU(), v + dv * from, region.getU2(), v + dv * to);
    }

    /**
     * A level-aligned piece of the tile at tx, ty: it shows the part of the region that lies over it when the
     * region covers the whole tile.
     */
    void part(TextureRegion region, int tx, int ty, float x0, float y0, float x1, float y1, float h, float color) {
        float u = region.getU(), du = region.getU2() - u, v = region.getV(), dv = region.getV2() - v;
        put(region.getTexture(), x0, y0, x1, y0, x1, y1, x0, y1, h, color,
                u + du * (x0 - tx), v + dv * (y0 - ty), u + du * (x1 - tx), v + dv * (y1 - ty));
    }

    /** Corners in the order top left, top right, bottom right, bottom left of the region. */
    void quad(TextureRegion region, float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy, float h, float color) {
        put(region.getTexture(), ax, ay, bx, by, cx, cy, dx, dy, h, color, region.getU(), region.getV(), region.getU2(), region.getV2());
    }

    /**
     * A piece anywhere in the world, each corner as level x, height, level y, in the order top left, top right,
     * bottom right, bottom left of the region.
     */
    void free(TextureRegion region, float ax, float ah, float ay, float bx, float bh, float by,
            float cx, float ch, float cy, float dx, float dh, float dy, float color) {
        Texture t = region.getTexture();
        if (t != texture || count == MAX) {
            flush();
            texture = t;
        }
        float u = region.getU(), v = region.getV(), u2 = region.getU2(), v2 = region.getV2();
        int i = count * 4 * SIZE;
        float[] a = vertices;
        a[i] = ax; a[i + 1] = ah; a[i + 2] = ay; a[i + 3] = color; a[i + 4] = u; a[i + 5] = v;
        a[i + 6] = bx; a[i + 7] = bh; a[i + 8] = by; a[i + 9] = color; a[i + 10] = u2; a[i + 11] = v;
        a[i + 12] = cx; a[i + 13] = ch; a[i + 14] = cy; a[i + 15] = color; a[i + 16] = u2; a[i + 17] = v2;
        a[i + 18] = dx; a[i + 19] = dh; a[i + 20] = dy; a[i + 21] = color; a[i + 22] = u; a[i + 23] = v2;
        count++;
    }

    /** As {@link #free}, with one colour for its two upper corners and another for its two lower ones. */
    void graded(TextureRegion region, float ax, float ah, float ay, float bx, float bh, float by,
            float cx, float ch, float cy, float dx, float dh, float dy, float upper, float lower) {
        free(region, ax, ah, ay, bx, bh, by, cx, ch, cy, dx, dh, dy, upper);
        int i = (count - 1) * 4 * SIZE;
        vertices[i + SIZE * 2 + 3] = lower;
        vertices[i + SIZE * 3 + 3] = lower;
    }

    /** How far down its texture each corner of the piece put last is, in the order its corners were given in. */
    void downs(float a, float b, float c, float d) {
        int i = (count - 1) * 4 * SIZE;
        vertices[i + 5] = a;
        vertices[i + SIZE + 5] = b;
        vertices[i + SIZE * 2 + 5] = c;
        vertices[i + SIZE * 3 + 5] = d;
    }

    /** A colour for each corner of the piece put last, in the order its corners were given in. */
    void tints(float a, float b, float c, float d) {
        int i = (count - 1) * 4 * SIZE;
        vertices[i + 3] = a;
        vertices[i + SIZE + 3] = b;
        vertices[i + SIZE * 2 + 3] = c;
        vertices[i + SIZE * 3 + 3] = d;
    }

    /** Where on its texture each corner of the piece put last is, as u and v in the order its corners were given in. */
    void pins(float[] uv) {
        int i = (count - 1) * 4 * SIZE;
        for (int k = 0; k < 4; k++) {
            vertices[i + k * SIZE + 4] = uv[k * 2];
            vertices[i + k * SIZE + 5] = uv[k * 2 + 1];
        }
    }

    /** Another colour for the two lower corners of the piece put last. */
    void lower(float color) {
        int i = (count - 1) * 4 * SIZE;
        vertices[i + SIZE * 2 + 3] = color;
        vertices[i + SIZE * 3 + 3] = color;
    }

    /**
     * A three-cornered piece of the tile at x, y: each corner shows the part of the region that lies over it
     * when the region covers the whole tile.
     */
    void triangle(TextureRegion region, int x, int y, float ax, float ay, float bx, float by, float cx, float cy, float h, float color) {
        Texture t = region.getTexture();
        if (t != texture || count == MAX) {
            flush();
            texture = t;
        }
        int i = count * 4 * SIZE;
        corner(i, region, x, y, ax, ay, h, color);
        corner(i + SIZE, region, x, y, bx, by, h, color);
        corner(i + SIZE * 2, region, x, y, cx, cy, h, color);
        corner(i + SIZE * 3, region, x, y, cx, cy, h, color);
        count++;
    }

    private void corner(int i, TextureRegion region, int x, int y, float px, float py, float h, float color) {
        float[] a = vertices;
        a[i] = px; a[i + 1] = h; a[i + 2] = py; a[i + 3] = color;
        a[i + 4] = region.getU() + (px - x) * (region.getU2() - region.getU());
        a[i + 5] = region.getV() + (py - y) * (region.getV2() - region.getV());
    }

    private void put(Texture t, float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy, float h, float color,
            float u, float v, float u2, float v2) {
        if (t != texture || count == MAX) {
            flush();
            texture = t;
        }
        int i = count * 4 * SIZE;
        float[] a = vertices;
        a[i] = ax; a[i + 1] = h; a[i + 2] = ay; a[i + 3] = color; a[i + 4] = u; a[i + 5] = v;
        a[i + 6] = bx; a[i + 7] = h; a[i + 8] = by; a[i + 9] = color; a[i + 10] = u2; a[i + 11] = v;
        a[i + 12] = cx; a[i + 13] = h; a[i + 14] = cy; a[i + 15] = color; a[i + 16] = u2; a[i + 17] = v2;
        a[i + 18] = dx; a[i + 19] = h; a[i + 20] = dy; a[i + 21] = color; a[i + 22] = u; a[i + 23] = v2;
        count++;
    }

    void flush() {
        if (count == 0 || texture == null) {
            count = 0;
            return;
        }
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
        texture.bind();
        ShaderProgram with = windowed ? pierced : flat ? outline : lit ? strong : shader;
        with.begin();
        with.setUniformMatrix("u_projTrans", matrix);
        with.setUniformi("u_texture", 0);
        if (with.hasUniform("u_sheet")) {
            TextureAtlas sheet = crisp ? sheet() : null;
            if (sheet == null) with.setUniformf("u_sheet", 0f, 0f, 0f);
            else with.setUniformf("u_sheet", texture.getWidth(), texture.getHeight(), sheet.spriteSize);
        }
        if (windowed) {
            with.setUniform4fv("u_window[0]", windows, 0, windows.length);
            with.setUniformf("u_wide", wide);
        }
        mesh.setVertices(vertices, 0, count * 4 * SIZE);
        mesh.render(with, GL20.GL_TRIANGLES, 0, count * 6);
        with.end();
        count = 0;
    }

    void end() {
        flush();
        texture = null;
    }

    /**
     * The sheet of the level's textures that is being drawn from, if it is one that is read smoothly though the
     * game did not ask for that (its own filter is off): one whose pixels are to be kept crisp here. A sheet the
     * game itself has smooth, as a texture mod asked, stays smooth; so do the pictures made here, and the sprites.
     */
    private TextureAtlas sheet() {
        if (texture.getMagFilter() != Texture.TextureFilter.Linear) return null;
        Object known = sheets.get(texture);
        if (known == null) {
            if (sheets.size() > 64) sheets.clear();
            known = NONE;
            for (TextureAtlas atlas : TextureAtlas.cachedRepeatingAtlases.values()) {
                if (atlas != null && atlas.texture == texture) {
                    known = atlas;
                    break;
                }
            }
            sheets.put(texture, known);
        }
        if (known == NONE) return null;
        TextureAtlas atlas = (TextureAtlas) known;
        return atlas.filter || atlas.spriteSize <= 0 ? null : atlas;
    }

    static float color(float r, float g, float b, float a) {
        return Color.toFloatBits(Math.min(1f, Math.max(0f, r)), Math.min(1f, Math.max(0f, g)), Math.min(1f, Math.max(0f, b)), a);
    }

    void dispose() {
        if (mesh != null) mesh.dispose();
        if (shader != null) shader.dispose();
        if (outline != null) outline.dispose();
        if (pierced != null) pierced.dispose();
        if (strong != null) strong.dispose();
        mesh = null;
        shader = null;
        outline = null;
        strong = null;
        pierced = null;
        unpierced = false;
        sheets.clear();
    }
}
