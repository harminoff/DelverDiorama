package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.NumberUtils;
import com.interrupt.dungeoneer.GameManager;
import com.interrupt.dungeoneer.entities.DirectionalEntity;
import com.interrupt.dungeoneer.entities.Entity;
import com.interrupt.dungeoneer.entities.Item;
import com.interrupt.dungeoneer.entities.Ladder;
import com.interrupt.dungeoneer.entities.Monster;
import com.interrupt.dungeoneer.entities.Player;
import com.interrupt.dungeoneer.entities.projectiles.Projectile;
import com.interrupt.dungeoneer.game.Game;
import com.interrupt.dungeoneer.game.Level;
import com.interrupt.dungeoneer.game.Options;
import com.interrupt.dungeoneer.gfx.GlRenderer;
import com.interrupt.dungeoneer.gfx.TextureAtlas;
import com.interrupt.dungeoneer.gfx.drawables.DrawableMesh;
import com.interrupt.dungeoneer.gfx.drawables.DrawableSprite;
import com.interrupt.dungeoneer.tiles.Tile;

import java.util.HashMap;

/**
 * What is drawn into the game's own world, once a frame after the game has drawn everything else into it.
 *
 * The game draws the faces of walls and nothing behind them: seen from above, rock is a hole. So every tile
 * that is not open floor the player knows is drawn here as a block: rock the player has seen gets a top in
 * its wall's own look, and everything not yet seen (rock or rooms) is a black block that hides what is in it.
 * A wall with known floor right behind it is cut down to a low stub, so it hides next to none of the floor it
 * bounds and is still seen to be a wall; but not one
 * with known floor before it as well, a pillar or a wall between two rooms, whose faces the game has drawn:
 * that one stands, a block with its top where those faces end.
 *
 * Over that, the things that make the picture readable from above: a rim along every edge too high to walk
 * up (amber where a jump will do), a shadow on the ground under the player and under monsters, the player
 * themself, and a shade over the places the player has been but cannot see now.
 */
final class World {
    /** The thief among the dungeon's people is the adventurer's double, and has frames to move with. */
    private static final String HERO_ATLAS = "entities_dungeon";
    private static final int HERO_IDLE = 48, HERO_ATTACK = 52, HERO_HURT = 56, HERO_DEAD = 62;
    /** The adventurer's one picture among the game's people (entities.png, row 19): used if the thief is not there. */
    private static final int HERO_STILL = 19 * 16;
    private static final String DEFAULT_ATLAS = "t1";
    /** How many tiles round the player are drawn as blocks. */
    private static final int REACH = 22, SPAN = REACH * 2 + 1;
    private static final byte SEEN = 0, WALL = 1, UNKNOWN = 2, MEMORY = 3;
    /** What the player walks up without jumping, and what a jump adds to it. */
    private static final float STEP = 0.37f, JUMP = 0.72f;
    private static final int[] SIDE_X = {0, 0, 1, -1};
    private static final int[] SIDE_Y = {1, -1, 0, 0};
    private static final int[] NEAR_X = {0, 0, 1, -1, 1, -1, 1, -1};
    private static final int[] NEAR_Y = {1, -1, 0, 0, 1, 1, -1, -1};

    private final Quads quads = new Quads();
    private final Backs backs = new Backs();
    private final java.nio.IntBuffer bits = com.badlogic.gdx.utils.BufferUtils.newIntBuffer(16);
    private final HashMap<String, TextureAtlas> atlases = new HashMap<String, TextureAtlas>();
    private final Color light = new Color();
    private final byte[] kind = new byte[SPAN * SPAN];
    /** The top of each block (or of the shade over a remembered place), and the floor of each open place. */
    private final float[] top = new float[SPAN * SPAN], floor = new float[SPAN * SPAN];
    /** The top of a block that is not drawn at all: rock with nothing known beside it. */
    private static final float VOID = -1000f;
    /** For a place not yet seen, how high its walls stand over its dark floor; for a wall, the floor at its foot. */
    private final float[] roof = new float[SPAN * SPAN], foot = new float[SPAN * SPAN];
    private final float[] boxFloor = new float[SPAN * SPAN], boxLow = new float[SPAN * SPAN];
    /** For rock that roofs a lower place, the ceiling of that place: the rock is only there from that height up. */
    private final float[] under = new float[SPAN * SPAN];
    /** Such rock over a place not yet seen: the way in under it is hung with black. */
    private final boolean[] blind = new boolean[SPAN * SPAN];
    /** A roof laid flat on its own place's floor: no top is drawn for it. */
    private final boolean[] bare = new boolean[SPAN * SPAN];
    /** Rock cut down to a stub over the floor behind it, so that it does not hide that floor (or laid flat, if the stub is nothing). */
    private final boolean[] laid = new boolean[SPAN * SPAN];
    /**
     * How much each rock tile is of the place the player is in, 0 to 1: rock that stands beside floor they can
     * see now. That rock is shown in full, a wall one tile thick round the place; the walls of the places they
     * are not in now are dim, as those places are; and the rock behind the walls, with no known floor beside
     * it, is black: the picture is the place, not the rock round it. By level tile, eased as the player
     * moves, and by window tile for this frame.
     */
    private float[] hereAt = new float[0];
    /** How much of its light the rock of a remembered place keeps. Not final: the dev tools try others. */
    static float REMEMBERED = 0.5f;
    /** The look of each rock tile's top, by level tile, and the frame it was last worked out in. */
    private TextureRegion[] topLooks = new TextureRegion[0];
    private int[] topLookAge = new int[0];
    private final TextureRegion[] voteFor = new TextureRegion[32];
    private final float[] votes = new float[32];
    private int voted;
    /** For the sides of blocks: so much of a wall's look as the side is high. */
    private final TextureRegion cropped = new TextureRegion();
    private final float[] here = new float[SPAN * SPAN];
    private static final float HERE_TIME = 0.3f;
    /** The floor the player can walk to from where they stand, by level tile; and which tiles those are. */
    private boolean[] lane = new boolean[0];
    private final int[] laneTiles = new int[SPAN * SPAN], queue = new int[SPAN * SPAN];
    private int laneCount;
    private float heroFeet;
    /** A place whose ceiling is this far under the cut is another storey, under rock: its roof is drawn, not it. */
    static final float UNDER = 1.7f;
    /** How deep the beam is that tops the rock over a low doorway. */
    private static final float BEAM = 0.22f;
    /** How high a strip of a block's side, over the wall the game has drawn, is still drawn as plain cut rock. */
    private static final float COPING = 0.45f;
    /** The player's settings, and the solid things over the player's head that were taken out of the picture. */
    boolean seeThrough = true, shading = true;
    Array<Entity> lids;
    /** Which things were left out of the picture. */
    Veil veil;
    /** The level's shape as it is built without the rock over low ways through, where it is. */
    Lintels shape;
    private float window;
    private Level lightsOf;
    private float[] wallLight = new float[0];
    private int[] wallLightAge = new int[0];
    private int frame;
    private TextureRegion white, blob;
    private TopCamera cam;
    private Sight sight;
    /** The level tile at the window's first corner. */
    private int winX, winY;
    /** Just under the height the camera cuts the world off at: nothing is drawn higher. */
    private float cut;
    /** For the dev tools. */
    int darkBoxes, fliersDrawn, stencilBits = -1;
    private float shadeR, shadeG, shadeB;

    private float clock = 20f, swing, hurt;
    /** How the player is drawn: from behind or from the front, and turned to the left or to the right. */
    private boolean heroAway, heroLeft;
    /** How far round (as a sine) they must turn past side on, or past straight on, to be drawn the other way. */
    private static final float TURN = 0.2f;
    /** How far up the screen (as a sine) they must be turned to be drawn from behind. */
    private static final float AWAY = 0.35f;
    /** Which tiles stand, and where the others are on their way in or out. */
    private final Ground ground = new Ground();
    /** The tiles of the window that are cut out of the picture: on their way, or not there at all. */
    private final boolean[] cutOut = new boolean[SPAN * SPAN], wanted = new boolean[SPAN * SPAN];
    /** How many are cut out, and how many of those are on their way. */
    int cutOuts, onTheirWay;
    private boolean fresh;
    /** The player's settings: tiles drop in and fall away; and within how many tiles none falls away (0: none ever does). */
    boolean animate = true;
    float keep = 6f;
    /** How high over the floor behind it such a stub stands: enough to be seen to stand, and hide next to nothing. */
    float stub = 0.3f;
    /** Whether ground is tinted by its height against the player's. */
    boolean tints = true;
    /** Whether the player and the monsters are lit to go with the floor they stand on. */
    boolean figures = true;
    /** Who has just been hit, or null for no flashes. */
    Feel feel;
    private float heroX, heroY;
    private int heroTileX, heroTileY;
    private TextureRegion fade;
    /** How light each side of a block is, south, north, east, west: tops are lightest, and no two sides alike. */
    private static final float[] SIDE_LIGHT = {0.4f, 0.36f, 0.3f, 0.26f};
    private int lastHp = Integer.MIN_VALUE;
    /** For the dev tools. */
    int drawnWalls, drawnDark;

    void draw(TopCamera camera, Sight seeing, Controls controls, Game game) {
        Level level = game.level;
        Player p = game.player;
        cam = camera;
        sight = seeing;
        // The game can change levels between the mod's turn in the frame and this drawing: sight is then still
        // of the level before, and every tile it says is inside would be looked up in this level's tables by
        // that level's size, past their end. It is brought up to this level first.
        if (!sight.of(level)) sight.update(level, p);
        white = GameManager.renderer.flashRegion;
        if (white == null) return;
        if (blob == null) blob = makeBlob();
        if (fade == null) fade = makeFade();
        frame++;
        clock += Math.min(0.1f, Gdx.graphics.getDeltaTime());
        heroX = p.x;
        heroY = p.y;
        heroTileX = (int) Math.floor(p.x);
        heroTileY = (int) Math.floor(p.y);
        heroFeet = p.z - 0.5f;
        fresh = false;
        if (lightsOf != level || wallLight.length != level.width * level.height * 3) {
            lightsOf = level;
            ground.reset(level.width * level.height);
            hereAt = new float[level.width * level.height];
            topLooks = new TextureRegion[level.width * level.height];
            topLookAge = new int[level.width * level.height];
            topFlat = new float[level.width * level.height][];
            looks.clear();
            unmeasured.clear();
            lane = new boolean[level.width * level.height];
            laneCount = 0;
            fresh = true;
            wallLight = new float[level.width * level.height * 3];
            wallLightAge = new int[level.width * level.height];
            atlases.clear();
        }

        winX = (int) Math.floor(p.x) - REACH;
        winY = (int) Math.floor(p.y) - REACH;
        cut = cam.cutHeight - 0.03f;
        // Rock with nothing known beside it lies at about the height of the floor the player is on.
        float base = Math.round(cam.head - 0.5f) - 0.02f;
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) measure(winX + i, winY + j, i + j * SPAN, base);
        }
        places();
        reach();
        GL20 gl = Gdx.gl;
        if (stencilBits < 0 || frame % 120 == 0) {
            bits.clear();
            gl.glGetIntegerv(GL20.GL_STENCIL_BITS, bits);
            stencilBits = bits.get(0);
        }
        settle();

        boolean culling = gl.glIsEnabled(GL20.GL_CULL_FACE), stencil = gl.glIsEnabled(GL20.GL_STENCIL_TEST);
        try {
            measure(gl);
            paint(gl, level, p, controls);
        } finally {
            // Whatever happened, the game gets its drawing back as it expects to find it.
            gl.glColorMask(true, true, true, true);
            gl.glDepthFunc(GL20.GL_LEQUAL);
            gl.glDepthMask(true);
            gl.glEnable(GL20.GL_DEPTH_TEST);
            if (stencil) gl.glEnable(GL20.GL_STENCIL_TEST);
            else gl.glDisable(GL20.GL_STENCIL_TEST);
            gl.glDisable(GL20.GL_BLEND);
            if (culling) gl.glEnable(GL20.GL_CULL_FACE);
            else gl.glDisable(GL20.GL_CULL_FACE);
            GlRenderer.clearBoundTexture();
        }
    }

    private void paint(GL20 gl, Level level, Player p, Controls controls) {
        gl.glDisable(GL20.GL_CULL_FACE);
        gl.glDisable(GL20.GL_BLEND);
        gl.glEnable(GL20.GL_DEPTH_TEST);
        gl.glDepthFunc(GL20.GL_LEQUAL);
        gl.glDepthMask(true);
        quads.begin(cam.world);
        blocks(level);
        quads.flush();
        if ((hide & 8) == 0) unseen(gl);

        // Marks on the ground, and the player: laid over the world without hiding anything behind them.
        gl.glEnable(GL20.GL_BLEND);
        gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        gl.glDepthMask(false);
        if (shading && (hide & 128) == 0) {
            // Brighter, not painted over: what is there already, and that much of it again.
            gl.glBlendFunc(GL20.GL_DST_COLOR, GL20.GL_ONE);
            floors();
            if ((hide & 4096) == 0) lips();
            ledges();
            quads.flush();
            gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
        if (onTheirWay > 0 || flashing) {
            gl.glBlendFunc(GL20.GL_DST_COLOR, GL20.GL_ONE);
            landings();
            quads.flush();
            gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
        if (shading && (hide & 32) == 0) {
            if (tints) {
                // Twice the one times the other: a colour over the middle grey lightens, one under it darkens.
                quads.flush();
                gl.glBlendFunc(GL20.GL_DST_COLOR, GL20.GL_SRC_COLOR);
                tiers();
                quads.flush();
                gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            } else {
                depths();
            }
        }
        if (shading && (hide & 65536) == 0) stairs();
        if (shading && (hide & 64) == 0) faces();
        if ((hide & 16) == 0) {
            edges();
            rims();
        }
        shadows(level, p);
        quads.flush();
        // Land higher than the world is cut off at: its floor, where it really is, as glass.
        gl.glDisable(GL20.GL_DEPTH_TEST);
        quads.begin(cam.plain);
        if ((hide & 1) == 0) above(level);
        if ((hide & 2) == 0) lids();
        ladders(level);
        // Who moves is never cut up with the ground: with tiles to be cut out of the picture, they come after that.
        boolean whole = cutOuts == 0;
        if (whole) {
            crowns(level, p);
            fliers(level, p);
        }
        quads.flush();
        quads.begin(cam.world);
        gl.glEnable(GL20.GL_DEPTH_TEST);
        window(gl, level, p);
        if (whole) {
            figures(gl, level, p);
            flashes(level, p);
            hero(level, p, controls);
        }
        quads.flush();
        // Marked now, while the picture's depth is still that of the ground and not of the shade over it.
        if (!whole) markCuts(gl);

        // The shade over remembered places: first only its shape, then its colour once where it is nearest.
        gl.glDepthMask(true);
        gl.glColorMask(false, false, false, false);
        if ((hide & 4) == 0) shade();
        quads.flush();
        gl.glColorMask(true, true, true, true);
        gl.glDepthFunc(GL20.GL_EQUAL);
        gl.glDepthMask(false);
        if ((hide & 4) == 0) shade();
        quads.end();
        gl.glDepthFunc(GL20.GL_LEQUAL);
        if (whole) return;

        cutUp(gl);
        gl.glDisable(GL20.GL_DEPTH_TEST);
        quads.begin(cam.plain);
        crowns(level, p);
        fliers(level, p);
        quads.flush();
        quads.begin(cam.world);
        gl.glEnable(GL20.GL_DEPTH_TEST);
        figures(gl, level, p);
        flashes(level, p);
        hero(level, p, controls);
        quads.end();
    }

    /** Whether some tile has just landed. */
    private boolean flashing;
    /** The lowest floor in the window. */
    private float lowest;

    /**
     * Which tiles should be there, and how far each has got. Floor should be if the player sees it, or has seen it
     * and is still near, and so should land over the cut drawn as rock; other rock, if any floor beside it should. All the tiles are drawn each frame as if they
     * stood: those that do not are cut out of the finished picture (see {@link #cutUp}), so a tile on its way is
     * that tile as it will be, with its light and its grass and the shade on it, and nothing changes as it lands.
     */
    private void settle() {
        cutOuts = onTheirWay = 0;
        lowest = cut;
        flashing = false;
        ground.tick(Math.min(0.1f, Gdx.graphics.getDeltaTime()));
        // Cutting out needs the stencil, and a copy of the picture.
        boolean moves = animate && stencilBits >= 8 && !pictureBroken;
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN, x = winX + i, y = winY + j;
                wanted[at] = false;
                cutOut[at] = false;
                // Land over the cut drawn as rock counts as floor here: it is ground the player has seen, and
                // only rock beside wanted floor would stay, a ring round a sunken room with the dark beyond it.
                if (!sight.inside(x, y) || !known(x, y) && !land(x, y)) continue;
                float stay = keep <= 0f ? Float.MAX_VALUE : ground.stands(x + y * lightsOf.width) ? keep + 1f : keep;
                wanted[at] = sight.visible(x, y) || off(x, y) < stay;
            }
        }
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN, x = winX + i, y = winY + j;
                if (!sight.inside(x, y) || kind[at] == UNKNOWN) continue;
                if (open(kind[at])) lowest = Math.min(lowest, sight.tile(x, y).getMinFloorHeight());
                boolean want = wanted[at];
                for (int n = 0; n < 8 && !want && kind[at] == WALL; n++) {
                    int ni = i + NEAR_X[n], nj = j + NEAR_Y[n];
                    want = ni >= 0 && nj >= 0 && ni < SPAN && nj < SPAN && wanted[ni + nj * SPAN];
                }
                int id = x + y * lightsOf.width;
                ground.settle(id, want, off(x, y), moves);
                flashing |= ground.flash(id) > 0f;
                if (ground.still(id)) continue;
                cutOut[at] = true;
                cutOuts++;
                if (ground.where(id, rises(at))) onTheirWay++;
            }
        }
    }

    /** Whether a tile comes up out of the dark, not down from over the cut: rock does, and land that goes up past the cut. */
    private boolean rises(int at) {
        return kind[at] == WALL || floor[at] > cut;
    }

    /** How many tiles the tile at x, y is from the player. */
    private float off(int x, int y) {
        float dx = x + 0.5f - heroX, dy = y + 0.5f - heroY;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    /** Floor that has just landed is the lighter for a moment: the wave is seen to pass, and where it has got to. */
    private void landings() {
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN, x = winX + i, y = winY + j;
                if (!open(kind[at]) || cutOut[at] || !sight.inside(x, y)) continue;
                float g = ground.flash(x + y * lightsOf.width) * (kind[at] == SEEN ? LANDING : LANDING * 0.5f);
                if (g <= 0.004f) continue;
                Tile t = sight.tile(x, y);
                if (t.floorHeight > cut || (t.data != null && t.data.darkenFloor)) continue;
                float lift = 0.014f + level(t, x + 0.5f, y + 0.5f) - t.getFloorHeight(x + 0.5f, y + 0.5f);
                quads.free(white, x, on(t, x, y, x, y) + lift, y, x + 1, on(t, x + 1, y, x, y) + lift, y,
                        x + 1, on(t, x + 1, y + 1, x, y) + lift, y + 1, x, on(t, x, y + 1, x, y) + lift, y + 1, Quads.color(g, g * 0.95f, g * 0.85f, 1f));
            }
        }
    }

    private static final float LANDING = 0.55f;

    /**
     * Marks, in the stencil, every point of the picture that is part of a tile to be cut out: whatever lies in
     * the column of space over that tile, floor, wall and furniture alike, counted as in {@link #unseen}. A
     * face between two tiles is the higher one's, and goes or stays with it. The black that lies on places not
     * yet seen is marked too while tiles move: it is the dark they fall into, not a black floor they go behind.
     */
    private void markCuts(GL20 gl) {
        gl.glEnable(GL20.GL_STENCIL_TEST);
        gl.glStencilMask(0x7F);
        gl.glClearStencil(0);
        gl.glClear(GL20.GL_STENCIL_BUFFER_BIT);
        gl.glStencilFunc(GL20.GL_ALWAYS, 0, 0x7F);
        gl.glColorMask(false, false, false, false);
        gl.glDepthMask(false);
        gl.glDepthFunc(GL20.GL_GREATER);
        gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_INCR_WRAP);
        columns(false);
        quads.flush();
        gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_DECR_WRAP);
        columns(true);
        quads.flush();
        markProps(gl);
        gl.glColorMask(true, true, true, true);
        gl.glDepthFunc(GL20.GL_LEQUAL);
        gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_KEEP);
        gl.glStencilMask(0xFF);
        gl.glStencilFunc(GL20.GL_ALWAYS, 0, 0xFF);
        gl.glDisable(GL20.GL_STENCIL_TEST);
    }

    /** How far past its own edge a column goes to take in a face that is its tile's, or keeps back from one that is not. */
    private static final float FACE_OVER = 0.012f;

    private void columns(boolean near) {
        // Well under the lowest ground there is: a pillar may have its foot far under the floor round it.
        float any = Quads.color(1f, 1f, 1f, 1f), high = cam.cutHeight + 0.05f, deepest = lowest - 3f;
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN, x = winX + i, y = winY + j;
                if (!cutOut[at]) {
                    if (onTheirWay == 0 || kind[at] != UNKNOWN || top[at] == VOID) continue;
                    // Only the sheet of black itself, not what stands through it.
                    float over = top[at] + 0.01f, below = top[at] - 0.01f;
                    quads.tile(white, x, y, x + 1, y + 1, near ? over : below, any);
                    for (int n = 0; n < 4; n++) face(n, n == 0 ? y + 1 : n == 1 ? y : n == 2 ? x + 1 : x, n < 2 ? x : y, n < 2 ? x + 1 : y + 1, below, over, near);
                    continue;
                }
                float x0 = x - past(i, j, 3), x1 = x + 1 + past(i, j, 2), y0 = y - past(i, j, 1), y1 = y + 1 + past(i, j, 0);
                if (!near) quads.tile(white, x0, y0, x1, y1, deepest, any);
                // Tiles side by side that are both cut out are one solid, as with the boxes in boxes().
                for (int n = 0; n < 4; n++) {
                    int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
                    boolean alongX = n < 2;
                    float a0 = alongX ? x0 : y0, a1 = alongX ? x1 : y1, plane = n == 0 ? y1 : n == 1 ? y0 : n == 2 ? x1 : x0;
                    if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN || !cutOut[ni + nj * SPAN]) {
                        face(n, plane, a0, a1, deepest, high, near);
                        continue;
                    }
                    float b0 = alongX ? winX + ni - past(ni, nj, 3) : winY + nj - past(ni, nj, 1);
                    float b1 = alongX ? winX + ni + 1 + past(ni, nj, 2) : winY + nj + 1 + past(ni, nj, 0);
                    face(n, plane, a0, Math.min(a1, b0), deepest, high, near);
                    face(n, plane, Math.max(a0, b1), a1, deepest, high, near);
                }
            }
        }
    }

    private float past(int i, int j, int n) {
        int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
        if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN) return 0f;
        int at = i + j * SPAN, o = ni + nj * SPAN;
        if (cutOut[o]) return 0f;
        if (kind[o] == UNKNOWN) return FACE_OVER;
        float own = heightBy(at, n), other = heightBy(o, n ^ 1);
        return own > other + 0.02f ? FACE_OVER : own < other - 0.02f ? -FACE_OVER : 0f;
    }

    /** How high a tile is at its side n: floor there, and rock higher than any floor. */
    private float heightBy(int at, int n) {
        if (kind[at] == WALL) return 1000f;
        int x = winX + at % SPAN, y = winY + at / SPAN;
        Tile t = sight.tile(x, y);
        return t == null ? 1000f : level(t, x + 0.5f + SIDE_X[n] * 0.49f, y + 0.5f + SIDE_Y[n] * 0.49f);
    }

    /** The picture as it was with every tile in its place, the size it was taken at, and whether that can be done at all. */
    private Texture picture;
    private TextureRegion pictured;
    private boolean pictureBroken;

    private boolean takePicture(GL20 gl) {
        try {
            bits.clear();
            gl.glGetIntegerv(GL20.GL_VIEWPORT, bits);
            int vx = bits.get(0), vy = bits.get(1), w = bits.get(2), h = bits.get(3);
            if (w < 16 || h < 16) return false;
            if (picture == null || picture.getWidth() != w || picture.getHeight() != h) {
                if (picture != null) picture.dispose();
                // Without alpha: what the game leaves in the screen's own means nothing.
                Pixmap blank = new Pixmap(w, h, Pixmap.Format.RGB888);
                picture = new Texture(blank);
                blank.dispose();
                picture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
                pictured = new TextureRegion(picture);
            }
            gl.glActiveTexture(GL20.GL_TEXTURE0);
            picture.bind();
            gl.glCopyTexSubImage2D(GL20.GL_TEXTURE_2D, 0, 0, 0, vx, vy, w, h);
            return true;
        } catch (RuntimeException unable) {
            pictureBroken = true;
            System.out.println("[Delver Diorama] tiles do not move: " + unable);
            return false;
        }
    }

    /**
     * Cuts the marked tiles out of the picture, down to the dark far under the world, and puts those that are on
     * their way back in where they are now: each is its own piece of the picture as it was, moved.
     */
    private void cutUp(GL20 gl) {
        boolean taken = takePicture(gl);
        float black = Quads.color(0f, 0f, 0f, 1f);
        gl.glDisable(GL20.GL_BLEND);
        gl.glEnable(GL20.GL_STENCIL_TEST);
        gl.glStencilFunc(GL20.GL_NOTEQUAL, 0, 0x7F);
        gl.glDepthFunc(GL20.GL_ALWAYS);
        gl.glDepthMask(true);
        quads.begin(cam.world);
        quads.tile(white, winX - 40, winY - 40, winX + SPAN + 40, winY + SPAN + 40, cam.fh - 24f, black);
        quads.flush();
        gl.glDepthFunc(GL20.GL_LEQUAL);
        if (taken) uncovered();
        quads.flush();
        gl.glStencilFunc(GL20.GL_ALWAYS, 0, 0xFF);
        gl.glDisable(GL20.GL_STENCIL_TEST);
        gl.glDepthFunc(GL20.GL_LEQUAL);
        if (taken) {
            // What falls away, what comes up, and the broken edge of what stands.
            pieces(false);
            quads.flush();
            moveProps(false);
            // What comes down from over the cut, over everything, the farthest first.
            gl.glEnable(GL20.GL_BLEND);
            gl.glDisable(GL20.GL_DEPTH_TEST);
            gl.glDepthMask(false);
            quads.begin(cam.plain);
            if (onTheirWay > 0) pieces(true);
            quads.flush();
            moveProps(true);
            gl.glEnable(GL20.GL_DEPTH_TEST);
        }
        gl.glEnable(GL20.GL_BLEND);
        gl.glDepthMask(false);
        quads.end();
    }

    /**
     * Floor that stands, where what is cut out was hiding it: the picture has nothing of that. It is drawn in its
     * own look; and behind a step, where only a strip was hidden, over that with the floor beside the strip, turned
     * over like a page, so that stone and light go on to the edge.
     */
    private void uncovered() {
        ground.lift = ground.tiltX = ground.tiltY = 0f;
        pieceAlpha = pieceTone = 1f;
        for (int pass = 0; pass < 2; pass++) {
            for (int j = 1; j < SPAN - 1; j++) {
                for (int i = 1; i < SPAN - 1; i++) {
                    int at = i + j * SPAN, x = winX + i, y = winY + j;
                    if (!open(kind[at]) || cutOut[at] || floor[at] > cut) continue;
                    Tile t = sight.tile(x, y);
                    if (t.data != null && t.data.darkenFloor) continue;
                    if (pass == 0) {
                        // What can hide it stands no more than two tiles nearer the camera.
                        boolean hid = false;
                        for (int b = 0; b <= 2 && !hid; b++) {
                            for (int a = 0; a <= 2 && !hid; a++) {
                                int oi = i - Math.round(Math.signum(cam.upX)) * a, oj = j - Math.round(Math.signum(cam.upY)) * b;
                                hid = oi >= 0 && oj >= 0 && oi < SPAN && oj < SPAN && cutOut[oi + oj * SPAN];
                            }
                        }
                        TextureRegion look = hid ? region(t.floorTexAtlas, t.floorTex) : null;
                        if (look == null) continue;
                        shade(lightsOf, x, y, x, y, t.floorHeight, kind[at] == SEEN);
                        float c = kind[at] == SEEN ? 0.9f : 0.4f;
                        quads.free(look, x, on(t, x, y, x, y), y, x + 1, on(t, x + 1, y, x, y), y, x + 1, on(t, x + 1, y + 1, x, y), y + 1,
                                x, on(t, x, y + 1, x, y), y + 1, Quads.color(shadeR * c, shadeG * c, shadeB * c, 1f));
                        continue;
                    }
                    for (int n = 0; n < 4; n++) {
                        float toward = -(SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY);
                        int o = at + SIDE_X[n] + SIDE_Y[n] * SPAN;
                        if (toward < 0.1f || !cutOut[o] || !open(kind[o]) && !laid[o]) continue;
                        float ex = x + 0.5f + SIDE_X[n] * 0.49f, ey = y + 0.5f + SIDE_Y[n] * 0.49f;
                        float step = (laid[o] ? top[o] : level(sight.tile(x + SIDE_X[n], y + SIDE_Y[n]), ex + SIDE_X[n] * 0.02f, ey + SIDE_Y[n] * 0.02f)) - level(t, ex, ey);
                        float w = step * cam.cos / Math.max(0.2f, cam.sin) * toward + 0.03f;
                        if (step < 0.02f || w > 0.48f) continue;
                        float ax = n == 0 || n == 3 ? x : x + 1, ay = n == 0 || n == 2 ? y + 1 : y;
                        float bx = n == 0 || n == 2 ? x + 1 : x, by = n == 0 || n == 3 ? y + 1 : y;
                        float ix = -SIDE_X[n] * w, iy = -SIDE_Y[n] * w;
                        spot(0, ax + ix * 2f, on(t, ax + ix * 2f, ay + iy * 2f, x, y), ay + iy * 2f);
                        spot(1, bx + ix * 2f, on(t, bx + ix * 2f, by + iy * 2f, x, y), by + iy * 2f);
                        spot(2, bx + ix, on(t, bx + ix, by + iy, x, y), by + iy);
                        spot(3, ax + ix, on(t, ax + ix, ay + iy, x, y), ay + iy);
                        place(0, ax, on(t, ax, ay, x, y), ay);
                        place(1, bx, on(t, bx, by, x, y), by);
                        put(1f, 1f);
                    }
                }
            }
            quads.flush();
        }
    }

    private void pieces(boolean above) {
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN, x = winX + i, y = winY + j;
                if (kind[at] == UNKNOWN || !sight.inside(x, y)) continue;
                int id = x + y * lightsOf.width;
                boolean rock = kind[at] == WALL, rises = rises(at);
                if (!cutOut[at]) {
                    if (above) continue;
                    ground.lift = ground.tiltX = ground.tiltY = 0f;
                    ground.tone = 1f;
                } else if (ground.above(id, rises) != above || !ground.where(id, rises)) {
                    continue;
                }
                pieceX = x + 0.5f;
                pieceY = y + 0.5f;
                pieceAlpha = above ? ground.tone : 1f;
                pieceTone = above ? 1f : ground.tone;
                piece(i, j, at, x, y, rock);
            }
        }
    }

    private final Props props = new Props();
    private final Crowns crowns = new Crowns();
    private final Array<Entity> trees = new Array<Entity>();
    private float[] treeFar = new float[16];
    /** The things in the window this frame that need drawing once more, and the window tile whose ground each goes with (-1: one not yet seen). */
    private final Array<Entity> things = new Array<Entity>();
    private final com.badlogic.gdx.utils.IntArray grounds = new com.badlogic.gdx.utils.IntArray();
    private final com.badlogic.gdx.math.Matrix4 moved = new com.badlogic.gdx.math.Matrix4();

    /**
     * Puts right the marks on things that stand partly over ground that is cut out and partly over ground that is
     * not: each goes or stays whole, with the ground it stands on.
     */
    private void markProps(GL20 gl) {
        things.clear();
        grounds.clear();
        if (!props.ready()) return;
        gather(lightsOf.entities);
        gather(lightsOf.non_collidable_entities);
        gather(lightsOf.static_entities);
        if (things.size == 0) return;
        gl.glDepthFunc(GL20.GL_LEQUAL);
        // The same shapes in the same places, worked out another way: near enough is the same.
        gl.glEnable(GL20.GL_POLYGON_OFFSET_FILL);
        gl.glPolygonOffset(-1f, -4f);
        gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_REPLACE);
        props.begin(cam.world, cam.plain, white.getTexture(), cam.cutHeight);
        for (int pass = 0; pass < 2; pass++) {
            // What goes first, so that what stands before it is whole.
            gl.glStencilFunc(GL20.GL_ALWAYS, 1 - pass, 0x7F);
            for (int i = 0; i < things.size; i++) {
                int at = grounds.get(i);
                if ((at < 0 || cutOut[at]) == (pass == 0)) prop(things.get(i));
            }
        }
        props.end();
        gl.glDisable(GL20.GL_POLYGON_OFFSET_FILL);
    }

    /** The things that stand on ground that is on its way, with it. */
    private void moveProps(boolean above) {
        boolean begun = false;
        for (int i = 0; i < things.size; i++) {
            int at = grounds.get(i);
            if (at < 0 || !cutOut[at]) continue;
            int x = winX + at % SPAN, y = winY + at / SPAN, id = x + y * lightsOf.width;
            if (ground.above(id, rises(at)) != above || !ground.where(id, rises(at))) continue;
            if (!begun) props.begin(above ? cam.plain : cam.world, cam.plain, picture, cam.cutHeight);
            begun = true;
            // As place() has it: up or down, and leaning about the middle of the tile.
            moved.idt();
            moved.val[com.badlogic.gdx.math.Matrix4.M10] = ground.tiltX;
            moved.val[com.badlogic.gdx.math.Matrix4.M12] = ground.tiltY;
            moved.val[com.badlogic.gdx.math.Matrix4.M13] = ground.lift - (x + 0.5f) * ground.tiltX - (y + 0.5f) * ground.tiltY;
            props.move(moved, above ? 1f : ground.tone, above ? ground.tone : 1f);
            // What is under the ground is not in the picture: a pillar may go down far under its floor.
            Entity e = things.get(i);
            Tile t = sight.tile(x, y);
            props.from(open(kind[at]) && floor[at] <= cut && e.drawable instanceof DrawableMesh ? on(t, e.x, e.y, x, y) - 0.02f : -1000f);
            prop(e);
        }
        if (begun) props.end();
    }

    private void prop(Entity e) {
        if (e.drawable instanceof DrawableMesh) {
            props.solid(e, white.getTexture());
        } else if (sprite(e)) {
            props.flat(spriteLook, spriteX, spriteMiddle, spriteY, cam.rightX * spriteHalf, cam.rightY * spriteHalf,
                    cam.leanBack * cam.upX * spriteHalf, cam.leanUp * spriteHalf, cam.leanBack * cam.upY * spriteHalf);
        }
    }

    private void gather(Array<Entity> list) {
        for (int i = 0; list != null && i < list.size; i++) {
            Entity e = list.get(i);
            if (e == null || !e.isActive || e.hidden || e.drawable == null || e instanceof Player) continue;
            if (veil != null && !veil.shows(e)) continue;
            if (Math.abs(e.x - heroX) > REACH - 1 || Math.abs(e.y - heroY) > REACH - 1) continue;
            float x0, x1, y0, y1, foot;
            if (e.drawable instanceof DrawableMesh) {
                DrawableMesh d = (DrawableMesh) e.drawable;
                if (d.loadedMesh == null || d.bbox == null) continue;
                float wide = Math.max(Math.max(Math.abs(d.bbox.min.x), Math.abs(d.bbox.max.x)), Math.max(Math.abs(d.bbox.min.z), Math.abs(d.bbox.max.z))) * d.scale;
                x0 = e.x - wide;
                x1 = e.x + wide;
                y0 = e.y - wide;
                y1 = e.y + wide;
                foot = e.collision == null ? 0f : Math.min(0.3f, Math.min(e.collision.x, e.collision.y)) - 0.02f;
            } else {
                // What lies flat on a wall or a floor is part of it.
                if (e instanceof DirectionalEntity || !sprite(e)) continue;
                float wx = Math.abs(cam.rightX * spriteHalf), wy = Math.abs(cam.rightY * spriteHalf);
                float bx = Math.abs(cam.leanBack * cam.upX * spriteHalf), by = Math.abs(cam.leanBack * cam.upY * spriteHalf);
                x0 = spriteX - wx - bx;
                x1 = spriteX + wx + bx;
                y0 = spriteY - wy - by;
                y1 = spriteY + wy + by;
                foot = 0f;
            }
            int at = groundOf(e, Math.max(0f, foot));
            if (at >= 0 && cutOut[at] && !(e.drawable instanceof DrawableMesh)) {
                // A vine or a torch against a wall that stands stays with the wall: taken out, it would leave a hole in it.
                int bi = (int) Math.floor(spriteX + cam.leanBack * cam.upX * spriteHalf) - winX, bj = (int) Math.floor(spriteY + cam.leanBack * cam.upY * spriteHalf) - winY;
                for (int k = 1; k < 4 && cutOut[at]; k++) {
                    int i2 = (k & 1) != 0 ? bi : at % SPAN, j2 = (k & 2) != 0 ? bj : at / SPAN;
                    if (i2 < 0 || j2 < 0 || i2 >= SPAN || j2 >= SPAN) continue;
                    int o = i2 + j2 * SPAN;
                    if (kind[o] == WALL && !cutOut[o] && top[o] > spriteMiddle) at = o;
                }
            }
            if (at < 0) {
                // In a place not yet seen: what of it leans or hangs out of that place is not to be seen either.
                things.add(e);
                grounds.add(at);
                continue;
            }
            if (e.drawable instanceof DrawableMesh && x1 - x0 > 1.2f) {
                // An arch or a beam, held up by what is on either side of it, is part of the walls.
                DrawableMesh d = (DrawableMesh) e.drawable;
                int x = winX + at % SPAN, y = winY + at / SPAN;
                float under = open(kind[at]) ? on(sight.tile(x, y), e.x, e.y, x, y) : Float.isNaN(this.foot[at]) ? top[at] : Math.min(top[at], this.foot[at]);
                if (e.z - 0.5f + d.bbox.min.y * d.scale > under + 0.1f) continue;
            }
            boolean needed = false;
            if (cutOut[at]) needed = ground.where(winX + at % SPAN + (winY + at / SPAN) * lightsOf.width, rises(at));
            for (int y = (int) Math.floor(y0); y <= y1 && !needed; y++) {
                for (int x = (int) Math.floor(x0); x <= x1 && !needed; x++) {
                    int wi = x - winX, wj = y - winY;
                    needed = wi >= 0 && wj >= 0 && wi < SPAN && wj < SPAN && cutOut[wi + wj * SPAN] != cutOut[at];
                }
            }
            if (!needed) continue;
            things.add(e);
            grounds.add(at);
        }
    }

    /**
     * The window tile whose ground a thing goes with, -1 if the player has seen none of it. Of the tiles under its foot one that
     * stands counts before one on its way and that before one that is gone, then floor before rock, and then the
     * one under its middle.
     */
    private int groundOf(Entity e, float foot) {
        int best = -1, most = 0;
        for (int y = (int) Math.floor(e.y - foot); y <= (int) Math.floor(e.y + foot); y++) {
            for (int x = (int) Math.floor(e.x - foot); x <= (int) Math.floor(e.x + foot); x++) {
                int i = x - winX, j = y - winY;
                if (i < 0 || j < 0 || i >= SPAN || j >= SPAN || !sight.inside(x, y)) continue;
                int at = i + j * SPAN;
                if (kind[at] == UNKNOWN) continue;
                int worth = 1 + (!cutOut[at] ? 16 : ground.where(x + y * lightsOf.width, rises(at)) ? 8 : 0) + (open(kind[at]) ? 4 : 0)
                        + (x == (int) Math.floor(e.x) && y == (int) Math.floor(e.y) ? 1 : 0);
                if (worth <= most) continue;
                most = worth;
                best = at;
            }
        }
        return best;
    }

    private float pieceX, pieceY, pieceAlpha, pieceTone;
    private final float[] spots = new float[12], pins = new float[8];
    private final com.badlogic.gdx.math.Vector3 pin = new com.badlogic.gdx.math.Vector3();

    /** One tile where it is now; of one that stands, only the edges that another has broken away from. */
    private void piece(int i, int j, int at, int x, int y, boolean rock) {
        boolean stands = !cutOut[at];
        Tile t = sight.tile(x, y);
        float nw, ne, se, sw;
        boolean flat = !rock && t.floorHeight <= cut;
        if (flat) {
            if (t.data != null && t.data.darkenFloor) return;
            float wet = level(t, x + 0.5f, y + 0.5f) - t.getFloorHeight(x + 0.5f, y + 0.5f);
            nw = on(t, x, y, x, y) + wet;
            ne = on(t, x + 1, y, x, y) + wet;
            se = on(t, x + 1, y + 1, x, y) + wet;
            sw = on(t, x, y + 1, x, y) + wet;
        } else {
            nw = ne = se = sw = rock ? top[at] : cut;
            if (nw == VOID) return;
        }
        // Sides first: those turned to the camera. Then the top, which lies over them.
        for (int n = 0; n < 4; n++) {
            if (SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY > -0.1f) continue;
            int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
            if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN) continue;
            int o = ni + nj * SPAN;
            if (stands && !cutOut[o]) continue;
            float ax = n == 0 || n == 3 ? x : x + 1, ay = n == 0 || n == 2 ? y + 1 : y;
            float bx = n == 0 || n == 2 ? x + 1 : x, by = n == 0 || n == 3 ? y + 1 : y;
            float ha = ax == x ? ay == y ? nw : sw : ay == y ? ne : se, hb = bx == x ? by == y ? nw : sw : by == y ? ne : se;
            // How far down the picture has this side: to the ground at its foot.
            float la = ha, lb = hb;
            Tile beside = sight.tile(x + SIDE_X[n], y + SIDE_Y[n]);
            if (open(kind[o])) {
                la = Math.min(ha, level(beside, ax + SIDE_X[n] * 0.02f, ay + SIDE_Y[n] * 0.02f));
                lb = Math.min(hb, level(beside, bx + SIDE_X[n] * 0.02f, by + SIDE_Y[n] * 0.02f));
            } else if (rock) {
                la = lb = drop(ni, nj, n, kind[at], ha, foot[at], under[at]);
            }
            boolean shown = Math.max(ha - la, hb - lb) > 0.04f;
            if (shown && !stands) {
                spot(0, ax, ha, ay);
                spot(1, bx, hb, by);
                spot(2, bx, lb, by);
                spot(3, ax, la, ay);
                put(pieceTone, pieceTone);
            }
            // Where there is nothing of it in the picture it is broken stone: its top's own edge, carried on down, into the dark.
            if (shown) {
                if (stands) continue;
                ha = la;
                hb = lb;
            }
            float thick = rock && !shown && !Float.isNaN(foot[at]) ? Math.max(THICK, ha - foot[at] + THICK) : THICK;
            float ix = -SIDE_X[n] * 0.3f, iy = -SIDE_Y[n] * 0.3f;
            spot(0, ax, ha, ay);
            spot(1, bx, hb, by);
            spot(2, bx + ix, hb, by + iy);
            spot(3, ax + ix, ha, ay + iy);
            place(2, bx, hb - thick, by);
            place(3, ax, ha - thick, ay);
            float c = pieceTone * (0.5f + SIDE_LIGHT[n] * 0.4f);
            put(c, 0f);
        }
        if (stands || !flat && (!rock || bare[at])) return;
        spot(0, x, nw, y);
        spot(1, x + 1, ne, y);
        spot(2, x + 1, se, y + 1);
        spot(3, x, sw, y + 1);
        put(pieceTone, pieceTone);
    }

    /** How thick the ground is where it has broken. */
    private static final float THICK = 0.42f;

    /** A corner of a piece: where it is in the picture, and where that has got to. */
    private void spot(int k, float x, float h, float y) {
        pin.set(x, h, y).prj(cam.plain);
        pins[k * 2] = pin.x * 0.5f + 0.5f;
        pins[k * 2 + 1] = pin.y * 0.5f + 0.5f;
        place(k, x, h, y);
    }

    private void place(int k, float x, float h, float y) {
        spots[k * 3] = x;
        spots[k * 3 + 1] = h + ground.lift + (x - pieceX) * ground.tiltX + (y - pieceY) * ground.tiltY;
        spots[k * 3 + 2] = y;
    }

    private void put(float upper, float lower) {
        // Nothing is known of what was off the screen.
        for (int k = 0; k < 8; k++) if (pins[k] < -0.01f || pins[k] > 1.01f) return;
        float[] s = spots;
        quads.graded(pictured, s[0], s[1], s[2], s[3], s[4], s[5], s[6], s[7], s[8], s[9], s[10], s[11],
                Quads.color(upper, upper, upper, pieceAlpha), Quads.color(lower, lower, lower, pieceAlpha));
        quads.pins(pins);
    }

    /** Which rock is of the place the player is in: see {@link #hereAt}. */
    private void places() {
        float step = Math.min(0.1f, Gdx.graphics.getDeltaTime()) / HERE_TIME;
        boolean kept = hereAt.length == lightsOf.width * lightsOf.height;
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN;
                here[at] = 0f;
                if (kind[at] != WALL) continue;
                int x = winX + i, y = winY + j;
                boolean by = (hide & 16384) != 0, once = false;
                for (int n = 0; n < 8 && !by; n++) {
                    int ni = i + NEAR_X[n], nj = j + NEAR_Y[n];
                    if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN) continue;
                    by = kind[ni + nj * SPAN] == SEEN;
                    once |= kind[ni + nj * SPAN] == MEMORY;
                }
                // Land over the cut that the player sees or has seen is known ground, drawn as rock: all of it
                // has its colour, and the rock round it as round any place, not only the rim along the floor.
                for (int n = -1; n < 8 && !by; n++) {
                    int nx = n < 0 ? x : x + NEAR_X[n], ny = n < 0 ? y : y + NEAR_Y[n];
                    if (!land(nx, ny)) continue;
                    by = sight.visible(nx, ny);
                    once |= sight.remembered(nx, ny);
                }
                // The rock of a place the player has been in and cannot see now is dim, as that place is; black
                // it would stand before the place as slabs of nothing, and hide it.
                float want = by ? 1f : once && (hide & 524288) == 0 ? REMEMBERED : 0f;
                if (!kept || !sight.inside(x, y)) {
                    here[at] = want;
                    continue;
                }
                int id = x + y * lightsOf.width;
                float v = fresh || (hide & 16384) != 0 ? want : hereAt[id];
                v = want > v ? Math.min(want, v + step) : Math.max(want, v - step);
                hereAt[id] = v;
                here[at] = v * v * (3f - 2f * v);
            }
        }
    }

    private boolean known(int x, int y) {
        return !sight.solid(x, y) && (sight.visible(x, y) || sight.remembered(x, y)) && !apart(x, y);
    }

    /**
     * Land over the cut that the player cannot walk to from where they stand: a storey overhead, seen (as sight
     * goes here, which knows nothing of height) from the room under it. It was drawn as glass, lit, with its
     * torches burning, a second place laid over the one the player is in. It is no part of where they are, and
     * is drawn as what it is to them down there: rock overhead, cut through. The gallery the room's own stairs
     * lead up to is still glass.
     */
    private boolean apart(int x, int y) {
        if (!Veil.upper || sight.solid(x, y) || sight.near(x, y)) return false;
        Tile t = sight.tile(x, y);
        return t != null && t.getMinFloorHeight() > cut && (sight.visible(x, y) || sight.remembered(x, y));
    }

    /**
     * A known place that lies under rock, as the picture is cut: its ceiling is so far under the cut that what
     * the cut goes through over it is thick rock, the floor of another storey. The game draws no ceilings from
     * above, so without its roof such a place shows as a hole with loose walls standing round it.
     */
    private boolean sealed(int x, int y) {
        if (sight.solid(x, y) || (x == heroTileX && y == heroTileY)) return false;
        Tile t = sight.tile(x, y);
        if (t == null || cut - t.ceilHeight <= UNDER) return false;
        // One not yet seen, too, if it lies beside a place that is known: its rock stands there to be seen.
        return known(x, y) || sight.wallKnown(x, y);
    }

    /** For the dev tools: what the tile at x, y was drawn as in the last frame. */
    String told(int x, int y) {
        int i = x - winX, j = y - winY;
        if (i < 0 || j < 0 || i >= SPAN || j >= SPAN) return "null";
        int at = i + j * SPAN;
        return "{\"x\":" + x + ",\"y\":" + y + ",\"kind\":" + kind[at] + ",\"top\":" + (top[at] == VOID ? "\"void\"" : String.valueOf(top[at]))
                + ",\"roof\":\"" + roof[at] + "\",\"under\":\"" + under[at] + "\",\"foot\":\"" + foot[at] + "\",\"blind\":" + blind[at]
                + ",\"sealed\":" + sealed(x, y) + ",\"known\":" + known(x, y) + ",\"here\":" + here[at] + ",\"land\":" + land(x, y)
                + ",\"topLook\":\"" + topLookTold(x, y) + "\",\"wallLook\":" + (lightsOf != null && wallLook(lightsOf, x, y) != null) + "}";
    }

    /** For the dev tools: what the top of the rock at x, y was last found to wear. */
    private String topLookTold(int x, int y) {
        if (!sight.inside(x, y) || topLooks.length != lightsOf.width * lightsOf.height) return "";
        int id = x + y * lightsOf.width;
        TextureRegion look = topLooks[id];
        if (look == null) return "none";
        if (look != white) return "look " + look.getRegionX() / Math.max(1, look.getRegionWidth()) + "," + look.getRegionY() / Math.max(1, look.getRegionHeight());
        return topFlat[id] == null ? "grey" : "plain";
    }

    /**
     * An open place the player has not seen, under the cut. The game has drawn the walls round it all the
     * same, and the wall between it and the room the player is in is a wall of that room: its face into
     * the dark is shown, not blacked out with what is in there.
     */
    private boolean dim(int x, int y) {
        if ((hide & 2097152) != 0 || sight.solid(x, y) || known(x, y) || sealed(x, y)) return false;
        Tile t = sight.tile(x, y);
        return t != null && t.getMinFloorHeight() <= cut;
    }

    /** Rock that is shown as rock, not black: see {@link #hereAt}. */
    private boolean shown(int at) {
        return kind[at] == WALL && here[at] > 0f && (hide & 2097152) == 0;
    }

    /** A known place that is shown as what it is: floor. */
    private boolean room(int x, int y) {
        return known(x, y) && !sealed(x, y);
    }

    /** Works out what the tile at x, y is drawn as, and how high its top is. */
    private void measure(int x, int y, int at, float base) {
        boolean solid = sight.solid(x, y);
        roof[at] = Float.NaN;
        foot[at] = Float.NaN;
        under[at] = Float.NaN;
        laid[at] = false;
        boolean roofed = !solid && sealed(x, y);
        blind[at] = roofed && !known(x, y);
        bare[at] = false;
        if (!solid && !roofed && known(x, y)) {
            Tile t = sight.tile(x, y);
            boolean inSight = sight.visible(x, y);
            kind[at] = inSight ? SEEN : MEMORY;
            floor[at] = t.floorHeight;
            top[at] = inSight ? t.floorHeight : Math.min(cut, t.floorHeight + 1.15f);
            return;
        }
        Tile own = solid ? null : sight.tile(x, y);
        // Land not yet seen that lies higher than the world is cut off at is rock, as far as the picture goes:
        // all there is of it under the cut is its cliff, which is some known room's wall.
        boolean rock = roofed || solid || (own != null && own.getMinFloorHeight() > cut);
        kind[at] = roofed || (rock && sight.wallKnown(x, y)) ? WALL : UNKNOWN;
        if (roofed) under[at] = own.ceilHeight;
        if (own != null && !rock) {
            // A place not yet seen lies dark and flat at its own floor, so it hides nothing the player has seen
            // beyond it. Only a tile cut corner to corner, with a wall inside it, is dark to its ceiling.
            float high = Math.min(roomTop(x, y, own), cut);
            if (cornerCut(own)) {
                top[at] = high;
                return;
            }
            float f = own.getMaxFloorHeight() + (own.data != null && own.data.isWater ? 0.55f : 0.02f);
            top[at] = Math.min(high, f);
            roof[at] = high;
            return;
        }
        if (kind[at] == WALL) {
            float lowest = Float.MAX_VALUE;
            for (int n = 0; n < 8; n++) {
                int nx = x + NEAR_X[n], ny = y + NEAR_Y[n];
                if (room(nx, ny)) lowest = Math.min(lowest, sight.tile(nx, ny).floorHeight);
            }
            if (lowest != Float.MAX_VALUE) foot[at] = lowest;
        }
        // Known floor right behind it, as the camera looks: cut down to a stub over that floor.
        float behind = -Float.MAX_VALUE;
        for (int n = 0; n < 4; n++) {
            if (SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY < 0.3f) continue;
            if (room(x + SIDE_X[n], y + SIDE_Y[n])) behind = Math.max(behind, sight.tile(x + SIDE_X[n], y + SIDE_Y[n]).floorHeight);
        }
        // Not rock with known floor before it as well, a pillar or a wall between two rooms: the game has drawn
        // that rock's faces towards the camera, as high as the rooms they look into, and laid flat it would be
        // a box of walls with no lid. It stands, a block, and its top is where those faces end.
        // A place not yet seen before it counts only for rock that is some known room's wall: other rock
        // has no stone to show, and would stand there a black block.
        boolean faced = false, wall = kind[at] == WALL;
        for (int n = 0; n < 4 && !faced && !roofed && (hide & 131072) == 0; n++) {
            faced = SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY < -0.3f
                    && (room(x + SIDE_X[n], y + SIDE_Y[n]) || (wall && dim(x + SIDE_X[n], y + SIDE_Y[n])));
        }
        laid[at] = behind != -Float.MAX_VALUE && !faced && !roofed;
        if (behind != -Float.MAX_VALUE && !faced) {
            top[at] = Math.min(cut, roofed ? Math.max(behind + 0.02f, own.floorHeight + 0.03f) : behind + (wall ? Math.max(0.02f, stub) : 0.02f));
            // The roof of a known place, laid flat under that place's own ceiling: the floor behind is the same
            // low ground the place is on (a pit, and this a hollow in its near side or an arch of rock across
            // it). The roof is then no rock at all but a lid on the place's floor, a grey tile in the pit for
            // whoever looks down on it or in under the rock before it. It is left off, and the floor shows.
            bare[at] = roofed && !blind[at] && top[at] < own.ceilHeight && (hide & 512) == 0;
            return;
        }
        float h = -Float.MAX_VALUE;
        boolean beside = false, deep = roofed;
        for (int n = 0; n < 4 && !deep; n++) deep = sealed(x + SIDE_X[n], y + SIDE_Y[n]);
        // That storey overhead, and the rock in and round it, is rock up to the cut as well.
        deep = deep || (own != null && apart(x, y));
        for (int n = 0; n < 8 && !deep; n++) deep = apart(x + NEAR_X[n], y + NEAR_Y[n]);
        // The corner where two such stubs meet has known floor behind it only corner to corner, and the game has
        // drawn no face of it: it is cut down with them, or it would stand before whoever is in that corner.
        if (stub > 0.05f && !deep && !faced) {
            boolean alone = true;
            for (int n = 0; n < 4 && alone; n++) alone = !room(x + SIDE_X[n], y + SIDE_Y[n]);
            for (int n = 4; n < 8 && alone; n++) {
                int nx = x + NEAR_X[n], ny = y + NEAR_Y[n];
                if (NEAR_X[n] * cam.upX + NEAR_Y[n] * cam.upY < 1f || !room(nx, ny)) continue;
                laid[at] = true;
                top[at] = Math.min(cut, sight.tile(nx, ny).floorHeight + (wall ? stub : 0.02f));
                return;
            }
        }
        for (int n = 0; n < 8; n++) {
            if (n == 4 && beside) break;
            int nx = x + NEAR_X[n], ny = y + NEAR_Y[n];
            if (!room(nx, ny) && !(faced && wall && n < 4 && dim(nx, ny))) continue;
            // Of rock with floor before it and behind, only the faces before it count: the others nobody sees.
            if (faced && n < 4 && SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY > -0.3f) continue;
            h = Math.max(h, n < 4 ? faceTop(x, y, n, sight.tile(nx, ny), false) : cornerTop(x, y, n, sight.tile(nx, ny)));
            beside = true;
        }
        // The roof of a lower storey, and the rock beside it, go up to where the world is cut off. Other rock
        // stands as high as the room beside it, or as high as the world is drawn at all.
        if (deep) top[at] = cut;
        else if (beside) top[at] = Math.min(h, cut);
        // Rock with nothing known beside it is not drawn: there is nothing in it, and a block of it would only
        // hide what the player has seen beyond.
        else top[at] = kind[at] == UNKNOWN ? VOID : base;
    }

    /**
     * Paints out what the game has drawn inside places the player has not seen yet. Their walls, pillars and
     * furniture are built into the level's own shape, so none of it can be told not to draw; and the dark that
     * lies on those places is flat, so that it hides nothing seen beyond it, and all of that would stand up out
     * of it. So each such place is taken as a box from its floor to its ceiling, and whatever of the game's
     * picture lies inside a box goes black: counted in the stencil, one up for each far face of a box behind a
     * point of the picture and one down for each near face behind it, which leaves the points inside. (Counting
     * what is behind, not what is in front, is what lets the cut slice the boxes open without harm.)
     */
    private void unseen(GL20 gl) {
        if (stencilBits < 8) return;
        gl.glEnable(GL20.GL_STENCIL_TEST);
        gl.glStencilMask(0x7F);
        gl.glClearStencil(0);
        gl.glClear(GL20.GL_STENCIL_BUFFER_BIT);
        gl.glStencilFunc(GL20.GL_ALWAYS, 0, 0x7F);
        gl.glColorMask(false, false, false, false);
        gl.glDepthMask(false);
        gl.glDepthFunc(GL20.GL_GREATER);
        gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_INCR_WRAP);
        boxExtents();
        int boxes = boxes(false);
        quads.flush();
        if (boxes > 0) {
            gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_DECR_WRAP);
            boxes(true);
            quads.flush();
            gl.glColorMask(true, true, true, true);
            gl.glDisable(GL20.GL_DEPTH_TEST);
            gl.glStencilFunc(GL20.GL_NOTEQUAL, 0, 0x7F);
            gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_KEEP);
            quads.tile(white, winX - 40, winY - 40, winX + SPAN + 40, winY + SPAN + 40, cam.fh - 24f, Quads.color(0f, 0f, 0f, 1f));
            quads.flush();
            gl.glEnable(GL20.GL_DEPTH_TEST);
        }
        gl.glColorMask(true, true, true, true);
        gl.glDepthFunc(GL20.GL_LEQUAL);
        gl.glDepthMask(true);
        gl.glStencilMask(0xFF);
        gl.glStencilFunc(GL20.GL_ALWAYS, 0, 0xFF);
        gl.glDisable(GL20.GL_STENCIL_TEST);
        darkBoxes = boxes;
    }

    /** How far a box keeps back from a place the player knows, and how far it goes into a known wall. */
    private static final float BOX_BACK = 0.35f, BOX_INTO = 0.14f;
    /** How far a box keeps back from a wall that is shown: clear of the wall's face, which is shown with it. */
    private static final float BOX_OFF = 0.03f;

    /**
     * How low the box of each tile of the window goes; not a number where it has none. A place not yet seen has
     * one, from its floor (or the lowest floor beside it: things lie against the foot of a ledge) to over the
     * cut. So has rock that nothing is known of, where it lies beside such a place: a doorway's arch or a heap of
     * earth reaches into it.
     */
    private void boxExtents() {
        for (int at = 0; at < SPAN * SPAN; at++) {
            boxFloor[at] = Float.NaN;
            if (Float.isNaN(roof[at])) continue;
            Tile t = sight.tile(winX + at % SPAN, winY + at / SPAN);
            if (t != null) boxFloor[at] = t.getMinFloorHeight() - 0.1f;
        }
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN;
                boolean own = !Float.isNaN(boxFloor[at]);
                float low = own ? boxFloor[at] : Float.MAX_VALUE;
                if (own || kind[at] == UNKNOWN) {
                    for (int n = 0; n < 8; n++) {
                        int ni = i + NEAR_X[n], nj = j + NEAR_Y[n];
                        if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN) continue;
                        int o = ni + nj * SPAN;
                        if (!Float.isNaN(boxFloor[o])) low = Math.min(low, boxFloor[o]);
                    }
                }
                boxLow[at] = low == Float.MAX_VALUE ? Float.NaN : low;
            }
        }
    }

    /** How far the box of the tile at i, j keeps back from that tile's side n: it does from a place the player knows. */
    private float boxBack(int i, int j, int n) {
        int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
        if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN) return 0f;
        int o = ni + nj * SPAN;
        // The box of rock nothing is known of keeps clear of a shown wall as well: that wall's side is shown.
        if (Float.isNaN(boxFloor[i + j * SPAN])) return shown(o) ? BOX_OFF : 0f;
        if (Float.isNaN(boxLow[o]) && open(kind[o])) return BOX_BACK;
        return shown(o) ? BOX_OFF : 0f;
    }

    /**
     * The faces of the boxes that are turned to the camera, or those turned from it. Boxes side by side are one
     * solid: of the side between two, only what stands clear of the other box is a face. (Two faces in one place
     * would be counted now one way and now the other, where the game has a wall in that same place.)
     */
    private int boxes(boolean near) {
        float any = Quads.color(1f, 1f, 1f, 1f);
        // Their tops are over the cut, where nothing is drawn: no top is needed.
        float high = cam.cutHeight + 0.05f, under = cut - 0.002f;
        int count = 0;
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN;
                if (Float.isNaN(boxLow[at])) continue;
                count++;
                int x = winX + i, y = winY + j;
                float low = boxLow[at];
                boolean own = !Float.isNaN(boxFloor[at]);
                float x0 = x + boxBack(i, j, 3), x1 = x + 1 - boxBack(i, j, 2), y0 = y + boxBack(i, j, 1), y1 = y + 1 - boxBack(i, j, 0);
                if (!near) quads.tile(white, x0, y0, x1, y1, low, any);
                for (int n = 0; n < 4; n++) {
                    int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
                    int o = ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN ? -1 : ni + nj * SPAN;
                    boolean alongX = n < 2;
                    float a0 = alongX ? x0 : y0, a1 = alongX ? x1 : y1;
                    float plane = n == 0 ? y1 : n == 1 ? y0 : n == 2 ? x1 : x0;
                    if (o >= 0 && !Float.isNaN(boxLow[o])) {
                        // Another box: what of this side is beside it, and what is under it.
                        float b0 = alongX ? winX + ni + boxBack(ni, nj, 3) : winY + nj + boxBack(ni, nj, 1);
                        float b1 = alongX ? winX + ni + 1 - boxBack(ni, nj, 2) : winY + nj + 1 - boxBack(ni, nj, 0);
                        face(n, plane, a0, Math.min(a1, b0), low, high, near);
                        face(n, plane, Math.max(a0, b1), a1, low, high, near);
                        if (low < boxLow[o] - 0.001f) face(n, plane, Math.max(a0, b0), Math.min(a1, b1), low, boxLow[o], near);
                        continue;
                    }
                    if (own && o >= 0 && kind[o] == WALL && !shown(o) && under > low + 0.01f) {
                        // A known wall that is black itself: the box goes into it a little way, under the wall's
                        // top. The wall's face on this side is there, and whatever is fixed to that face.
                        face(n, plane, a0, a1, under, high, near);
                        float out = plane + (n == 0 || n == 2 ? BOX_INTO : -BOX_INTO);
                        float p0 = Math.min(plane, out), p1 = Math.max(plane, out);
                        if (alongX) quads.tile(white, a0, p0, a1, p1, near ? under : low, any);
                        else quads.tile(white, p0, a0, p1, a1, near ? under : low, any);
                        face(n, out, a0, a1, low, under, near);
                        face(alongX ? 3 : 1, a0, p0, p1, low, under, near);
                        face(alongX ? 2 : 0, a1, p0, p1, low, under, near);
                        continue;
                    }
                    face(n, plane, a0, a1, low, high, near);
                }
            }
        }
        return count;
    }

    /** An upright face, looking the way of side n, if it is turned to the camera (or from it) as asked. */
    private void face(int n, float plane, float a0, float a1, float low, float high, boolean near) {
        if (a1 <= a0 || high <= low) return;
        boolean front = n == 0 ? cam.eyeY > plane : n == 1 ? cam.eyeY < plane : n == 2 ? cam.eyeX > plane : cam.eyeX < plane;
        if (front != near) return;
        float any = Quads.color(1f, 1f, 1f, 1f);
        if (n < 2) quads.free(white, a0, high, plane, a1, high, plane, a1, low, plane, a0, low, plane, any);
        else quads.free(white, plane, high, a0, plane, high, a1, plane, low, a1, plane, low, a0, any);
    }

    private static boolean cornerCut(Tile t) {
        if (t.tileSpaceType == null) return false;
        switch (t.tileSpaceType) {
            case OPEN_SE: case OPEN_SW: case OPEN_NE: case OPEN_NW: return true;
            default: return false;
        }
    }

    private static boolean open(byte k) {
        return k == SEEN || k == MEMORY;
    }

    private void blocks(Level level) {
        float black = Quads.color(0f, 0f, 0f, 1f);
        int walls = 0, dark = 0;
        // Far under everything, black: whatever gap is left anywhere shows that, not the sky's colour.
        quads.tile(white, winX - 40, winY - 40, winX + SPAN + 40, winY + SPAN + 40, cam.fh - 24f, black);
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN, x = winX + i, y = winY + j;
                byte k = kind[at];
                if (open(k)) {
                    Tile t = sight.tile(x, y);
                    if (t.floorHeight > cut) {
                        // Land above where the world is cut off: drawn later, as glass. Under the glass, where
                        // the cut goes through it, its ground, as on the land drawn as rock round it: without
                        // that the glass lies over the black under the world, a hole in the land.
                        if (t.data == null || !t.data.darkenFloor) landTop(x, y, k == SEEN ? 1f : REMEMBERED);
                    } else if (t.data != null && t.data.darkenFloor) {
                        // A pit with no bottom: the game draws nothing there.
                        quads.tile(white, x, y, x + 1, y + 1, t.floorHeight - 0.6f, black);
                    } else {
                        if (t.getMaxFloorHeight() > cut) slopeTop(t, x, y, k == SEEN ? 1f : REMEMBERED);
                        halfWall(level, x, y, k == SEEN);
                        beams(level, i, j, t, k == SEEN);
                    }
                    continue;
                }
                float h = top[at];
                if (h == VOID) continue;
                TextureRegion region = white;
                float topTint = black, sideTint = black;
                // Only the rock of the place the player is in has any colour: the rest is black.
                float c = k == WALL ? here[at] : 0f;
                TextureRegion over = white;
                if (k == WALL) {
                    region = c > 0f ? wallLook(level, x, y) : null;
                    if (region == null) {
                        region = white;
                    } else {
                        shadeR *= c;
                        shadeG *= c;
                        shadeB *= c;
                        over = topLook(x, y, region);
                        topTint = over != white ? top(c) : flat != null ? plain(flat, c) : cap(c);
                    }
                    walls++;
                } else {
                    dark++;
                }
                boolean low = laid[at] && k == WALL && region != white && stub > 0.05f;
                if (low && !bare[at]) fadeOut(over, i, j, h, topTint);
                else if (!bare[at]) quads.tile(over, x, y, x + 1, y + 1, h, topTint);
                for (int n = 0; n < 4; n++) {
                    float end = drop(i + SIDE_X[n], j + SIDE_Y[n], n, k, h, foot[at], under[at]);
                    if (blind[at]) curtain(i, j, n, h);
                    if (end >= h) continue;
                    TextureRegion face = region;
                    if (region != white) {
                        int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
                        if (ni >= 0 && nj >= 0 && ni < SPAN && nj < SPAN && !open(kind[ni + nj * SPAN])) {
                            // A side that looks into more rock is not a wall anybody could see: it is the cut
                            // rock again, a step lower, and wears the cut's colour, a shade darker each way.
                            face = over == white ? white : span(over, h, end);
                            sideTint = over == white ? cap(c * (0.42f + SIDE_LIGHT[n])) : top(c * (0.42f + SIDE_LIGHT[n]));
                        } else if ((hide & 131072) != 0 && k == WALL && h - end <= COPING) {
                            face = over == white ? white : crop(over, h - end);
                            sideTint = over == white ? cap(c * (0.5f + SIDE_LIGHT[n])) : top(c * (0.5f + SIDE_LIGHT[n]));
                        } else {
                            // From where the game's own face ends up to the block's top: more of that same
                            // face, in the look the game gave that side of the wall, so a side is of one stone.
                            face = span((hide & 131072) != 0 ? region : sideLook(x, y, n, region), h, end);
                            float s = SIDE_LIGHT[n];
                            // Never much darker than the block's top, which has its light whatever the
                            // room's: in an unlit corner the side would be a black patch under a lit top.
                            float least = (hide & 262144) != 0 ? 0f : topShade * c * (0.3f + s);
                            sideTint = Quads.color(Math.max(shadeR * s, least), Math.max(shadeG * s, least), Math.max(shadeB * (s + 0.03f), least * 1.06f), 1f);
                        }
                    }
                    // The dark's sides stand a hair out, over the faces the game has drawn there.
                    // A wall's side goes a hair in where the game's own face, slanting, stands partly before it.
                    side(face, x, y, n, h, end, sideTint, k != WALL ? 0.004f : slant ? -0.003f : 0f);
                    if (low) {
                        fadeDown(i, j, n, sideTint);
                        // Rock with nothing known before it goes on down, black: on a ledge, what lies far under
                        // the ledge and behind it would show in under the wall.
                        int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
                        if (ni >= 0 && nj >= 0 && ni < SPAN && nj < SPAN && !open(kind[ni + nj * SPAN]) && top[ni + nj * SPAN] == VOID && lowest - 0.5f < end) {
                            side(white, x, y, n, end, lowest - 0.5f, black);
                        }
                    }
                }
                if (laid[at] && k == WALL && region != white && (hide & 131072) == 0) flanks(level, x, y, h, c);
                // A place not yet seen: its far walls, where they are rock nobody knows, are dark too.
                float high = roof[at];
                if (k != UNKNOWN || Float.isNaN(high) || high < h + 0.05f) continue;
                for (int n = 0; n < 4; n++) {
                    if (SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY < 0.1f) continue;
                    int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
                    if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN) continue;
                    int o = ni + nj * SPAN;
                    if (kind[o] == UNKNOWN && top[o] == VOID) side(white, x, y, n, high, h, black, -0.004f);
                }
            }
        }
        drawnWalls = walls;
        drawnDark = dark;
    }

    /**
     * Rock laid flat lies level with the floor behind it; where that floor slopes, a ramp or a stair, it rises
     * over the rock along the line between them, and there is the ramp's flank to see: a face the game never
     * draws, since in the game rock stands there. Without it the picture has a hole, the black under the world.
     */
    private void flanks(Level level, int x, int y, float h, float c) {
        for (int n = 0; n < 4; n++) {
            if (SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY < 0.3f) continue;
            int nx = x + SIDE_X[n], ny = y + SIDE_Y[n];
            if (!room(nx, ny)) continue;
            Tile t = sight.tile(nx, ny);
            // The two ends of the line, in the order side() takes them.
            float ax = n == 0 || n == 3 ? x : x + 1, ay = n == 0 || n == 2 ? y + 1 : y;
            float bx = n == 0 || n == 2 ? x + 1 : x, by = n == 0 || n == 3 ? y + 1 : y;
            float ha = Math.min(cut, on(t, ax, ay, nx, ny)), hb = Math.min(cut, on(t, bx, by, nx, ny));
            if (Math.max(ha, hb) <= h + 0.03f) continue;
            TextureRegion look = region(t.wallTexAtlas, t.wallTex);
            shade(level, x, y, nx, ny, t.floorHeight, sight.visible(nx, ny));
            float s = SIDE_LIGHT[n ^ 1] * c, least = topShade * c * (0.3f + SIDE_LIGHT[n ^ 1]);
            quads.free(look == null ? white : span(look, Math.max(ha, hb), h), ax, Math.max(ha, h), ay, bx, Math.max(hb, h), by, bx, h, by, ax, h, ay,
                    look == null ? Quads.color(0f, 0f, 0f, 1f)
                            : Quads.color(Math.max(shadeR * s, least), Math.max(shadeG * s, least), Math.max(shadeB * (s + 0.03f), least * 1.06f), 1f));
            // Its top slants: each end has the stone of its own height.
            if (look != null && !Float.isNaN(down(look, h))) quads.downs(down(look, Math.max(ha, h)), down(look, Math.max(hb, h)), down(look, h), down(look, h));
        }
    }

    /** The look the game gives the side n of the rock at x, y: the tile's own for that side, or for all its sides. */
    private TextureRegion sideLook(int x, int y, int n, TextureRegion other) {
        Tile t = sight.tile(x, y);
        if (t == null || !sight.solid(x, y)) return other;
        // In the game's own words the side towards greater y is the south one, and towards greater x the west.
        Byte side = n == 0 ? t.southTex : n == 1 ? t.northTex : n == 2 ? t.westTex : t.eastTex;
        String atlas = n == 0 ? t.southTexAtlas : n == 1 ? t.northTexAtlas : n == 2 ? t.westTexAtlas : t.eastTexAtlas;
        TextureRegion look = region(atlas != null ? atlas : t.wallTexAtlas, side != null ? side : t.wallTex);
        return look == null ? other : look;
    }

    /** One upright side of the tile at x, y: n is 0 south, 1 north, 2 east, 3 west. */
    private void side(TextureRegion region, int x, int y, int n, float high, float low, float tint) {
        side(region, x, y, n, high, low, tint, 0f);
    }

    /** As above, standing out from the tile by that much (or in, if less than nothing). */
    private void side(TextureRegion region, int x, int y, int n, float high, float low, float tint, float out) {
        float s = y + 1 + out, nn = y - out, e = x + 1 + out, w = x - out;
        switch (n) {
            case 0: quads.free(region, x, high, s, x + 1, high, s, x + 1, low, s, x, low, s, tint); break;
            case 1: quads.free(region, x + 1, high, nn, x, high, nn, x, low, nn, x + 1, low, nn, tint); break;
            case 2: quads.free(region, e, high, y + 1, e, high, y, e, low, y, e, low, y + 1, tint); break;
            default: quads.free(region, w, high, y, w, high, y + 1, w, low, y + 1, w, low, y, tint); break;
        }
    }

    /**
     * How far down a block's side goes on its side n, where the tile at i, j of the window is: its own top if no
     * side is wanted.
     */
    private float drop(int i, int j, int n, byte k, float h, float foot, float bottom) {
        float low = fall(i, j, n, k, h, foot);
        if (Float.isNaN(bottom)) return low;
        // The roof of a lower place is rock only from that place's ceiling up: under that it is open. Where the
        // level is built without the rock over low ways, the game has drawn none of that side beside open floor.
        if (shape != null && shape.raised(winX + i - SIDE_X[n], winY + j - SIDE_Y[n])
                && i >= 0 && j >= 0 && i < SPAN && j < SPAN && open(kind[i + j * SPAN])) {
            slant = false;
            return Math.min(h, bottom);
        }
        return Math.min(h, Math.max(low, bottom));
    }

    /** Set by fall: the game's own face on that side slants, and the side asked about goes down behind part of it. */
    private boolean slant;

    private float fall(int i, int j, int n, byte k, float h, float foot) {
        slant = false;
        if (i < 0 || j < 0 || i >= SPAN || j >= SPAN) return h;
        int at = i + j * SPAN;
        if (!open(kind[at])) {
            // Beside rock that is not drawn, a wall goes down to the floor at its own foot and the dark not at all.
            if (top[at] == VOID) return Float.isNaN(foot) ? h : Math.min(h, foot);
            if (k == WALL && !Float.isNaN(roof[at])) {
                // A place not yet seen: the game has drawn the wall's face into it, as into any room.
                Tile t = sight.tile(winX + i, winY + j);
                return t == null ? h : Math.min(h, faceFoot(winX + i, winY + j, n ^ 1, t, true));
            }
            if (top[at] >= h - 0.01f) return h;
            // Beside a roof that lies lower: under that roof's own rock is a place the game has drawn this
            // wall's face into.
            return Float.isNaN(under[at]) ? top[at] : Math.min(h, Math.max(top[at], under[at]));
        }
        // Beside open floor the game has drawn the wall's own face, up to that floor's ceiling. The dark has no
        // face of its own, and none is drawn for it: what stands there, under a place not yet seen and over
        // floor the player knows, is the bank or the wall that floor ends at, which the game has drawn and the
        // player has seen from where they stood.
        if (k != WALL) return (hide & 262144) != 0 ? Math.min(h, floor[at]) : h;
        Tile t = sight.tile(winX + i, winY + j);
        return t == null ? h : Math.min(h, faceFoot(winX + i, winY + j, n ^ 1, t, true));
    }

    /** The heights of the level's shape at the two ends of the side n of the tile at x, y, where it is built without the rock over low ways. */
    private float endA, endB;

    /** own: whether the open tile on that line is the one at x, y itself, not the one beyond the line. */
    private boolean ends(int x, int y, int n, boolean own) {
        if (shape == null || !shape.raised(own ? x : x + SIDE_X[n], own ? y : y + SIDE_Y[n])) return false;
        endA = shape.at(x + (n == 2 ? 1 : 0), y + (n == 0 ? 1 : 0));
        endB = shape.at(x + (n == 3 ? 0 : 1), y + (n == 1 ? 0 : 1));
        return !Float.isNaN(endA) && !Float.isNaN(endB);
    }

    /**
     * How high the wall the game has drawn goes on the side n of the tile at x, y, at the higher of its two ends:
     * up to the ceiling of the open tile on that side of the line, or, where the level is built without the rock
     * over low ways, as high as the highest ceiling that meets either end of it.
     */
    private float faceTop(int x, int y, int n, Tile room, boolean own) {
        return ends(x, y, n, own) ? Math.max(endA, endB) : room.ceilHeight;
    }

    /** The same at the lower of its ends: from there up, a block has its own side to draw. */
    private float faceFoot(int x, int y, int n, Tile room, boolean own) {
        if (!ends(x, y, n, own)) return room.ceilHeight;
        slant = Math.abs(endA - endB) > 0.01f;
        return Math.min(endA, endB);
    }

    /** How high the level's shape goes at the corner the tile at x, y shares with the one aslant of it (n from 4). */
    private float cornerTop(int x, int y, int n, Tile room) {
        if (shape == null || !shape.raised(x + NEAR_X[n], y + NEAR_Y[n])) return room.ceilHeight;
        float at = shape.at(x + (NEAR_X[n] > 0 ? 1 : 0), y + (NEAR_Y[n] > 0 ? 1 : 0));
        return Float.isNaN(at) ? room.ceilHeight : at;
    }

    /** How high the walls of the open tile at x, y go at most. */
    private float roomTop(int x, int y, Tile room) {
        if (shape == null || !shape.raised(x, y)) return room.ceilHeight;
        float most = room.ceilHeight;
        for (int b = 0; b < 2; b++) {
            for (int a = 0; a < 2; a++) {
                float at = shape.at(x + a, y + b);
                if (!Float.isNaN(at)) most = Math.max(most, at);
            }
        }
        return most;
    }

    /** The look of the rock at x, y, and (in shadeR, shadeG, shadeB) the light on it; null if it has none. */
    private TextureRegion wallLook(Level level, int x, int y) {
        // In Delver a wall's faces are named by the wall's own tile, not by the floor they look onto; only rock
        // with no tile of its own takes the look of the open tile it faces.
        boolean inSight = sight.visible(x, y);
        Tile rock = sight.tile(x, y);
        // From a room, if there is one beside it: the light in a place under rock is not the light on its roof.
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < 8; i++) {
                int nx = x + NEAR_X[i], ny = y + NEAR_Y[i];
                if (pass == 0 ? !room(nx, ny) : !known(nx, ny)) continue;
                Tile face = sight.tile(nx, ny);
                TextureRegion region = rock != null ? region(rock.wallTexAtlas, rock.wallTex) : region(face.wallTexAtlas, face.wallTex);
                if (region == null) return null;
                shade(level, x, y, nx, ny, face.floorHeight, inSight);
                return region;
            }
        }
        if (known(x, y)) {
            Tile own = sight.tile(x, y);
            TextureRegion region = region(own.wallTexAtlas, own.wallTex);
            if (region != null) shade(level, x, y, x, y, own.ceilHeight + 0.6f, false);
            return region;
        }
        // Land over the cut, drawn as rock, and rock beside it: lit as at the cut, where its top is.
        for (int i = -1; i < 8; i++) {
            int nx = i < 0 ? x : x + NEAR_X[i], ny = i < 0 ? y : y + NEAR_Y[i];
            if (!land(nx, ny)) continue;
            Tile face = sight.tile(nx, ny);
            TextureRegion region = rock != null ? region(rock.wallTexAtlas, rock.wallTex) : region(face.wallTexAtlas, face.wallTex);
            if (region == null) return null;
            shade(level, x, y, nx, ny, cut - 0.6f, inSight || sight.visible(nx, ny));
            return region;
        }
        return null;
    }

    /** A tile cut corner to corner, half floor and half wall: the wall half gets its top. */
    private void halfWall(Level level, int x, int y, boolean inSight) {
        Tile t = sight.tile(x, y);
        if (t == null || t.tileSpaceType == null) return;
        float ax, ay, bx, by, cx, cy;
        switch (t.tileSpaceType) {
            case OPEN_SE: ax = x; ay = y; bx = x + 1; by = y; cx = x; cy = y + 1; break;
            case OPEN_SW: ax = x; ay = y; bx = x + 1; by = y; cx = x + 1; cy = y + 1; break;
            case OPEN_NE: ax = x; ay = y; bx = x + 1; by = y + 1; cx = x; cy = y + 1; break;
            case OPEN_NW: ax = x + 1; ay = y; bx = x + 1; by = y + 1; cx = x; cy = y + 1; break;
            default: return;
        }
        TextureRegion own = region(t.wallTexAtlas, t.wallTex);
        if (own == null) return;
        TextureRegion over = inSight ? topLook(x, y, own) : white;
        float high = Math.min(roomTop(x, y, t), cut);
        quads.triangle(over, x, y, ax, ay, bx, by, cx, cy, high, !inSight ? cap(0f) : over == white ? cap() : top(1f));
        // The wall half's two straight sides lie against the tiles beside it. The game draws nothing there, for
        // in the game that is rock against rock; but rock drawn low, laid flat or not drawn at all, leaves the
        // side bare, and the room beyond shows through the wall. The side is drawn from that rock's top up.
        boolean south = t.tileSpaceType == Tile.TileSpaceType.OPEN_NW || t.tileSpaceType == Tile.TileSpaceType.OPEN_NE;
        boolean east = t.tileSpaceType == Tile.TileSpaceType.OPEN_NW || t.tileSpaceType == Tile.TileSpaceType.OPEN_SW;
        for (int n = 0; n < 4 && (hide & 8388608) == 0; n++) {
            if ((n == 0) != south && n < 2 || (n == 2) != east && n >= 2) continue;
            if (SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY > -0.3f) continue; // turned from the camera
            int ni = x - winX + SIDE_X[n], nj = y - winY + SIDE_Y[n];
            if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN) continue;
            int o = ni + nj * SPAN;
            if (open(kind[o])) continue;
            float low = top[o] == VOID ? t.floorHeight : top[o];
            if (low >= high - 0.02f) continue;
            float tint = Quads.color(0f, 0f, 0f, 1f);
            if (inSight) {
                shade(level, x, y, x, y, t.floorHeight, true);
                float s = SIDE_LIGHT[n];
                // Never much darker than the top over it, as with a block's sides.
                float least = topShade * (0.3f + s);
                tint = Quads.color(Math.max(shadeR * s, least), Math.max(shadeG * s, least), Math.max(shadeB * (s + 0.03f), least * 1.06f), 1f);
            }
            side(inSight ? span(own, high, low) : white, x, y, n, high, low, tint);
        }
    }

    /** Black over the way in under rock that roofs a place not yet seen, on the side n of the tile at i, j. */
    private void curtain(int i, int j, int n, float h) {
        int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
        if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN || !open(kind[ni + nj * SPAN])) return;
        Tile own = sight.tile(winX + i, winY + j);
        float from = Math.min(h, own.ceilHeight), to = own.getMinFloorHeight() - 0.05f;
        if (to < from) side(white, winX + i, winY + j, n, from, to, Quads.color(0f, 0f, 0f, 1f), 0.004f);
    }

    /**
     * What the top of the rock at x, y looks like, where the cut goes through it: the stone its walls are of.
     * That is the look that most of the walls round about have, of all the known floor within two tiles of it. A
     * wall that is something else, a furnace or a bookcase or a grating, is one voice among many: its picture
     * is not laid flat on the rock, which gets the plain stone of the walls beside it. Worked out now and then,
     * as more of the place comes to be known. The flat colour (white) if there is nothing to go by.
     */
    private TextureRegion topLook(int x, int y, TextureRegion own) {
        flat = null;
        if ((hide & 32768) != 0) return white;
        boolean kept = sight.inside(x, y) && topLooks.length == lightsOf.width * lightsOf.height;
        int id = kept ? x + y * lightsOf.width : 0;
        if (kept && topLooks[id] != null && frame - topLookAge[id] < 50 + (id & 15)) {
            flat = topFlat[id];
            return topLooks[id];
        }
        TextureRegion most = null;
        waiting = false;
        // Land over the cut, drawn as rock: what the cut goes through is its own ground, if that is a stone.
        TextureRegion ground = land(x, y) ? floorLook(x, y) : null;
        if (ground != null && stone(ground)) most = ground;
        // From the walls close by, and if those are all pictures, from further off.
        for (int reach = 2; reach <= 4 && most == null; reach += 2) most = vote(x, y, reach, own);
        // Rock with no stone in its walls round about (the edge of the level, out of doors, wears the sky):
        // the ground beside it, land or floor.
        for (int n = 0; n < 8 && most == null && ground == null; n++) {
            if (!beside(x + NEAR_X[n], y + NEAR_Y[n])) continue;
            TextureRegion near = floorLook(x + NEAR_X[n], y + NEAR_Y[n]);
            if (near != null && stone(near)) most = near;
            else if (near != null) ground = near;
        }
        if (most == null) {
            // Pictures all round: the top is plain, in the colour of its own wall, or of the ground it is.
            // Land's own wall, out of doors, is the sky's: its ground goes first.
            most = white;
            flat = ground != null ? colour(ground) : null;
            if (flat == null && !land(x, y)) flat = colour(own);
        }
        // Nothing is settled while a look is still to be measured: the flat colour for a frame or two.
        if (waiting) {
            flat = null;
            return white;
        }
        if (kept) {
            topLooks[id] = most;
            topFlat[id] = flat;
            topLookAge[id] = frame;
        }
        return most;
    }

    /**
     * Land that is drawn as rock: open ground over the cut that is not the floor the player can get to, as
     * known as it is. Its top is where the cut goes through it, and what it is made of is its floor.
     */
    private boolean land(int x, int y) {
        if (sight.solid(x, y)) return false;
        Tile t = sight.tile(x, y);
        return t != null && t.getMinFloorHeight() > cut && !known(x, y) && (sight.visible(x, y) || sight.remembered(x, y) || sight.wallKnown(x, y));
    }

    /** Ground that is shown, or known, as land or as floor: what rock with nothing else to go by is made of. */
    private boolean beside(int x, int y) {
        if (sight.solid(x, y)) return false;
        return land(x, y) || sight.visible(x, y) || sight.remembered(x, y);
    }

    /**
     * Sloping floor that rises through the cut: the world is cut off there, and what is left is a hole down to
     * the black under it. Its ground is laid under it, as it is, but nowhere higher than the cut: where the floor
     * is there, a little under it, and where it is cut away, at the cut, as a top.
     */
    private void slopeTop(Tile t, int x, int y, float c) {
        TextureRegion ground = floorLook(x, y);
        if (ground == null) return;
        float under = 0.03f, a = 0.001f, b = 0.999f;
        float nw = Math.min(t.getFloorHeight(x + a, y + a), cut) - under, ne = Math.min(t.getFloorHeight(x + b, y + a), cut) - under;
        float se = Math.min(t.getFloorHeight(x + b, y + b), cut) - under, sw = Math.min(t.getFloorHeight(x + a, y + b), cut) - under;
        TextureRegion look = stone(ground) ? ground : white;
        float[] colour = look == white ? colour(ground) : null;
        float tint = look != white ? top(c) : colour != null ? plain(colour, c) : cap(c);
        quads.free(look, x, nw, y, x + 1, ne, y, x + 1, se, y + 1, x, sw, y + 1, tint);
    }

    /** The top of land over the cut that is drawn as glass: its ground, at the cut, lit as a top is. */
    private void landTop(int x, int y, float c) {
        TextureRegion ground = floorLook(x, y);
        if (ground != null && stone(ground)) {
            quads.tile(ground, x, y, x + 1, y + 1, cut, top(c));
            return;
        }
        float[] colour = colour(ground);
        quads.tile(white, x, y, x + 1, y + 1, cut, colour != null ? plain(colour, c) : cap(c));
    }

    /** The look of the floor of the open tile at x, y; null if it has none. */
    private TextureRegion floorLook(int x, int y) {
        Tile t = sight.tile(x, y);
        return t == null ? null : region(t.floorTexAtlas, t.floorTex);
    }

    /** Whether a look is a stone, to lie on a top. Not yet measured, it is put in line, and is not one yet. */
    private boolean stone(TextureRegion look) {
        float[] known = measured(look);
        return known != null && known[3] <= unevenMost;
    }

    /** A look's colour, to fill a plain top with; null if it has none (empty, black) or is not measured yet. */
    private float[] colour(TextureRegion look) {
        if (look == null || look == white) return null;
        float[] known = measured(look);
        return known == null || known[3] >= EMPTY ? null : known;
    }

    /** What a look measured; null, and the look put in line to be measured, if that is still to come. */
    private float[] measured(TextureRegion look) {
        float[] known = looks.get(look);
        if (known == null) {
            looks.put(look, WAITING);
            unmeasured.add(look);
            known = WAITING;
        }
        if (known == WAITING) {
            waiting = true;
            return null;
        }
        return known;
    }

    /**
     * The look most of the wall faces have within that many tiles of x, y, pictures left out; none if there is
     * none. A face is a side of rock that looks onto a place the player knows, and its look is the rock's own:
     * the one for that side if the tile has one, else the one for all its sides.
     */
    private TextureRegion vote(int x, int y, int reach, TextureRegion own) {
        voted = 0;
        for (int dy = -reach; dy <= reach; dy++) {
            for (int dx = -reach; dx <= reach; dx++) {
                int nx = x + dx, ny = y + dy;
                Tile t = sight.tile(nx, ny);
                if (t == null || !sight.solid(nx, ny)) continue;
                for (int n = 0; n < 4; n++) {
                    if (!room(nx + SIDE_X[n], ny + SIDE_Y[n])) continue;
                    // In the game's own words the side towards greater y is the south one, and towards greater x the west.
                    Byte side = n == 0 ? t.southTex : n == 1 ? t.northTex : n == 2 ? t.westTex : t.eastTex;
                    String atlas = n == 0 ? t.southTexAtlas : n == 1 ? t.northTexAtlas : n == 2 ? t.westTexAtlas : t.eastTexAtlas;
                    vote(atlas != null ? atlas : t.wallTexAtlas, side != null ? side : t.wallTex);
                }
            }
        }
        TextureRegion most = null;
        float count = 0f;
        for (int i = 0; i < voted; i++) {
            // Of two as common as each other, the wall's own.
            if (votes[i] > count || (votes[i] == count && voteFor[i] == own)) {
                count = votes[i];
                most = voteFor[i];
            }
        }
        return most;
    }

    private void vote(String atlas, byte index) {
        TextureRegion look = region(atlas, index);
        if (look == null) return;
        float[] known = measured(look);
        if (known == null) return;
        // A picture, not a stone: it has no voice. And the nearer a look is to one, the less its voice counts,
        // and much less: of shelves and the planks between them, the planks; of bare bricks and bricks
        // boarded over, the bare ones.
        if (known[3] > unevenMost) return;
        float voice = 1f - 0.8f * known[3] / unevenMost;
        voice *= voice;
        for (int i = 0; i < voted; i++) {
            if (voteFor[i] == look) {
                votes[i] += voice;
                return;
            }
        }
        if (voted == voteFor.length) return;
        voteFor[voted] = look;
        votes[voted++] = voice;
    }

    /**
     * A wall's look is a stone (bricks, rock, planks: much the same all over) or a picture (a furnace, arches, a
     * grating: light here and dark there). Only a stone can lie flat on a wall's top. Which it is, is told from
     * the look itself, so it holds for any texture pack and any mod's walls: the look is drawn very small into
     * a picture of its own, read back, and weighed (see weigh). A few each frame, as they come up, each once.
     * If the graphics card will not have it, every look is a stone.
     */
    private void measure(GL20 gl) {
        if (unmeasured.isEmpty()) return;
        if (probeBroken) {
            for (int i = 0; i < unmeasured.size(); i++) looks.put(unmeasured.get(i), new float[] {0.3f, 0.3f, 0.3f, 0f});
            unmeasured.clear();
            return;
        }
        bits.clear();
        gl.glGetIntegerv(GL20.GL_FRAMEBUFFER_BINDING, bits);
        int bound = bits.get(0);
        bits.clear();
        gl.glGetIntegerv(GL20.GL_VIEWPORT, bits);
        int vx = bits.get(0), vy = bits.get(1), vw = bits.get(2), vh = bits.get(3);
        try {
            if (probe == null) {
                probe = new com.badlogic.gdx.graphics.glutils.FrameBuffer(Pixmap.Format.RGBA8888, PROBE, PROBE, false);
                probed = com.badlogic.gdx.utils.BufferUtils.newByteBuffer(PROBE * PROBE * 4);
            }
            probe.begin();
            gl.glDisable(GL20.GL_DEPTH_TEST);
            gl.glDisable(GL20.GL_BLEND);
            gl.glDisable(GL20.GL_CULL_FACE);
            gl.glDisable(GL20.GL_STENCIL_TEST);
            gl.glColorMask(true, true, true, true);
            quads.begin(plainView);
            float all = Quads.color(1f, 1f, 1f, 1f);
            for (int n = 0; n < 6 && !unmeasured.isEmpty(); n++) {
                TextureRegion look = unmeasured.remove(unmeasured.size() - 1);
                quads.free(look, -1f, 1f, 0f, 1f, 1f, 0f, 1f, -1f, 0f, -1f, -1f, 0f, all);
                quads.flush();
                probed.clear();
                gl.glReadPixels(0, 0, PROBE, PROBE, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, probed);
                looks.put(look, weigh(probed));
            }
            quads.end();
        } catch (Throwable unable) {
            probeBroken = true;
            System.out.println("[Delver Diorama] wall looks not measured: " + unable);
        } finally {
            // Back to whatever the game was drawing into, which may be a picture of its own and not the screen.
            gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, bound);
            gl.glViewport(vx, vy, vw, vh);
        }
    }

    /**
     * A look's colour all in all, and how much of a picture it is: over 1 and it is one. Three things tell, each
     * by the look's light all in all. Its sixteen parts, the lightest from the darkest (a window, a sky). Its
     * middle from its rim, in colour (a door in its frame, a furnace, a niche, shelves in their case). And its
     * four bands across or its four bands down, the two furthest apart in colour (an arch over a hole, a beam
     * down a plastered wall). Bricks, cobbles and planks come to a third or a half; set against the walls of
     * the game itself, of which the few that are told wrong are stones taken for pictures, which costs little.
     */
    private static float[] weigh(java.nio.ByteBuffer pixels) {
        float[] parts = new float[16], rows = new float[12], columns = new float[12], middle = new float[3], rim = new float[3], all = new float[3];
        float cover = 0f;
        int each = PROBE / 4;
        for (int y = 0; y < PROBE; y++) {
            for (int x = 0; x < PROBE; x++) {
                int i = (x + y * PROBE) * 4;
                boolean inner = x >= each && x < PROBE - each && y >= each && y < PROBE - each;
                float light = 0f;
                for (int k = 0; k < 3; k++) {
                    float c = (pixels.get(i + k) & 0xff) / 255f;
                    all[k] += c;
                    rows[(y / each) * 3 + k] += c;
                    columns[(x / each) * 3 + k] += c;
                    (inner ? middle : rim)[k] += c;
                    light += LIGHT[k] * c;
                }
                parts[x / each + (y / each) * 4] += light;
                cover += (pixels.get(i + 3) & 0xff) / 255f;
            }
        }
        float n = PROBE * PROBE, band = PROBE * each, inside = (PROBE - 2 * each) * (PROBE - 2 * each);
        float low = Float.MAX_VALUE, high = 0f;
        for (int i = 0; i < 16; i++) {
            low = Math.min(low, parts[i] / (each * each));
            high = Math.max(high, parts[i] / (each * each));
        }
        float framed = 0f, banded = 0f;
        for (int k = 0; k < 3; k++) {
            float d = middle[k] / inside - rim[k] / (n - inside);
            framed += d * d;
        }
        for (int a = 0; a < 4; a++) {
            for (int b = a + 1; b < 4; b++) {
                float across = 0f, down = 0f;
                for (int k = 0; k < 3; k++) {
                    float d = (rows[a * 3 + k] - rows[b * 3 + k]) / band, e = (columns[a * 3 + k] - columns[b * 3 + k]) / band;
                    across += d * d;
                    down += e * e;
                }
                banded = Math.max(banded, Math.max(across, down));
            }
        }
        float r = all[0] / n, g = all[1] / n, b = all[2] / n;
        // A look that is mostly see-through, or as good as black (the game's walls round the sky, or nothing at
        // all), is no stone: laid on a top it would be a black hole. Nor has it a colour to lend a plain top.
        if (cover / n < 0.5f || LIGHT[0] * r + LIGHT[1] * g + LIGHT[2] * b < EMPTY_LIGHT) return new float[] {r, g, b, EMPTY};
        float light = Math.max(0.05f, LIGHT[0] * r + LIGHT[1] * g + LIGHT[2] * b);
        float picture = Math.max((high - low) / light / 0.9f, Math.max((float) Math.sqrt(framed) / light / 0.3f, (float) Math.sqrt(banded) / light / 0.62f));
        return new float[] {r, g, b, picture};
    }

    private static final float[] LIGHT = {0.3f, 0.59f, 0.11f};
    /** How much of a picture an empty look is said to be: no stone, and no colour either. */
    private static final float EMPTY = 99f;
    /** Light under which a look is as good as black. */
    private static final float EMPTY_LIGHT = 0.03f;

    /** For the dev tools: what each look measured so far came to. */
    String looksTold() {
        StringBuilder s = new StringBuilder("[");
        for (java.util.Map.Entry<TextureRegion, float[]> e : looks.entrySet()) {
            TextureRegion look = e.getKey();
            float[] m = e.getValue();
            if (s.length() > 1) s.append(',');
            s.append("{\"at\":").append(look.getRegionX() / Math.max(1, look.getRegionWidth())).append(",\"row\":")
                    .append(look.getRegionY() / Math.max(1, look.getRegionHeight())).append(",\"size\":").append(look.getRegionWidth())
                    .append(",\"uneven\":").append(m[3]).append(",\"light\":").append(0.3f * m[0] + 0.59f * m[1] + 0.11f * m[2]).append('}');
        }
        return s.append(']').toString();
    }

    private final HashMap<TextureRegion, float[]> looks = new HashMap<TextureRegion, float[]>();
    private final java.util.ArrayList<TextureRegion> unmeasured = new java.util.ArrayList<TextureRegion>();
    private static final float[] WAITING = new float[4];
    private static final int PROBE = 16;
    private com.badlogic.gdx.graphics.glutils.FrameBuffer probe;
    private java.nio.ByteBuffer probed;
    private boolean probeBroken, waiting;
    private final com.badlogic.gdx.math.Matrix4 plainView = new com.badlogic.gdx.math.Matrix4();
    /** The colour of the wall a top is of, when the top is plain; null when it wears a look or nothing is known. */
    private float[] flat;
    private float[][] topFlat = new float[0][];
    /** How much of a picture a look may be and still be a stone. Not final: the dev tools try others. */
    static float unevenMost = 1f;

    /**
     * The light on such a top: the same everywhere, whatever light is on the wall, and well under the floor's. A
     * top that took the torch's light was bright just where the floor is, and looked like more floor.
     */
    private static float top(float part) {
        return Quads.color(topShade * part, topShade * part, topShade * 1.06f * part, 1f);
    }

    /** For the dev tools to try others. */
    static float topShade = 0.5f;

    /** The same on a plain top, of a wall of that colour. */
    private static float plain(float[] colour, float part) {
        return Quads.color(colour[0] * topShade * part, colour[1] * topShade * part, colour[2] * topShade * 1.06f * part, 1f);
    }

    /**
     * A look as it lies on a wall from one height down to another, where the game itself would have it: the
     * game lays a wall's look by height in the world, the same on every wall, so a side drawn here goes on
     * course for course from the game's face under it or beside it, and from one block to the next. Where
     * the look cannot be laid so (it is not one that repeats), its upper part.
     */
    private TextureRegion span(TextureRegion look, float high, float low) {
        if (look == white) return look;
        float v = down(look, high);
        if (Float.isNaN(v)) return crop(look, high - low);
        cropped.setTexture(look.getTexture());
        cropped.setRegion(look.getU(), v, look.getU2(), down(look, low));
        return cropped;
    }

    /** How far down its texture a wall's look is at that height in the world, as the game counts it; not a number if it cannot be told. */
    private float down(TextureRegion look, float height) {
        Integer rows = tall.get(look);
        if (rows == null || (hide & 1048576) != 0 || look.getTexture().getVWrap() != Texture.TextureWrap.Repeat) return Float.NaN;
        return look.getV() + (rows - 0.5f - height) / rows;
    }

    /** For each wall look, how many tiles high its texture is. */
    private final HashMap<TextureRegion, Integer> tall = new HashMap<TextureRegion, Integer>();

    /** The upper part of a look, as much of it as a side of that height shows: a low side is not the whole wall squeezed flat. */
    private TextureRegion crop(TextureRegion look, float height) {
        if (look == white || height >= 1f) return look;
        float v = look.getV(), v2 = look.getV2();
        cropped.setTexture(look.getTexture());
        cropped.setRegion(look.getU(), v, look.getU2(), v + (v2 - v) * Math.max(0.03f, height));
        return cropped;
    }

    /**
     * The colour of rock where the cut goes through it and there is no stone to show on it: flat, as the walls
     * of a plan are filled in. A plain dark grey: not the black of a place not yet seen, and not the blue that
     * lies on a place remembered.
     */
    private float cap() {
        return cap(1f);
    }

    private float cap(float part) {
        return Quads.color(CAP_R * part, CAP_G * part, CAP_B * part, 1f);
    }

    private static final float CAP_R = 0.152f, CAP_G = 0.146f, CAP_B = 0.143f;

    /**
     * The floor the player can walk to from where they stand without a jump or a drop: every step of the way no
     * higher than they can walk up, and no lower than they can walk back. Worked out from the tile they stand on;
     * while they are in the air, or on a bridge, it stays as it was.
     */
    private void reach() {
        int start = REACH + REACH * SPAN;
        if (!open(kind[start]) || lane.length != lightsOf.width * lightsOf.height) return;
        Tile under = sight.tile(heroTileX, heroTileY);
        if (heroFeet - level(under, heroX, heroY) > 0.25f) return;
        for (int n = 0; n < laneCount; n++) lane[laneTiles[n]] = false;
        laneCount = 0;
        int head = 0, tail = 0;
        queue[tail++] = start;
        lane[heroTileX + heroTileY * lightsOf.width] = true;
        laneTiles[laneCount++] = heroTileX + heroTileY * lightsOf.width;
        while (head < tail) {
            int at = queue[head++], i = at % SPAN, j = at / SPAN;
            if (i < 1 || j < 1 || i >= SPAN - 1 || j >= SPAN - 1) continue;
            int x = winX + i, y = winY + j;
            Tile t = sight.tile(x, y);
            for (int n = 0; n < 4; n++) {
                int o = at + SIDE_X[n] + SIDE_Y[n] * SPAN;
                if (!open(kind[o])) continue;
                int ox = x + SIDE_X[n], oy = y + SIDE_Y[n], id = ox + oy * lightsOf.width;
                if (lane[id]) continue;
                Tile other = sight.tile(ox, oy);
                if (other.data != null && other.data.darkenFloor) continue;
                // Both floors where they meet: floors slope.
                float ex = x + 0.5f + SIDE_X[n] * 0.49f, ey = y + 0.5f + SIDE_Y[n] * 0.49f;
                if (Math.abs(level(t, ex, ey) - level(other, ex + SIDE_X[n] * 0.02f, ey + SIDE_Y[n] * 0.02f)) > STEP) continue;
                lane[id] = true;
                laneTiles[laneCount++] = id;
                queue[tail++] = o;
            }
        }
    }

    private boolean inLane(int x, int y) {
        return sight.inside(x, y) && lane.length == lightsOf.width * lightsOf.height && lane[x + y * lightsOf.width];
    }

    /**
     * The rock over a low way through, seen from the higher side: the game draws its face, from the low ceiling
     * up, and nothing behind that, so it stands there like a loose board. It is given a top, a beam's depth of
     * it, which makes a wall of it with an arch under.
     */
    private void beams(Level level, int i, int j, Tile t, boolean inSight) {
        // Built without that rock, there is no face.
        int x = winX + i, y = winY + j;
        if (t.ceilHeight >= cut - 0.1f || (shape != null && shape.raised(x, y))) return;
        for (int n = 0; n < 4; n++) {
            // Only where the face is turned to the camera is there a face at all.
            if (-(SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY) < 0.15f) continue;
            int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
            if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN || !open(kind[ni + nj * SPAN])) continue;
            Tile other = sight.tile(x + SIDE_X[n], y + SIDE_Y[n]);
            if (other.floorHeight > cut) continue;
            float h = Math.min(other.ceilHeight, cut);
            if (h < t.ceilHeight + 0.12f) continue;
            TextureRegion own = inSight ? region(t.wallTexAtlas, t.wallTex) : null;
            TextureRegion over = own == null ? white : topLook(x, y, own);
            float tint = !inSight ? cap(0f) : over == white ? cap() : top(1f);
            switch (n) {
                case 0: quads.part(over, x, y, x, y + 1 - BEAM, x + 1, y + 1, h, tint); break;
                case 1: quads.part(over, x, y, x, y, x + 1, y + BEAM, h, tint); break;
                case 2: quads.part(over, x, y, x + 1 - BEAM, y, x + 1, y + 1, h, tint); break;
                default: quads.part(over, x, y, x, y, x + BEAM, y + 1, h, tint); break;
            }
        }
    }

    /** The light on the wall at x, y, taken from the open tile it faces, into shadeR, shadeG and shadeB. */
    private void shade(Level level, int x, int y, int faceX, int faceY, float floorHeight, boolean inSight) {
        float r, g, b;
        if (inSight && sight.inside(x, y)) {
            int i = x + y * level.width;
            if (wallLightAge[i] == 0 || frame - wallLightAge[i] > 20 + (i & 7)) {
                level.getLightColorAt(faceX + 0.5f, faceY + 0.5f, floorHeight + 0.6f, null, light);
                wallLight[i * 3] = light.r;
                wallLight[i * 3 + 1] = light.g;
                wallLight[i * 3 + 2] = light.b;
                wallLightAge[i] = frame;
            }
            r = 0.17f + wallLight[i * 3] * 0.9f;
            g = 0.18f + wallLight[i * 3 + 1] * 0.9f;
            b = 0.24f + wallLight[i * 3 + 2] * 0.9f;
        } else {
            r = 0.2f;
            g = 0.21f;
            b = 0.27f;
        }
        shadeR = r;
        shadeG = g;
        shadeB = b;
    }

    /** Land above the cut, as glass: clearest round the player, so they are never lost under it. */
    private void above(Level level) {
        float cx = heroX - cam.upX * 1.2f, cy = heroY - cam.upY * 1.2f;
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN;
                if (!open(kind[at]) || cutOut[at]) continue;
                int x = winX + i, y = winY + j;
                Tile t = sight.tile(x, y);
                if (t.floorHeight <= cut || (t.data != null && t.data.darkenFloor)) continue;
                TextureRegion look = region(t.floorTexAtlas, t.floorTex);
                if (look == null) continue;
                shade(level, x, y, x, y, t.floorHeight, kind[at] == SEEN);
                float dx = x + 0.5f - cx, dy = y + 0.5f - cy;
                float far = ((float) Math.sqrt(dx * dx + dy * dy) - 2.5f) / 4f;
                float alpha = (0.2f + 0.6f * Math.min(1f, Math.max(0f, far))) * (1f - ground.flash(x + y * lightsOf.width));
                // Its cliffs first, down to the cut or to the land beside it; tiles come farthest first.
                TextureRegion cliff = look; // the tile's own wall may be the sky's marker; its floor never is
                for (int n = 0; n < 4 && cliff != null; n++) {
                    int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
                    if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN) continue;
                    int o = ni + nj * SPAN;
                    if (!open(kind[o])) continue; // the edge of the level has no cliff worth showing
                    float low = Math.max(cut, floor[o]);
                    if (low > t.floorHeight - 0.05f) continue;
                    float c = SIDE_LIGHT[n] * 1.5f;
                    side(cliff, x, y, n, t.floorHeight, low, Quads.color(shadeR * c, shadeG * c, shadeB * c, alpha));
                }
                quads.tile(look, x, y, x + 1, y + 1, t.floorHeight, Quads.color(shadeR * 0.75f, shadeG * 0.75f, shadeB * 0.78f, alpha));
            }
        }
    }

    /**
     * The tops of the trees in the window, the part the cut took off: farthest first, each over what is before
     * it. A tree on ground that is shown is drawn from the cut up, where it really is; one on high ground drawn as
     * rock stands whole on that rock's top, as the ground it grows from is drawn there. None on ground not seen,
     * nor on ground on its way to or from its place.
     */
    private void crowns(Level level, Player p) {
        if ((hide & 16777216) != 0 || !crowns.ready()) return;
        trees.clear();
        gatherTrees(level.static_entities);
        gatherTrees(level.entities);
        gatherTrees(level.non_collidable_entities);
        if (trees.size == 0) return;
        if (treeFar.length < trees.size) treeFar = new float[trees.size * 2];
        for (int n = 0; n < trees.size; n++) {
            Entity e = trees.get(n);
            treeFar[n] = (e.x - heroX) * cam.upX + (e.y - heroY) * cam.upY;
        }
        // Farthest first: up the screen is away from the eye.
        for (int a = 1; a < trees.size; a++) {
            Entity e = trees.get(a);
            float f = treeFar[a];
            int b = a - 1;
            while (b >= 0 && treeFar[b] < f) {
                trees.set(b + 1, trees.get(b));
                treeFar[b + 1] = treeFar[b];
                b--;
            }
            trees.set(b + 1, e);
            treeFar[b + 1] = f;
        }
        quads.flush();
        crowns.begin(cam.plain);
        for (int n = 0; n < trees.size; n++) {
            Entity e = trees.get(n);
            int x = (int) Math.floor(e.x), y = (int) Math.floor(e.y), at = (x - winX) + (y - winY) * SPAN;
            if (!crowns.place(e)) continue;
            byte k = kind[at];
            float from, lift = 0f, c;
            if (open(k)) {
                // Its trunk is the game's, up to the cut.
                if (crowns.top <= cam.cutHeight) continue;
                from = cam.cutHeight;
                c = k == SEEN ? 1f : REMEMBERED;
            } else {
                // On high ground drawn as rock: the rock's top is its foot.
                Tile t = sight.tile(x, y);
                lift = top[at] - t.getFloorHeight(e.x, e.y);
                from = -1000f;
                c = here[at];
            }
            level.getLightColorAt(e.x, e.y, Math.min(crowns.top, cam.cutHeight + 1f), null, light);
            float r = Math.min(1f, (0.17f + light.r * 0.9f) * c), g = Math.min(1f, (0.18f + light.g * 0.9f) * c), b = Math.min(1f, (0.24f + light.b * 0.9f) * c);
            // Close by the player it lets them, and who fights them, be seen through it.
            float dx = e.x - heroX, dy = e.y - heroY;
            float alpha = dx * dx + dy * dy < 2.5f * 2.5f ? 0.55f : 1f;
            crowns.draw(from, lift, r, g, b, alpha);
        }
        crowns.end();
    }

    private void gatherTrees(Array<Entity> list) {
        if (list == null) return;
        for (int n = 0; n < list.size; n++) {
            Entity e = list.get(n);
            if (e == null || e.hidden || !e.isActive || !crowns.tree(e)) continue;
            int i = (int) Math.floor(e.x) - winX, j = (int) Math.floor(e.y) - winY;
            if (i < 0 || j < 0 || i >= SPAN || j >= SPAN) continue;
            int at = i + j * SPAN;
            if (cutOut[at]) continue;
            byte k = kind[at];
            if (!open(k) && !(k == WALL && here[at] > 0f && land(winX + i, winY + j))) continue;
            trees.add(e);
        }
    }

    /**
     * Monsters whose heads are above the cut (bats, things on ledges) would be sliced off with the rest of the
     * world up there: they are drawn again whole, over everything, where they really are. Whatever the game or
     * another mod draws a monster with (a flat picture, a model), here it is its flat picture.
     */
    private void fliers(Level level, Player p) {
        fliersDrawn = 0;
        Array<Entity> list = level.entities;
        if (list == null) return;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (!(e instanceof Monster) || !e.isActive || e.hidden) continue;
            if (Math.abs(e.x - p.x) > REACH - 1 || Math.abs(e.y - p.y) > REACH - 1) continue;
            if (picture(level, e, 0.92f, true)) fliersDrawn++;
        }
    }

    /**
     * A monster as its flat picture, standing where it stands. With aboveOnly, only if its head is over the cut.
     * Returns whether it was drawn.
     */
    private boolean picture(Level level, Entity e, float alpha, boolean aboveOnly) {
        if (!sprite(e)) return false;
        if (aboveOnly == (spriteMiddle + spriteHalf * cam.leanUp <= cut)) return false;
        if (!sight.visible((int) Math.floor(e.x), (int) Math.floor(e.y))) return false;
        float half = spriteHalf;
        if (figures && quads.lit(true)) {
            if (e.fullbrite) shone[0] = shone[1] = shone[2] = 1f;
            else shine(level, e.x, e.y, e.z, LEAST);
            board(spriteLook, spriteX, spriteMiddle, spriteY, -half, half, half, half, half, -half, -half, -half, 0f);
            float upper = shoneTint(e.fullbrite ? 1f : THEIRS * HEAD, alpha), lower = shoneTint(e.fullbrite ? 1f : THEIRS * FEET, alpha);
            quads.tints(upper, upper, lower, lower);
            quads.lit(false);
            return true;
        }
        level.getLightColorAt(e.x, e.y, e.z, null, light);
        float tint = Quads.color(0.35f + light.r * 0.65f, 0.35f + light.g * 0.65f, 0.35f + light.b * 0.65f, alpha);
        board(spriteLook, spriteX, spriteMiddle, spriteY, -half, half, half, half, half, -half, -half, -half, tint);
        return true;
    }

    /** Set by sprite(): a thing's flat picture, where its middle is, and half its size. */
    private TextureRegion spriteLook;
    private float spriteX, spriteY, spriteMiddle, spriteHalf;

    /** Works out where a thing's flat picture stands; false if it has none. */
    private boolean sprite(Entity e) {
        TextureAtlas atlas = null;
        int tex = e.tex;
        float offX = 0f, offY = 0f, lift = e.yOffset;
        if (e.drawable instanceof DrawableSprite) {
            DrawableSprite sprite = (DrawableSprite) e.drawable;
            atlas = sprite.atlas;
            tex = sprite.tex;
            offX = sprite.drawOffset.x;
            offY = sprite.drawOffset.y;
            lift = sprite.drawOffset.z;
        }
        if (atlas == null) atlas = atlasOf(e);
        if (atlas == null) return false;
        TextureRegion[] frames = atlas.getSpriteRegions();
        if (frames == null || tex < 0 || tex >= frames.length) return false;
        spriteLook = frames[tex];
        spriteHalf = atlas.scale * 0.5f * (e.scale > 0f ? e.scale : 1f);
        spriteX = e.x + offX;
        spriteY = e.y + offY;
        spriteMiddle = e.z + lift - atlas.y_offset;
        return true;
    }

    /** Whether the tile a thing is on is cut out of the picture. */
    private boolean goneAt(Entity e) {
        int i = (int) Math.floor(e.x) - winX, j = (int) Math.floor(e.y) - winY;
        return i >= 0 && j >= 0 && i < SPAN && j < SPAN && cutOut[i + j * SPAN];
    }

    /**
     * Bridges and platforms that the cut has taken away, because the player is under one or because they are
     * high up anyway: here as panes of glass, clearest round the player like the land above the cut.
     */
    private void lids() {
        if (lids == null) return;
        float cx = heroX - cam.upX * 1.2f, cy = heroY - cam.upY * 1.2f;
        for (int i = 0; i < lids.size; i++) {
            Entity e = lids.get(i);
            float h = e.z - 0.5f + e.collision.z;
            if (h <= cut || goneAt(e)) continue;
            float dx = e.x - cx, dy = e.y - cy;
            float far = Math.min(1f, Math.max(0f, ((float) Math.sqrt(dx * dx + dy * dy) - 2.5f) / 4f));
            float w = e.collision.x, d = e.collision.y, t = 0.05f;
            if ((hide & 4194304) == 0) {
                // Boards, each a shade of its own, and darker towards the deck's edges: a thing of wood seen
                // through, not a drawing of one. Nothing bright: what is up there is not where the player is.
                float a = 0.3f + 0.42f * far;
                int boards = Math.max(2, Math.round(Math.max(w, d) * 2f / 0.26f));
                for (int k = 0; k < boards; k++) {
                    float c = 0.82f + 0.18f * ((k * 7 + (int) Math.floor(e.x) * 3 + (int) Math.floor(e.y)) % 3) / 2f;
                    float board = Quads.color(0.36f * c, 0.24f * c, 0.13f * c, a);
                    if (w >= d) quads.tile(white, e.x - w + 2f * w * k / boards, e.y - d, e.x - w + 2f * w * (k + 1) / boards, e.y + d, h, board);
                    else quads.tile(white, e.x - w, e.y - d + 2f * d * k / boards, e.x + w, e.y - d + 2f * d * (k + 1) / boards, h, board);
                }
                float dark = Quads.color(0.05f, 0.03f, 0.02f, 0.5f * a), clear = Quads.color(0.05f, 0.03f, 0.02f, 0f), band = Math.min(0.16f, Math.min(w, d) * 0.6f);
                quads.graded(white, e.x - w, h, e.y - d, e.x + w, h, e.y - d, e.x + w, h, e.y - d + band, e.x - w, h, e.y - d + band, dark, clear);
                quads.graded(white, e.x + w, h, e.y + d, e.x - w, h, e.y + d, e.x - w, h, e.y + d - band, e.x + w, h, e.y + d - band, dark, clear);
                quads.graded(white, e.x - w, h, e.y + d, e.x - w, h, e.y - d, e.x - w + band, h, e.y - d, e.x - w + band, h, e.y + d, dark, clear);
                quads.graded(white, e.x + w, h, e.y - d, e.x + w, h, e.y + d, e.x + w - band, h, e.y + d, e.x + w - band, h, e.y - d, dark, clear);
                continue;
            }
            float pane = Quads.color(0.62f, 0.42f, 0.22f, 0.22f + 0.45f * far), rim = Quads.color(0.95f, 0.74f, 0.44f, 0.55f + 0.3f * far);
            quads.tile(white, e.x - w, e.y - d, e.x + w, e.y + d, h, pane);
            // Planks across, so that it reads as a bridge and not as a floor.
            for (int k = 1; k < 4; k++) {
                if (w >= d) quads.tile(white, e.x - w + 2f * w * k / 4f - t * 0.4f, e.y - d, e.x - w + 2f * w * k / 4f + t * 0.4f, e.y + d, h, rim);
                else quads.tile(white, e.x - w, e.y - d + 2f * d * k / 4f - t * 0.4f, e.x + w, e.y - d + 2f * d * k / 4f + t * 0.4f, h, rim);
            }
            quads.tile(white, e.x - w, e.y - d, e.x + w, e.y - d + t, h, rim);
            quads.tile(white, e.x - w, e.y + d - t, e.x + w, e.y + d, h, rim);
            quads.tile(white, e.x - w, e.y - d, e.x - w + t, e.y + d, h, rim);
            quads.tile(white, e.x + w - t, e.y - d, e.x + w, e.y + d, h, rim);
        }
    }

    /**
     * A ladder is a way up, and the way up is over the cut: the wall it is fixed to is cut off over the player's
     * head and the ladder with it, and what is left looks like a ladder to nowhere. So the rest of it is drawn
     * here, whole, on up from the cut as far as it goes, in its own look and in the light it stands in. It is
     * the one thing above the cut that is not glass: it is where the player can go.
     */
    private void ladders(Level level) {
        Array<Entity> list = level.entities;
        for (int i = 0; list != null && i < list.size; i++) {
            Entity e = list.get(i);
            if (!(e instanceof Ladder) || !e.isActive || e.hidden || e.collision == null || !(e.drawable instanceof DrawableMesh)) continue;
            if (Math.abs(e.x - heroX) > SPAN / 2 - 1 || Math.abs(e.y - heroY) > SPAN / 2 - 1) continue;
            float top = e.z + 0.5f, low = Math.max(cut, e.z - 0.5f);
            if (top <= low + 0.01f) continue;
            if (!known((int) Math.floor(e.x), (int) Math.floor(e.y)) || goneAt(e)) continue;
            Texture look = ((DrawableMesh) e.drawable).loadedTexture;
            if (look == null) continue;
            level.getLightColorAt(e.x, e.y, (top + low) * 0.5f, null, light);
            float tint = Quads.color(Math.min(1f, 0.17f + light.r * 0.9f), Math.min(1f, 0.18f + light.g * 0.9f), Math.min(1f, 0.24f + light.b * 0.9f), 1f);
            // It is thin the way it faces and a tile wide the other way; its texture's top is the ladder's.
            boolean alongX = e.collision.x >= e.collision.y;
            float wx = alongX ? 0.5f : 0f, wy = alongX ? 0f : 0.5f;
            cropped.setTexture(look);
            cropped.setRegion(0f, 0f, 1f, Math.min(1f, top - low));
            quads.free(cropped, e.x - wx, top, e.y - wy, e.x + wx, top, e.y + wy, e.x + wx, low, e.y + wy, e.x - wx, low, e.y - wy, tint);
        }
    }

    /**
     * A window in whatever wall stands between the camera and the player. The walls near the player on the
     * camera's side are marked where they show (in the stencil, which the game has but is not using now), and
     * there the floor behind them is drawn over them, thinly, with the monsters standing on it: the wall is
     * still there to see, and so is what it was hiding.
     */
    private void window(GL20 gl, Level level, Player p) {
        if (!seeThrough || stencilBits <= 0) {
            window = 0f;
            return;
        }
        int px = (int) Math.floor(p.x) - winX, py = (int) Math.floor(p.y) - winY;
        float feet = p.z - 0.5f, reach = (cut - feet) * cam.cos / Math.max(0.2f, cam.sin) + 0.9f;
        quads.flush();
        gl.glEnable(GL20.GL_STENCIL_TEST);
        gl.glStencilMask(0x80);
        gl.glClearStencil(0);
        gl.glClear(GL20.GL_STENCIL_BUFFER_BIT);
        gl.glStencilFunc(GL20.GL_ALWAYS, 0x80, 0x80);
        gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_REPLACE);
        gl.glColorMask(false, false, false, false);
        float any = Quads.color(1f, 1f, 1f, 1f);
        int marks = 0;
        for (int j = Math.max(1, py - 3); j <= Math.min(SPAN - 2, py + 3); j++) {
            for (int i = Math.max(1, px - 3); i <= Math.min(SPAN - 2, px + 3); i++) {
                int at = i + j * SPAN, x = winX + i, y = winY + j;
                float dx = x + 0.5f - p.x, dy = y + 0.5f - p.y;
                float along = -(dx * cam.upX + dy * cam.upY), across = Math.abs(dx * cam.rightX + dy * cam.rightY);
                if (along < 0.25f || along > reach || across > 1.3f) continue;
                byte k = kind[at];
                if (open(k)) {
                    // A ledge: its floor hides what stands behind and below it.
                    if (floor[at] > feet + 0.45f && floor[at] <= cut) {
                        quads.tile(white, x, y, x + 1, y + 1, floor[at] + 0.01f, any);
                        marks++;
                    }
                    continue;
                }
                float h = top[at];
                if (h != VOID && h > feet + (laid[at] ? stubTop() : 0.3f)) {
                    quads.tile(white, x, y, x + 1, y + 1, h + 0.004f, any);
                    marks++;
                }
                for (int n = 0; n < 4; n++) {
                    // Only the sides that face the camera.
                    if (SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY > -0.1f) continue;
                    int o = at + SIDE_X[n] + SIDE_Y[n] * SPAN;
                    float high, low;
                    if (open(kind[o]) || !Float.isNaN(roof[o])) {
                        // The face the game drew on this side, for the room it looks into.
                        Tile room = sight.tile(x + SIDE_X[n], y + SIDE_Y[n]);
                        if (room == null) continue;
                        high = Math.min(cut, faceTop(x, y, n, room, false));
                        low = room.getMinFloorHeight();
                    } else {
                        if (h == VOID) continue;
                        high = h;
                        low = drop(i + SIDE_X[n], j + SIDE_Y[n], n, k, h, foot[at], under[at]);
                    }
                    if (high < feet + (laid[at] ? stubTop() : 0.3f) || low >= high) continue;
                    side(white, x, y, n, high, low, any, 0.012f);
                    marks++;
                }
            }
        }
        quads.flush();
        gl.glColorMask(true, true, true, true);
        float dt = Math.min(0.1f, Gdx.graphics.getDeltaTime());
        window = marks > 0 ? Math.min(1f, window + dt * 6f) : 0f;
        if (marks > 0) {
            gl.glStencilFunc(GL20.GL_EQUAL, 0x80, 0x80);
            gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_KEEP);
            gl.glDisable(GL20.GL_DEPTH_TEST);
            // The floor round the player, at about their own height.
            for (int j = Math.max(0, py - 2); j <= Math.min(SPAN - 1, py + 2); j++) {
                for (int i = Math.max(0, px - 2); i <= Math.min(SPAN - 1, px + 2); i++) {
                    int at = i + j * SPAN, x = winX + i, y = winY + j;
                    if (!open(kind[at]) || Math.abs(floor[at] - feet) > 0.5f) continue;
                    Tile t = sight.tile(x, y);
                    if (t.data != null && t.data.darkenFloor) continue;
                    float dx = x + 0.5f - p.x, dy = y + 0.5f - p.y;
                    float far = (float) Math.sqrt(dx * dx + dy * dy);
                    float alpha = 0.62f * window * Math.min(1f, Math.max(0f, 2.4f - far));
                    if (alpha <= 0.01f) continue;
                    TextureRegion look = region(t.floorTexAtlas, t.floorTex);
                    if (look == null) continue;
                    shade(level, x, y, x, y, t.floorHeight, kind[at] == SEEN);
                    quads.tile(look, x, y, x + 1, y + 1, t.floorHeight, Quads.color(shadeR, shadeG, shadeB, alpha));
                }
            }
            // And whoever stands on it.
            Array<Entity> list = level.entities;
            for (int i = 0; list != null && i < list.size; i++) {
                Entity e = list.get(i);
                if (!(e instanceof Monster) || !e.isActive || e.hidden) continue;
                if (Math.abs(e.x - p.x) > 2.5f || Math.abs(e.y - p.y) > 2.5f) continue;
                picture(level, e, 0.85f * window, false);
            }
            quads.flush();
            gl.glEnable(GL20.GL_DEPTH_TEST);
        }
        gl.glStencilMask(0xFF);
        gl.glStencilFunc(GL20.GL_ALWAYS, 0, 0xFF);
        gl.glDisable(GL20.GL_STENCIL_TEST);
    }

    private static TextureAtlas atlasOf(Entity e) {
        try {
            String name = e.spriteAtlas != null ? e.spriteAtlas : e.artType != null ? e.artType.toString() : null;
            return name == null ? null : TextureAtlas.getCachedRegion(name);
        } catch (RuntimeException unknown) {
            return null;
        }
    }

    /**
     * What makes edges read: a soft shadow on the floor along the foot of everything that stands higher, and the
     * rim of each block a shade darker where it drops away.
     */
    private void edges() {
        float w = 0.36f;
        for (int j = 1; j < SPAN - 1; j++) {
            for (int i = 1; i < SPAN - 1; i++) {
                int at = i + j * SPAN, x = winX + i, y = winY + j;
                byte k = kind[at];
                if (k == WALL) {
                    float h = top[at], hh = h + 0.008f;
                    for (int n = 0; n < 4; n++) lows[n] = drop(i + SIDE_X[n], j + SIDE_Y[n], n, k, h, foot[at], under[at]);
                    corners(x, y, h);
                    for (int n = 0; n < 4; n++) {
                        if (lows[n] <= h - 0.25f) rim(x, y, n, hh, 1f);
                    }
                    continue;
                }
                if (!open(k)) continue;
                Tile t = sight.tile(x, y);
                if (t.floorHeight > cut || (t.data != null && t.data.darkenFloor)) continue;
                // On water the shadows lie on its surface, and a bank need not be high to throw one. The game
                // gives the bed as water's floor, and draws the surface a little over where it says it is, with
                // waves on it: the shadows have to clear those.
                boolean water = t.data != null && t.data.isWater;
                float wet = water ? level(t, x + 0.5f, y + 0.5f) - t.getFloorHeight(x + 0.5f, y + 0.5f) + WAVES : 0f;
                float full = Quads.color(0f, 0f, 0f, k == SEEN ? 0.55f : 0.3f);
                for (int n = 0; n < 4; n++) {
                    int o = at + SIDE_X[n] + SIDE_Y[n] * SPAN;
                    float ex = x + 0.5f + SIDE_X[n] * 0.49f, ey = y + 0.5f + SIDE_Y[n] * 0.49f;
                    float here = level(t, ex, ey);
                    float rise, small = 1f;
                    if (open(kind[o])) {
                        Tile other = sight.tile(x + SIDE_X[n], y + SIDE_Y[n]);
                        float fall = level(other, ex + SIDE_X[n] * 0.02f, ey + SIDE_Y[n] * 0.02f) - here;
                        if (fall <= (water ? 0.2f : STEP)) {
                            // A step that is walked up without a thought: still a step, and told by a little of
                            // the same shade, the less the lower it is.
                            if (water || fall < 0.09f || (hide & 8192) != 0) continue;
                            small = fall / STEP;
                        }
                        rise = fall;
                        // Higher ground on the camera's side: its drop is turned away and cannot be seen.
                        float toward = -(SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY);
                        if ((small == 1f || (hide & 65536) == 0) && ledgeShadows && toward > 0.3f && other.floorHeight <= cut) {
                            cast(t, x, y, n, fall, wet, (k == SEEN ? 1f : 0.57f) * (small < 1f ? 0.55f + 0.45f * small : 1f));
                        }
                    } else if (kind[o] == WALL && laid[o] && stub > 0.05f) {
                        // A stub on the camera's side: its foot is out of sight behind it, so its shadow comes out from there.
                        if (ledgeShadows && top[o] > here + 0.05f) cast(t, x, y, n, top[o] - here, wet, k == SEEN ? STUB_SHADOW : STUB_SHADOW * 0.57f);
                        continue;
                    } else if (kind[o] != WALL || top[o] < here + 0.3f) {
                        continue;
                    } else {
                        rise = top[o] - here;
                    }
                    // The higher what stands there, the further out from its foot the floor is the darker for it.
                    boolean plain = (hide & 65536) == 0;
                    if ((hide & 8192) == 0) w = small < 1f ? (plain ? 0.3f : 0.24f) : Math.min(FOOT_WIDEST, 0.27f + FOOT_SPREAD * rise);
                    float tint = small == 1f ? full : Quads.color(0f, 0f, 0f, (k == SEEN ? 0.55f : 0.3f)
                            * (plain ? SMALL_STEP_LEAST + (1f - SMALL_STEP_LEAST) * small : SMALL_STEP * small));
                    // The strip's dark side lies along the edge; its corners sit on the floor, which may slope.
                    float ax, ay, bx, by, cx, cy, dx, dy;
                    switch (n) {
                        case 0: ax = x; ay = y + 1; bx = x + 1; by = y + 1; cx = x + 1; cy = y + 1 - w; dx = x; dy = y + 1 - w; break;
                        case 1: ax = x + 1; ay = y; bx = x; by = y; cx = x; cy = y + w; dx = x + 1; dy = y + w; break;
                        case 2: ax = x + 1; ay = y + 1; bx = x + 1; by = y; cx = x + 1 - w; cy = y; dx = x + 1 - w; dy = y + 1; break;
                        default: ax = x; ay = y; bx = x; by = y + 1; cx = x + w; cy = y + 1; dx = x + w; dy = y; break;
                    }
                    float lift = 0.012f + wet;
                    quads.free(fade, ax, on(t, ax, ay, x, y) + lift, ay, bx, on(t, bx, by, x, y) + lift, by,
                            cx, on(t, cx, cy, x, y) + lift, cy, dx, on(t, dx, dy, x, y) + lift, dy, tint);
                }
            }
        }
    }

    /** How much of the shadow of higher ground a stub throws, and how dark its top is away from the place it bounds. */
    private static final float STUB_SHADOW = 1f, STUB_DARK = 0.7f;

    /**
     * The top of a stub, darker the further from the place it bounds: light along the edge over the floor, and
     * going into the black of the rock behind. In quarters, so that it goes round corners evenly.
     */
    private void fadeOut(TextureRegion look, int i, int j, float h, float tint) {
        int x = winX + i, y = winY + j;
        float nw = away(i, j), ne = away(i + 1, j), se = away(i + 1, j + 1), sw = away(i, j + 1);
        float north = (nw + ne) * 0.5f, east = (ne + se) * 0.5f, south = (se + sw) * 0.5f, west = (sw + nw) * 0.5f, middle = (north + south) * 0.5f;
        quarter(look, x, y, 0f, 0f, h, tint, nw, north, middle, west);
        quarter(look, x, y, 0.5f, 0f, h, tint, north, ne, east, middle);
        quarter(look, x, y, 0.5f, 0.5f, h, tint, middle, east, se, south);
        quarter(look, x, y, 0f, 0.5f, h, tint, west, middle, south, sw);
    }

    private void quarter(TextureRegion look, int x, int y, float dx, float dy, float h, float tint, float nw, float ne, float se, float sw) {
        quads.part(look, x, y, x + dx, y + dy, x + dx + 0.5f, y + dy + 0.5f, h, tint);
        quads.tints(darker(tint, 1f - STUB_DARK * nw), darker(tint, 1f - STUB_DARK * ne), darker(tint, 1f - STUB_DARK * se), darker(tint, 1f - STUB_DARK * sw));
    }

    /** The side of a stub put last: as dark along its upper edge as the top is there, and black at its foot where it is all in rock. */
    private void fadeDown(int i, int j, int n, float tint) {
        // The two ends of its upper edge, in the order side() takes them.
        float a = away(n == 1 || n == 2 ? i + 1 : i, n == 0 || n == 2 ? j + 1 : j);
        float b = away(n == 0 || n == 2 ? i + 1 : i, n == 0 || n == 3 ? j + 1 : j);
        quads.tints(darker(tint, 1f - STUB_DARK * a), darker(tint, 1f - STUB_DARK * b), darker(tint, 1f - b), darker(tint, 1f - a));
    }

    private static float darker(float color, float part) {
        int c = Float.floatToRawIntBits(color);
        return Quads.color((c & 255) / 255f * part, (c >> 8 & 255) / 255f * part, (c >> 16 & 255) / 255f * part, 1f);
    }

    /** 0 for a corner of the window's tiles that known floor comes up to, 1 for one that is all in rock. */
    private float away(int i, int j) {
        for (int b = j - 1; b <= j; b++) {
            for (int a = i - 1; a <= i; a++) {
                if (a >= 0 && b >= 0 && a < SPAN && b < SPAN && open(kind[a + b * SPAN])) return 0f;
            }
        }
        return 1f;
    }

    /**
     * The shadow of higher ground that lies between the camera and a lower tile, on that tile. Such ground shows
     * no cliff: its drop is turned away from the camera, and without a cliff the two floors look like one. So
     * the high ground throws a shadow straight away from the camera, as if the light stood behind the viewer:
     * it comes out from under the high ground's edge, darkest there, and is the longer the higher that ground is.
     *
     * @param n the side of the tile the high ground is on
     */
    private void cast(Tile t, int x, int y, int n, float fall, float wet, float strength) {
        // This far behind the edge the low floor is hidden by the high ground: the shadow starts where it shows.
        float hidden = fall * cam.cos / Math.max(0.2f, cam.sin);
        float from = Math.max(0f, hidden - 0.06f), to = Math.min(from + 1.1f, hidden + 0.4f + 0.6f * Math.min(fall, 1.6f));
        // Under a high cliff the low ground only comes into view tiles away, and what lies there is some other
        // place: a shadow is thrown only where it lands on the same low ground it starts from.
        if (hidden > 1.4f || !sameGround(t, x, y, n, (from + to) * 0.5f, wet)) return;
        float tint = Quads.color(0f, 0f, 0f, 0.6f * strength), lift = 0.013f + wet;
        // The two ends of the edge, and the edge moved away from the camera: every edge is moved the same way,
        // so the shadows of the edges of a bank join up into one.
        float ax, ay, bx, by;
        switch (n) {
            case 0: ax = x; ay = y + 1; bx = x + 1; by = y + 1; break;
            case 1: ax = x + 1; ay = y; bx = x; by = y; break;
            case 2: ax = x + 1; ay = y + 1; bx = x + 1; by = y; break;
            default: ax = x; ay = y; bx = x; by = y + 1; break;
        }
        float fx = cam.upX * from, fy = cam.upY * from;
        // Twice, the second half as long: dark and plain to see by the edge, and with a long soft end.
        for (int pass = 0; pass < 2; pass++) {
            float reach = pass == 0 ? to : from + (to - from) * 0.5f, tx = cam.upX * reach, ty = cam.upY * reach;
            quads.free(fade, ax + fx, on(t, ax + fx, ay + fy, x, y) + lift, ay + fy,
                    bx + fx, on(t, bx + fx, by + fy, x, y) + lift, by + fy,
                    bx + tx, on(t, bx + tx, by + ty, x, y) + lift, by + ty,
                    ax + tx, on(t, ax + tx, ay + ty, x, y) + lift, ay + ty, tint);
        }
    }

    /** Parts of the picture left out, to see what each one adds, while testing: 1 land above the cut, 2 bridges,
     *  4 the shade on remembered places, 8 the black over unseen places, 16 the marks on edges, 32 the dusk on
     *  low ground, 64 the shade on walls, 128 the lift on floors. And to compare with how they were drawn before:
     *  512 low chambers with their lids, 1024 faces evenly shaded, 2048 the dusk no deeper on the first step and
     *  not on walls, 4096 no light on brinks, 8192 foot shadows all one width and none at small steps, 16384
     *  all the rock that is known in the cut's colour, not only that of the place the player is in, 32768 the
     *  tops of rock in one flat grey and not in their walls' stone, 65536 ramps not shaded as steps, low steps
     *  with the faint shade they had and no lit brink, and the floor to walk on equally light at every height,
     *  131072 rock with floor before it and behind laid flat like any with floor behind, no flanks to ramps
     *  beside rock laid flat, and a block's sides in the wall's one look and not each side's own, 262144 a
     *  block's sides as dark as the room is, and the dark's own sides black over the banks the game has drawn,
     *  524288 the rock of remembered places black, not dim, 1048576 a block's sides in the upper part of
     *  their look and not where the game would lay it, 2097152 rock with only a place not yet seen before it
     *  laid flat and its face into that place blacked out, 4194304 a jumpable ledge as an amber line and decks
     *  above the cut as amber panes with planks drawn on them, 8388608 no sides to a corner-cut tile's wall
     *  half where the rock beside it is drawn lower, 16777216 trees left cut off at the cut, as the game has them. */
    static int hide;

    /** Whether higher ground throws its shadow on lower ground behind it: off only to compare, while testing. */
    static boolean ledgeShadows = true;

    /** Whether the ground that far behind the side n of a tile, as the camera looks, is ground level with that tile. */
    private boolean sameGround(Tile t, int x, int y, int n, float far, float wet) {
        float px = x + 0.5f + SIDE_X[n] * 0.5f + cam.upX * far, py = y + 0.5f + SIDE_Y[n] * 0.5f + cam.upY * far;
        int tx = (int) Math.floor(px), ty = (int) Math.floor(py);
        if (tx == x && ty == y) return true;
        int i = tx - winX, j = ty - winY;
        if (i < 0 || j < 0 || i >= SPAN || j >= SPAN || !open(kind[i + j * SPAN])) return false;
        Tile there = sight.tile(tx, ty);
        return Math.abs(level(there, px, py) - level(t, x + 0.5f, y + 0.5f)) < 0.2f;
    }

    /**
     * Shade on the walls the game has drawn, by which way each one faces: the ones turned to the right of the
     * picture darker than the ones turned to its left, as if the light came from the upper left, and all of them
     * darker than floor. The game lights a wall and the floor at its foot alike, and where they wear the same
     * stone there is nothing to tell a wall from a floor by. Only the walls on the far side of a place face
     * the camera.
     */
    private void faces() {
        for (int j = 1; j < SPAN - 1; j++) {
            for (int i = 1; i < SPAN - 1; i++) {
                int at = i + j * SPAN;
                byte k = kind[at];
                if (!open(k)) continue;
                int x = winX + i, y = winY + j;
                Tile t = sight.tile(x, y);
                if (t.floorHeight > cut || (t.data != null && t.data.darkenFloor)) continue;
                float low = t.getMinFloorHeight();
                // The dusk on low ground goes up the walls round it, thinning out to nothing at the height the
                // player stands at: a pit is dark from its brink down, not a dark floor between light walls.
                float brink = cam.head - 0.5f - DEPTH_FROM, ground = level(t, x + 0.5f, y + 0.5f);
                float dusk = (hide & (32 | 2048)) != 0 || Float.isNaN(brink) || t.data == null || t.data.isLava
                        || brink <= ground || inLane(x, y) ? 0f
                        : (tints ? dusk(brink + DEPTH_FROM - ground) : Math.min(DEPTH_DEEPEST, DEPTH_FIRST + (brink - ground) * DEPTH_RATE)) * (k == SEEN ? 1f : 0.7f);
                for (int n = 0; n < 4; n++) {
                    if (SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY < 0.15f) continue;
                    float top = Math.min(faceTop(x, y, n, t, true), cut);
                    if (dusk > 0f) {
                        float to = Math.min(top, brink);
                        if (to > low + 0.02f) {
                            side(white, x, y, n, to, low, Quads.color(0.01f, 0.03f, 0.09f, dusk * (brink - to) / (brink - low)), -0.007f);
                            quads.lower(Quads.color(0.01f, 0.03f, 0.09f, dusk));
                        }
                    }
                    float across = -(SIDE_X[n] * cam.rightX + SIDE_Y[n] * cam.rightY);
                    float seen = k == SEEN ? 1f : 0.6f, shade = (((hide & 1024) != 0 ? FACE_SHADE : FACE_DEEP) + FACE_TURN * across) * seen;
                    float tint = Quads.color(0f, 0f, 0.02f, shade);
                    int nx = x + SIDE_X[n], ny = y + SIDE_Y[n];
                    Tile other = sight.solid(nx, ny) ? null : sight.tile(nx, ny);
                    if (other == null) {
                        if (top > low) face(x, y, n, top, low, shade, seen);
                        continue;
                    }
                    // Open beside it: the step up to its floor, and the rock over its ceiling if that is lower.
                    float step = Math.min(other.getMaxFloorHeight(), top);
                    if (t.getMaxFloorHeight() - low > 0.001f || other.getMaxFloorHeight() - other.getMinFloorHeight() > 0.001f) {
                        // Sloping ground on one side or both: the step is whatever is between the two along
                        // their edge, and where they run on into each other, as on a hillside, there is none.
                        rise(x, y, n, t, other, top, shade, seen);
                    } else if (step > low + 0.05f) {
                        face(x, y, n, step, low, shade, seen);
                    }
                    float lintel = Math.max(other.ceilHeight, step);
                    // Built without the rock over low ways, there is that rock only over a lower storey.
                    boolean rock = shape == null || !shape.raised(nx, ny);
                    if (rock && lintel < top - 0.05f) side(white, x, y, n, top, lintel, tint, -0.006f);
                }
            }
        }
    }

    private static final float FACE_SHADE = 0.24f, FACE_TURN = 0.14f;
    /** The shade on a face: tops are the lightest things, and what stands up from them a plain step darker. */
    private static final float FACE_DEEP = 0.34f;

    /**
     * The shade on a face that stands on a floor, from high down to that floor: as given at its top, and darker
     * again towards its foot, where the floor keeps the light off it. A low step is all foot, and so the darkest:
     * the smaller the rise, the more it needs telling.
     */
    private void face(int x, int y, int n, float high, float low, float shade, float seen) {
        float upper = Quads.color(0f, 0f, 0.02f, shade);
        if ((hide & 1024) != 0) {
            side(white, x, y, n, high, low, upper, -0.006f);
            return;
        }
        float knee = Math.min(high, low + FOOT_REACH);
        if (high > knee) side(white, x, y, n, high, knee, upper, -0.006f);
        float atKnee = shade + FOOT_SHADE * seen * (1f - (knee - low) / FOOT_REACH);
        side(white, x, y, n, knee, low, Quads.color(0f, 0f, 0.02f, atKnee), -0.006f);
        quads.lower(Quads.color(0f, 0f, 0.02f, shade + FOOT_SHADE * seen));
    }

    /**
     * As {@link #face}, for the step up from sloping ground or to it: from this tile's floor up to the other's
     * at each end of the edge they share, so it is as high at each end as the step really is there, and
     * nothing at all where the two floors meet. Taken from the lowest of the one floor to the highest of the
     * other it would stand up out of a hillside, a dark patch over ground that has no step in it.
     */
    private void rise(int x, int y, int n, Tile t, Tile other, float top, float shade, float seen) {
        int nx = x + SIDE_X[n], ny = y + SIDE_Y[n];
        float ax = n == 0 || n == 3 ? x : x + 1, ay = n == 0 || n == 2 ? y + 1 : y;
        float bx = n == 0 || n == 2 ? x + 1 : x, by = n == 0 || n == 3 ? y + 1 : y;
        float la = on(t, ax, ay, x, y), lb = on(t, bx, by, x, y);
        float ha = Math.max(la, Math.min(top, on(other, ax, ay, nx, ny))), hb = Math.max(lb, Math.min(top, on(other, bx, by, nx, ny)));
        if (Math.max(ha - la, hb - lb) <= 0.05f) return;
        float ox = SIDE_X[n] * -0.006f, oy = SIDE_Y[n] * -0.006f;
        float foot = Quads.color(0f, 0f, 0.02f, shade + FOOT_SHADE * seen);
        quads.free(white, ax + ox, ha, ay + oy, bx + ox, hb, by + oy, bx + ox, lb, by + oy, ax + ox, la, ay + oy, foot);
        quads.tints(Quads.color(0f, 0f, 0.02f, shade + FOOT_SHADE * seen * (1f - Math.min(1f, (ha - la) / FOOT_REACH))),
                Quads.color(0f, 0f, 0.02f, shade + FOOT_SHADE * seen * (1f - Math.min(1f, (hb - lb) / FOOT_REACH))), foot, foot);
    }

    /** How far up from its foot a face is darker than the rest of it, and by how much at the foot itself. */
    private static final float FOOT_REACH = 1.1f, FOOT_SHADE = 0.3f;

    /**
     * A blue dusk on ground that lies under the level the player stands on, the deeper the darker, up to a limit:
     * the higher, the lighter, as maps have it. A step down is told by its edge; this is for the pit and the
     * lower storey.
     */
    private void depths() {
        float feet = cam.head - 0.5f;
        if (Float.isNaN(feet)) return;
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN;
                byte k = kind[at];
                if (!open(k)) continue;
                int x = winX + i, y = winY + j;
                Tile t = sight.tile(x, y);
                if (t.floorHeight > cut || t.data == null || t.data.darkenFloor || t.data.isLava) continue;
                float deep = feet - level(t, x + 0.5f, y + 0.5f) - DEPTH_FROM;
                // Not on a way down that can be walked: that is the player's own ground, not a pit.
                if (deep <= 0f || inLane(x, y)) continue;
                // The first step down is the biggest: one level under is plainly under, and the rest only deeper.
                float alpha = ((hide & 2048) != 0 ? Math.min(DEPTH_MOST, 0.05f + deep * 0.13f)
                        : Math.min(DEPTH_DEEPEST, DEPTH_FIRST + deep * DEPTH_RATE)) * (k == SEEN ? 1f : 0.7f);
                float lift = 0.011f + (t.data.isWater ? level(t, x + 0.5f, y + 0.5f) - t.getFloorHeight(x + 0.5f, y + 0.5f) + WAVES : 0f);
                quads.free(white, x, on(t, x, y, x, y) + lift, y, x + 1, on(t, x + 1, y, x, y) + lift, y,
                        x + 1, on(t, x + 1, y + 1, x, y) + lift, y + 1, x, on(t, x, y + 1, x, y) + lift, y + 1,
                        Quads.color(0.01f, 0.03f, 0.09f, alpha));
            }
        }
    }

    /**
     * What ground at another height than the player's is multiplied by: one storey under, two, and deeper, then
     * a ledge over and higher ground. In plain steps, not by degrees: what is to be told at a glance is "below
     * me", "with me" or "above me", and two heights that differ only a little in shade look like one.
     */
    private static final float[][] TIERS = {{0.64f, 0.75f, 0.95f}, {0.46f, 0.58f, 0.82f}, {0.32f, 0.42f, 0.64f}, {1.4f, 1.24f, 0.94f}, {1.75f, 1.47f, 1f}};
    /** How far under or over the player's feet each of those starts, and over how much height it comes in. */
    private static final float[] TIER_FROM = {0.45f, 1.3f, 2.4f, 0.45f, 1.25f};
    private static final float TIER_SOFT = 0.12f;
    /** How much of it ground gets that the player can walk to, lower and higher: that has its own light, and is never a pit. */
    private static final float LANE_UNDER = 0.5f, LANE_OVER = 0.8f;

    private static float into(int tier, float by) {
        return Math.max(0f, Math.min(1f, (by - TIER_FROM[tier]) / TIER_SOFT));
    }

    /** The tint for ground so far over the player's feet (or under, less than nothing), and how much of it. */
    private static float tier(float over, float part) {
        tierOf(over);
        return Quads.color((1f + (tiered[0] - 1f) * part) * 0.5f, (1f + (tiered[1] - 1f) * part) * 0.5f, (1f + (tiered[2] - 1f) * part) * 0.5f, 1f);
    }

    private static final float[] tiered = new float[3];

    /** Sets tiered to what light is multiplied by so far over the player's feet. */
    private static void tierOf(float over) {
        int from = over < 0f ? 0 : 3, to = over < 0f ? 3 : 5;
        float r = 1f, g = 1f, b = 1f, by = Math.abs(over);
        for (int n = from; n < to; n++) {
            float in = into(n, by);
            r += (TIERS[n][0] - r) * in;
            g += (TIERS[n][1] - g) * in;
            b += (TIERS[n][2] - b) * in;
        }
        tiered[0] = r;
        tiered[1] = g;
        tiered[2] = b;
    }

    /** How dark the walls round ground so far under the player's feet are at their foot, to go with its tint. */
    private static float dusk(float under) {
        float left = 1f;
        for (int n = 0; n < 3; n++) left += ((TIERS[n][0] + TIERS[n][1] + TIERS[n][2]) / 3f - left) * into(n, under);
        return 1f - left;
    }

    private void tiers() {
        float feet = cam.head - 0.5f;
        if (Float.isNaN(feet)) return;
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN;
                byte k = kind[at];
                if (!open(k)) continue;
                int x = winX + i, y = winY + j;
                Tile t = sight.tile(x, y);
                if (t.floorHeight > cut || t.data == null || t.data.darkenFloor || t.data.isLava) continue;
                float wet = t.data.isWater ? level(t, x + 0.5f, y + 0.5f) - t.getFloorHeight(x + 0.5f, y + 0.5f) : 0f;
                float nw = on(t, x, y, x, y), ne = on(t, x + 1, y, x, y), se = on(t, x + 1, y + 1, x, y), sw = on(t, x, y + 1, x, y);
                float most = Math.max(Math.max(nw, ne), Math.max(se, sw)) + wet - feet, least = Math.min(Math.min(nw, ne), Math.min(se, sw)) + wet - feet;
                // Water is blue whatever it lies at: warmed it would be mud.
                if (least >= -TIER_FROM[0] && (most <= TIER_FROM[3] || wet > 0f)) continue;
                float part = (k == SEEN ? 1f : 0.7f) * (!inLane(x, y) ? 1f : least < -TIER_FROM[0] ? LANE_UNDER : LANE_OVER), lift = 0.011f + (wet > 0f ? wet + WAVES : 0f);
                float over = wet - feet;
                quads.free(white, x, nw + lift, y, x + 1, ne + lift, y, x + 1, se + lift, y + 1, x, sw + lift, y + 1, 0f);
                quads.tints(tier(nw + over, part), tier(ne + over, part), tier(se + over, part), tier(sw + over, part));
            }
        }
    }

    /**
     * A ramp that runs straight up along the tiles is a flight of steps in this game, with a floor's look laid
     * on it: from above that is a floor like any other. So it is shaded as the steps it stands for: across the
     * way up, in as many bands as it has steps, each clear at its lower edge, where the step's nose is, and
     * darker towards the foot of the next step up. No lines: where one band ends dark and the next starts
     * clear is the edge of a step.
     */
    private void stairs() {
        float lift = 0.013f;
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN;
                if (!open(kind[at])) continue;
                int x = winX + i, y = winY + j;
                Tile t = sight.tile(x, y);
                if (t.floorHeight > cut || t.data == null || t.data.darkenFloor || t.data.isWater || t.data.isLava) continue;
                float nw = on(t, x, y, x, y), ne = on(t, x + 1, y, x, y), se = on(t, x + 1, y + 1, x, y), sw = on(t, x, y + 1, x, y);
                boolean alongX = Math.abs(nw - sw) < 0.02f && Math.abs(ne - se) < 0.02f && Math.abs(ne - nw) >= STAIR_LEAST;
                boolean alongY = Math.abs(nw - ne) < 0.02f && Math.abs(sw - se) < 0.02f && Math.abs(sw - nw) >= STAIR_LEAST;
                if (alongX == alongY) continue;
                float rise = alongX ? ne - nw : sw - nw;
                int steps = Math.max(3, Math.min(6, Math.round(Math.abs(rise) * STAIR_STEPS)));
                float dark = Quads.color(0f, 0f, 0.02f, stairShade * (kind[at] == SEEN ? 1f : 0.6f)), clear = Quads.color(0f, 0f, 0.02f, 0f);
                for (int k = 0; k < steps; k++) {
                    // From the low end up: where this step's nose is, and where the next one's foot.
                    float a = (float) k / steps, b = (float) (k + 1) / steps;
                    if (rise < 0f) {
                        a = 1f - a;
                        b = 1f - b;
                    }
                    if (alongX) {
                        quads.graded(white, x + b, on(t, x + b, y, x, y) + lift, y, x + b, on(t, x + b, y + 1, x, y) + lift, y + 1,
                                x + a, on(t, x + a, y + 1, x, y) + lift, y + 1, x + a, on(t, x + a, y, x, y) + lift, y, dark, clear);
                    } else {
                        quads.graded(white, x, on(t, x, y + b, x, y) + lift, y + b, x + 1, on(t, x + 1, y + b, x, y) + lift, y + b,
                                x + 1, on(t, x + 1, y + a, x, y) + lift, y + a, x, on(t, x, y + a, x, y) + lift, y + a, dark, clear);
                    }
                }
            }
        }
    }

    /** The least a tile must rise to be taken for steps, how many steps there are to a tile of height, and how dark the foot of each. */
    private static final float STAIR_LEAST = 0.2f, STAIR_STEPS = 16f;
    static float stairShade = 0.42f;

    private static final float DEPTH_FROM = 0.45f, DEPTH_MOST = 0.36f;
    /** The dusk on ground one step under the player's, how much more for each tile deeper, and the most there is. */
    private static final float DEPTH_FIRST = 0.2f, DEPTH_RATE = 0.09f, DEPTH_DEEPEST = 0.52f;

    /**
     * The floor in sight that the player can walk to from where they stand, a little brighter than the game lit
     * it: the ground to walk on is the lightest thing in the picture after who walks on it. Floor that takes a
     * jump or a drop to get to is left as the game lit it, and so are the walls.
     */
    private void floors() {
        float feet = cam.head - 0.5f;
        if (Float.isNaN(feet)) return;
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN;
                if (kind[at] != SEEN) continue;
                int x = winX + i, y = winY + j;
                Tile t = sight.tile(x, y);
                if (t.floorHeight > cut || t.data == null || t.data.darkenFloor || t.data.isWater || t.data.isLava) continue;
                if (!inLane(x, y)) continue;
                float lift = 0.01f;
                float nw = on(t, x, y, x, y), ne = on(t, x + 1, y, x, y), se = on(t, x + 1, y + 1, x, y), sw = on(t, x, y + 1, x, y);
                quads.free(white, x, nw + lift, y, x + 1, ne + lift, y, x + 1, se + lift, y + 1, x, sw + lift, y + 1, gain(nw - feet));
                if (nw != ne || nw != se || nw != sw) quads.tints(gain(nw - feet), gain(ne - feet), gain(se - feet), gain(sw - feet));
            }
        }
    }

    private static final float FLOOR_GAIN = 0.26f;

    /** The light added to floor the player can walk to that lies this much over where they stand. */
    private static float gain(float over) {
        float g = gainOf(over);
        return Quads.color(g, g, g, 1f);
    }

    private static float gainOf(float over) {
        return (hide & 65536) != 0 ? FLOOR_GAIN : Math.max(FLOOR_LEAST, Math.min(FLOOR_MOST, FLOOR_GAIN + over * TIER));
    }

    /** The shadow at the foot of what stands higher: how much wider for each tile of its height, and the widest;
     *  and how much of that shadow a step low enough to walk up gets. */
    private static final float FOOT_SPREAD = 0.2f, FOOT_WIDEST = 0.6f, SMALL_STEP = 0.6f;
    /** How much of that shadow the lowest step there is gets: a flight of steps is told step by step. */
    private static final float SMALL_STEP_LEAST = 0.45f;
    /**
     * How much lighter or darker the floor to walk on is for each tile it lies higher or lower than the player
     * stands, and the least and the most of its light: each step of a flight is a shade of its own, the
     * higher the lighter.
     */
    private static final float TIER = 0.5f, FLOOR_LEAST = 0.03f, FLOOR_MOST = 0.42f;

    /**
     * Light along the far edge of ground that drops away behind it, as the camera looks. Such a drop shows no
     * face, and the shadow it throws on the ground below has nothing to stand against if the edge over it is dark
     * as well: so the edge is the lighter for it, most at the brink and not at all a third of a tile in, as the
     * shoulder of a worn stone catches the light. The higher the drop, the more.
     */
    private void lips() {
        for (int j = 1; j < SPAN - 1; j++) {
            for (int i = 1; i < SPAN - 1; i++) {
                int at = i + j * SPAN;
                if (kind[at] != SEEN) continue;
                int x = winX + i, y = winY + j;
                Tile t = sight.tile(x, y);
                if (t.floorHeight > cut || t.data == null || t.data.darkenFloor || t.data.isWater || t.data.isLava) continue;
                for (int n = 0; n < 4; n++) {
                    // Only the sides turned away from the camera.
                    if (SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY < 0.3f) continue;
                    int o = at + SIDE_X[n] + SIDE_Y[n] * SPAN;
                    if (!open(kind[o])) continue;
                    Tile other = sight.tile(x + SIDE_X[n], y + SIDE_Y[n]);
                    float ex = x + 0.5f + SIDE_X[n] * 0.49f, ey = y + 0.5f + SIDE_Y[n] * 0.49f;
                    float fall = level(t, ex, ey) - level(other, ex + SIDE_X[n] * 0.02f, ey + SIDE_Y[n] * 0.02f);
                    // A step low enough to walk down has its brink lit too, less, and less far in.
                    boolean low = fall <= STEP;
                    if (low && (fall < 0.09f || (hide & 65536) != 0 || (other.data != null && other.data.isWater))) continue;
                    float g = Math.min(LIP_MOST, LIP_GAIN + 0.12f * fall) * (low ? 0.45f + 0.4f * fall / STEP : 1f), w = low ? LIP * 0.6f : LIP;
                    float edge = Quads.color(g, g * 0.94f, g * 0.8f, 1f), none = Quads.color(0f, 0f, 0f, 1f), lift = 0.012f;
                    float ax, ay, bx, by, cx, cy, dx, dy;
                    switch (n) {
                        case 0: ax = x; ay = y + 1; bx = x + 1; by = y + 1; cx = x + 1; cy = y + 1 - w; dx = x; dy = y + 1 - w; break;
                        case 1: ax = x + 1; ay = y; bx = x; by = y; cx = x; cy = y + w; dx = x + 1; dy = y + w; break;
                        case 2: ax = x + 1; ay = y + 1; bx = x + 1; by = y; cx = x + 1 - w; cy = y; dx = x + 1 - w; dy = y + 1; break;
                        default: ax = x; ay = y; bx = x; by = y + 1; cx = x + w; cy = y + 1; dx = x + w; dy = y; break;
                    }
                    quads.graded(white, ax, on(t, ax, ay, x, y) + lift, ay, bx, on(t, bx, by, x, y) + lift, by,
                            cx, on(t, cx, cy, x, y) + lift, cy, dx, on(t, dx, dy, x, y) + lift, dy, edge, none);
                }
            }
        }
    }

    /** How far in from the brink the light on it reaches, how much it is, and the most for the highest drops. */
    private static final float LIP = 0.36f, LIP_GAIN = 0.3f, LIP_MOST = 0.6f;

    /** How far over a water tile's level the top of the waves the game draws on it is. */
    private static final float WAVES = 0.06f;

    private final float[] lows = new float[4];

    /** How wide the darkened rim of a block's top is, and how much of its light each of its two steps takes. */
    private static final float RIM = 0.17f, RIM_SHADE = 0.24f;

    /**
     * The rim of a tile's top on its side n, at that height: the top's own look, a shade darker in a band along
     * the edge and a shade darker again in the outer half of the band. No line is drawn: the stone or the grass
     * shows through, as on a worn or bevelled edge.
     */
    private void rim(int x, int y, int n, float h, float strength) {
        float shade = Quads.color(0f, 0f, 0f, RIM_SHADE * strength);
        for (int step = 0; step < 2; step++) {
            float w = step == 0 ? RIM : RIM * 0.45f;
            switch (n) {
                case 0: quads.tile(white, x, y + 1 - w, x + 1, y + 1, h, shade); break;
                case 1: quads.tile(white, x, y, x + 1, y + w, h, shade); break;
                case 2: quads.tile(white, x + 1 - w, y, x + 1, y + 1, h, shade); break;
                default: quads.tile(white, x, y, x + w, y + 1, h, shade); break;
            }
        }
    }

    /**
     * The two faces that meet at each corner of a block that stands free on both sides, a shade darker in a band
     * down the corner: the same as the rim of its top, turned down the side.
     */
    private void corners(int x, int y, float h) {
        float e = RIM * 0.6f, out = 0.004f;
        float post = Quads.color(0f, 0f, 0f, RIM_SHADE);
        for (int q = 0; q < 4; q++) {
            int ns = q < 2 ? 0 : 1, ew = (q & 1) == 0 ? 2 : 3; // south or north, with east or west
            if (lows[ns] > h - 0.25f || lows[ew] > h - 0.25f) continue;
            float px = ew == 2 ? x + 1 : x, py = ns == 0 ? y + 1 : y;
            float ix = ew == 2 ? -1f : 1f, iy = ns == 0 ? -1f : 1f; // inwards from the corner
            float fy = py - iy * out, fx = px - ix * out;
            quads.free(white, px, h, fy, px + ix * e, h, fy, px + ix * e, lows[ns], fy, px, lows[ns], fy, post);
            quads.free(white, fx, h, py, fx, h, py + iy * e, fx, lows[ew], py + iy * e, fx, lows[ew], py, post);
        }
    }

    /** The floor of the tile at tx, ty under a point on (or on the edge of) it. */
    private static float on(Tile t, float px, float py, int tx, int ty) {
        return t.getFloorHeight(Math.min(tx + 0.999f, Math.max(tx + 0.001f, px)), Math.min(ty + 0.999f, Math.max(ty + 0.001f, py)));
    }

    /** Dark along its top edge, clear along its bottom. */
    private static TextureRegion makeFade() {
        int size = 16;
        Pixmap pixels = new Pixmap(4, size, Pixmap.Format.RGBA8888);
        pixels.setBlending(Pixmap.Blending.None);
        for (int y = 0; y < size; y++) {
            float a = 1f - (y + 0.5f) / size;
            for (int x = 0; x < 4; x++) pixels.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a * a));
        }
        Texture texture = new Texture(pixels);
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pixels.dispose();
        return new TextureRegion(texture, 1, 0, 2, size);
    }

    /**
     * A rim along every edge of open floor that drops, to its neighbour, by more than the player can walk back
     * up: amber where a jump gets them up, darkened where nothing does. No rim: just walk. There is no jumping
     * out of water, so a bank too high to wade out onto is one that nothing gets them up.
     */
    private void rims() {
        for (int j = 1; j < SPAN - 1; j++) {
            for (int i = 1; i < SPAN - 1; i++) {
                int at = i + j * SPAN;
                if (!open(kind[at])) continue;
                int x = winX + i, y = winY + j;
                Tile t = sight.tile(x, y);
                if (t.data != null && t.data.darkenFloor) continue;
                float fade = kind[at] == SEEN ? 1f : 0.4f;
                for (int n = 0; n < 4; n++) {
                    int o = at + SIDE_X[n] + SIDE_Y[n] * SPAN;
                    if (!open(kind[o])) continue;
                    Tile other = sight.tile(x + SIDE_X[n], y + SIDE_Y[n]);
                    // Both floors where they meet: floors slope.
                    float ex = x + 0.5f + SIDE_X[n] * 0.49f, ey = y + 0.5f + SIDE_Y[n] * 0.49f;
                    float here = level(t, ex, ey);
                    float there = level(other, ex + SIDE_X[n] * 0.02f, ey + SIDE_Y[n] * 0.02f);
                    float fall = here - there;
                    if (fall <= STEP || here > cut) continue;
                    float w = 0.06f, h = here + 0.015f;
                    if (fall > JUMP || (other.data != null && other.data.isWater)) {
                        // Turned away from the camera the brink is lit, not darkened: see lips().
                        boolean lit = shading && (hide & 4096) == 0 && kind[at] == SEEN && t.data != null && !t.data.isWater && !t.data.isLava
                                && SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY >= 0.3f;
                        if (!lit) rim(x, y, n, h, fade);
                        continue;
                    }
                    // With the terrain shading off there is no warmth on the brink (see ledges()): the line stands in for it.
                    if ((hide & 4194304) != 0 || !shading || (hide & 128) != 0) {
                        float line = Quads.color(1f, 0.72f, 0.2f, 0.8f * fade);
                        switch (n) {
                            case 0: quads.tile(white, x, y + 1 - w, x + 1, y + 1, h, line); break;
                            case 1: quads.tile(white, x, y, x + 1, y + w, h, line); break;
                            case 2: quads.tile(white, x + 1 - w, y, x + 1, y + 1, h, line); break;
                            default: quads.tile(white, x, y, x + w, y + 1, h, line); break;
                        }
                    }
                }
            }
        }
    }

    /**
     * A ledge the player can jump up, told without a line: the stone of its brink is the warmer and lighter for
     * it, most at the edge and not at all a third of a tile in, and so is the top of the face under it, as an
     * edge worn by feet catches the torchlight. It is laid on as light, so the stone shows as it is, only
     * brighter: a line is a mark on the picture, this is still the floor. The same edges as {@link #rims}.
     */
    private void ledges() {
        if ((hide & 4194304) != 0) return;
        for (int j = 1; j < SPAN - 1; j++) {
            for (int i = 1; i < SPAN - 1; i++) {
                int at = i + j * SPAN;
                if (!open(kind[at])) continue;
                int x = winX + i, y = winY + j;
                Tile t = sight.tile(x, y);
                if (t.data != null && t.data.darkenFloor) continue;
                float g = LEDGE_GLOW * (kind[at] == SEEN ? 1f : 0.4f);
                float warm = Quads.color(g, g * 0.66f, g * 0.2f, 1f), none = Quads.color(0f, 0f, 0f, 1f);
                for (int n = 0; n < 4; n++) {
                    int o = at + SIDE_X[n] + SIDE_Y[n] * SPAN;
                    if (!open(kind[o])) continue;
                    Tile other = sight.tile(x + SIDE_X[n], y + SIDE_Y[n]);
                    float ex = x + 0.5f + SIDE_X[n] * 0.49f, ey = y + 0.5f + SIDE_Y[n] * 0.49f;
                    float here = level(t, ex, ey);
                    float there = level(other, ex + SIDE_X[n] * 0.02f, ey + SIDE_Y[n] * 0.02f);
                    float fall = here - there;
                    if (fall <= STEP || here > cut || fall > JUMP || (other.data != null && other.data.isWater)) continue;
                    float w = LEDGE;
                    float ax, ay, bx, by, cx, cy, dx, dy;
                    switch (n) {
                        case 0: ax = x; ay = y + 1; bx = x + 1; by = y + 1; cx = x + 1; cy = y + 1 - w; dx = x; dy = y + 1 - w; break;
                        case 1: ax = x + 1; ay = y; bx = x; by = y; cx = x; cy = y + w; dx = x + 1; dy = y + w; break;
                        case 2: ax = x + 1; ay = y + 1; bx = x + 1; by = y; cx = x + 1 - w; cy = y; dx = x + 1 - w; dy = y + 1; break;
                        default: ax = x; ay = y; bx = x; by = y + 1; cx = x + w; cy = y + 1; dx = x + w; dy = y; break;
                    }
                    quads.graded(white, ax, on(t, ax, ay, x, y) + 0.015f, ay, bx, on(t, bx, by, x, y) + 0.015f, by,
                            cx, on(t, cx, cy, x, y) + 0.015f, cy, dx, on(t, dx, dy, x, y) + 0.015f, dy, warm, none);
                    if (SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY < -0.15f) {
                        side(white, x, y, n, here, Math.max(there, here - 0.3f), Quads.color(g * 0.8f, g * 0.53f, g * 0.16f, 1f), 0.008f);
                        quads.lower(none);
                    }
                }
            }
        }
    }

    /** How far in from a brink the player can jump up to its warmth reaches, and how much lighter the edge itself is. */
    private static final float LEDGE = 0.32f, LEDGE_GLOW = 0.85f;

    /** The height of a tile's floor at a place on it; of water, its surface (the game gives the bed, 0.4 under it). */
    private static float level(Tile t, float x, float y) {
        float h = t.getFloorHeight(x, y);
        return t.data != null && t.data.isWater ? h + 0.4f : h;
    }

    /** A soft dark spot on the ground under the player and under each monster in sight: where they stand, and how high. */
    private void shadows(Level level, Player p) {
        // On a bridge the player's shadow lies on the bridge, not on the ground under it.
        if (p.isOnEntity && p.z - 0.48f <= cut) quads.tile(blob, p.x - 0.3f, p.y - 0.3f, p.x + 0.3f, p.y + 0.3f, p.z - 0.48f, Quads.color(0f, 0f, 0f, 0.55f));
        else spot(p.x, p.y, p.z - 0.5f, 0.3f, 0.55f);
        Array<Entity> list = level.entities;
        if (list == null) return;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            boolean shot = e instanceof Projectile;
            if (!(e instanceof Monster || shot || e instanceof Item) || !e.isActive || e.hidden) continue;
            if (Math.abs(e.x - p.x) > REACH - 1 || Math.abs(e.y - p.y) > REACH - 1) continue;
            if (!sight.visible((int) Math.floor(e.x), (int) Math.floor(e.y))) continue;
            // Something small in the air is told from something small lying on the ground by its shadow alone: that
            // is larger than the thing itself would have, and darker.
            boolean small = shot || e instanceof Item;
            // At rest over the floor it lies on a table or a shelf, and not in the air.
            if (small && !shot && Math.abs(e.xa) + Math.abs(e.ya) + Math.abs(e.za) < 0.002f) continue;
            boolean ours = figures && !small && veil != null && !veil.broken;
            // Theirs is all that ties a monster to the ground: wide enough to show on all sides of its feet.
            float alpha = small ? 0.85f : ours ? 0.75f : 0.5f, feet = e.z - 0.5f;
            if (!ours && e.shadowType != Entity.ShadowType.NONE && Options.instance != null && Options.instance.shadowsEnabled) {
                // The game gives it a shadow of its own, but one that goes no further down than the thing is
                // wide or so: high in the air it has none. This one comes in as that one is left behind.
                Tile t = sight.tile((int) Math.floor(e.x), (int) Math.floor(e.y));
                if (t == null) continue;
                alpha *= Math.max(0f, Math.min(1f, (feet - level(t, e.x, e.y) - e.collision.x) / 0.2f));
            }
            if (alpha > 0.01f) spot(e.x, e.y, feet, small ? 0.27f : Math.max(ours ? 0.3f : 0.2f, e.collision.x * (ours ? 1.5f : 1.1f)), alpha);
        }
    }

    /** The height over the ground at which a shadow is at its smallest and faintest, and how much of each is left there. */
    private static final float SHADOW_HIGH = 2f, SHADOW_SMALL = 0.55f, SHADOW_FAINT = 0.5f;
    private final float[] pinned = new float[8];

    /**
     * The soft shadow of what is over x, y with its feet at that height: straight under it, and the smaller and
     * fainter the higher it is, which is what says how high that is. Each tile it falls on has its own part of it
     * at its own height, so it bends over a brink and steps down with the ground.
     */
    private void spot(float x, float y, float feet, float radius, float alpha) {
        Tile under = sight.tile((int) Math.floor(x), (int) Math.floor(y));
        if (under == null) return;
        float up = Math.max(0f, Math.min(1f, (feet - level(under, x, y)) / SHADOW_HIGH));
        radius *= 1f - (1f - SHADOW_SMALL) * up;
        float u = blob.getU(), du = blob.getU2() - u, v = blob.getV(), dv = blob.getV2() - v, wide = radius * 2f;
        for (int ty = (int) Math.floor(y - radius); ty <= (int) Math.floor(y + radius); ty++) {
            for (int tx = (int) Math.floor(x - radius); tx <= (int) Math.floor(x + radius); tx++) {
                int i = tx - winX, j = ty - winY;
                if (i < 0 || j < 0 || i >= SPAN || j >= SPAN || !open(kind[i + j * SPAN])) continue;
                Tile t = sight.tile(tx, ty);
                if (t == null || (t.data != null && t.data.darkenFloor)) continue;
                float x0 = Math.max(tx, x - radius), x1 = Math.min(tx + 1, x + radius), y0 = Math.max(ty, y - radius), y1 = Math.min(ty + 1, y + radius);
                float mx = (x0 + x1) * 0.5f, my = (y0 + y1) * 0.5f, ground = level(t, mx, my);
                // Not on what stands higher than it does: that is beside it.
                if (ground > cut || ground > feet + 0.3f) continue;
                float lift = 0.02f + (t.data != null && t.data.isWater ? ground - t.getFloorHeight(mx, my) + WAVES : 0f);
                float part = alpha * (1f - (1f - SHADOW_FAINT) * Math.max(0f, Math.min(1f, (feet - ground) / SHADOW_HIGH)));
                quads.free(blob, x0, on(t, x0, y0, tx, ty) + lift, y0, x1, on(t, x1, y0, tx, ty) + lift, y0,
                        x1, on(t, x1, y1, tx, ty) + lift, y1, x0, on(t, x0, y1, tx, ty) + lift, y1, Quads.color(0f, 0f, 0f, part));
                float u0 = u + du * (x0 - x + radius) / wide, u1 = u + du * (x1 - x + radius) / wide;
                float v0 = v + dv * (y0 - y + radius) / wide, v1 = v + dv * (y1 - y + radius) / wide;
                pinned[0] = pinned[6] = u0;
                pinned[2] = pinned[4] = u1;
                pinned[1] = pinned[3] = v0;
                pinned[5] = pinned[7] = v1;
                quads.pins(pinned);
            }
        }
    }

    /** The least light there is on a monster, and on the player, who is never to be lost sight of. */
    private static final float LEAST = 0.3f, LEAST_OURS = 0.4f;
    /** How much more light the player gets than the floor gives: their picture is a dark one, made for a thief. */
    private static final float OURS = 1.15f;
    /** The same for monsters: made for a dark corridor and a torch, not to be seen against a lit floor. */
    private static final float THEIRS = 1.25f;
    /** How much of the light's colour shows on them; the rest of it is only bright or dark. */
    private static final float HUE = 0.6f;
    /** How much of the tint of the height they stand at is on them. */
    private static final float FIGURE_TIER = 0.7f;
    /** How much lighter they are at the head and darker at the feet: from above the light falls on the one first. */
    private static final float HEAD = 1.18f, FEET = 0.62f;

    /** Set by shine(): the light on someone, 1 leaving their picture as it is; and what of it the game adds by itself. */
    private final float[] shone = new float[3], added = new float[3];
    private final Color raw = new Color();

    /**
     * The light on someone who stands there (z as the game has it, half a tile over the feet). It is that of the
     * floor at their feet, all that makes it up: what the level has, the light this view adds, the lights that
     * move, the lift of the floor to walk on, the tint of its height. Then it is bent: never all dark, and hardly
     * over their picture's own colours however bright it gets, or a skeleton by a torch is a white patch.
     */
    private void shine(Level level, float x, float y, float z, float least) {
        level.getLightColorAt(x, y, z, null, raw);
        for (int c = 0; c < 3; c++) added[c] = TopCamera.baseLight(c);
        moving(x, y, z);
        shone[0] = raw.r + added[0];
        shone[1] = raw.g + added[1];
        shone[2] = raw.b + added[2];
        float feet = cam.head - 0.5f, over = z - 0.5f - feet;
        if (shading && !Float.isNaN(feet)) {
            float lift = inLane((int) Math.floor(x), (int) Math.floor(y)) ? 1f + gainOf(over) : 1f;
            if (tints) tierOf(over);
            for (int c = 0; c < 3; c++) shone[c] *= lift * (tints ? 1f + (tiered[c] - 1f) * FIGURE_TIER : 1f);
        }
        float bright = Math.max(0.001f, shone[0] * 0.35f + shone[1] * 0.45f + shone[2] * 0.2f);
        float bent = least + (1.15f - least) * (1f - (float) Math.exp(-1.2f * bright));
        for (int c = 0; c < 3; c++) shone[c] = bent * (1f - HUE + HUE * Math.min(2f, Math.max(0f, shone[c]) / bright));
    }

    /** Adds the lights that move (torches in a hand, spells, fires) to added, as the game's own shader does. */
    private void moving(float x, float y, float z) {
        float[] at = GlRenderer.lightPositions, of = GlRenderer.lightColors, m = cam.world.val;
        if (at == null || of == null) return;
        float cx = m[Matrix4.M00] * x + m[Matrix4.M01] * z + m[Matrix4.M02] * y + m[Matrix4.M03];
        float cy = m[Matrix4.M10] * x + m[Matrix4.M11] * z + m[Matrix4.M12] * y + m[Matrix4.M13];
        float cz = m[Matrix4.M20] * x + m[Matrix4.M21] * z + m[Matrix4.M22] * y + m[Matrix4.M23];
        for (int n = 0; n * 4 + 3 < of.length && n * 3 + 2 < at.length; n++) {
            float range = of[n * 4 + 3];
            if (range == 0f) continue;
            float dx = at[n * 3] - cx, dy = at[n * 3 + 1] - cy, dz = at[n * 3 + 2] - cz;
            float part = 1f / (1f + (dx * dx + dy * dy + dz * dz) / (range * range));
            for (int c = 0; c < 3; c++) added[c] += of[n * 4 + c] * part;
        }
    }

    /** The light shine() found, so much of it, as a tint that counts twice (see {@link Quads#lit}). */
    private float shoneTint(float part, float alpha) {
        return Quads.color(shone[0] * part * 0.5f, shone[1] * part * 0.5f, shone[2] * part * 0.5f, alpha);
    }

    /**
     * Lights the monsters the game draws. The game remembers the light each was last drawn in, and goes from that
     * towards the light of the level where it stands, a little each frame: so what it is to remember is set
     * here, such that with that step and with what its shader adds the light comes out as {@link #shine} has it.
     * With this off, the game's own light is back within a second. Then they are shaded from head to foot.
     */
    private void figures(GL20 gl, Level level, Player p) {
        Array<Entity> list = level.entities;
        if (!figures || list == null) return;
        float dt = Gdx.graphics.getDeltaTime(), step = Math.min(0.8f, 4.5f * dt), ease = Math.min(1f, 6f * dt);
        boolean set = false;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (!(e instanceof Monster) || !e.isActive || e.hidden || e.fullbrite || !(e.drawable instanceof DrawableSprite)) continue;
            if (Math.abs(e.x - p.x) > REACH - 1 || Math.abs(e.y - p.y) > REACH - 1) continue;
            DrawableSprite look = (DrawableSprite) e.drawable;
            Color was = look.colorLastFrame;
            if (was == null || look.isStatic) continue;
            shine(level, e.x, e.y, e.z, LEAST);
            was.r = remembered(was.r, shone[0] - added[0], raw.r, step, ease);
            was.g = remembered(was.g, shone[1] - added[1], raw.g, step, ease);
            was.b = remembered(was.b, shone[2] - added[2], raw.b, step, ease);

            if (look.blendMode != Entity.BlendMode.OPAQUE || !sprite(e) || spriteMiddle + spriteHalf * cam.leanUp > cut) continue;
            if (!sight.visible((int) Math.floor(e.x), (int) Math.floor(e.y))) continue;
            if (!set) {
                if (!(set = quads.flat(true))) continue;
                gl.glBlendFunc(GL20.GL_DST_COLOR, GL20.GL_SRC_COLOR);
            }
            float half = spriteHalf, upper = THEIRS * HEAD * 0.5f, lower = THEIRS * FEET * 0.5f;
            board(spriteLook, spriteX - cam.upX * 0.02f, spriteMiddle + 0.02f, spriteY - cam.upY * 0.02f, -half, half, half, half, half, -half, -half, -half,
                    Quads.color(upper, upper, upper, 1f));
            quads.lower(Quads.color(lower, lower, lower, 1f));
        }
        if (set) {
            quads.flat(false);
            gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
    }

    /** What the game is to remember, for its own step towards its light to end where it should. */
    private static float remembered(float was, float want, float theirs, float step, float ease) {
        float next = was + (Math.max(0f, Math.min(1f, want)) - was) * ease;
        return Math.max(0f, Math.min(1f, (next - Math.min(1f, theirs) * step) / (1f - step)));
    }

    /** Whoever has just been hit, filled with white in their own outline, for a moment. Only those drawn as flat pictures. */
    private void flashes(Level level, Player p) {
        Array<Entity> list = level.entities;
        if (feel == null || list == null) return;
        boolean set = false;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (!(e instanceof Monster) || !e.isActive || e.hidden) continue;
            float bright = feel.flash((Monster) e);
            if (bright <= 0f || (e.drawable != null && !(e.drawable instanceof DrawableSprite)) || !sprite(e)) continue;
            if (!sight.visible((int) Math.floor(e.x), (int) Math.floor(e.y))) continue;
            if (!set && !(set = quads.flat(true))) return;
            float half = spriteHalf;
            // A hair nearer the camera than the picture it lies on.
            board(spriteLook, spriteX - cam.upX * 0.03f, spriteMiddle + 0.03f, spriteY - cam.upY * 0.03f, -half, half, half, half, half, -half, -half, -half,
                    Quads.color(1f, 0.96f, 0.88f, 0.85f * bright));
        }
        if (set) quads.flat(false);
    }

    private static TextureRegion makeBlob() {
        int size = 32;
        Pixmap pixels = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = (x + 0.5f) / size * 2f - 1f, dy = (y + 0.5f) / size * 2f - 1f;
                float a = Math.max(0f, 1f - (float) Math.sqrt(dx * dx + dy * dy));
                pixels.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, Math.min(1f, a * 1.6f)));
            }
        }
        Texture texture = new Texture(pixels);
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pixels.dispose();
        return new TextureRegion(texture);
    }

    /** The shade over each place the player remembers but cannot see now: a low dark block of glass. */
    private void shade() {
        for (int j = 0; j < SPAN; j++) {
            for (int i = 0; i < SPAN; i++) {
                int at = i + j * SPAN;
                if (kind[at] != MEMORY) continue;
                int x = winX + i, y = winY + j;
                float h = top[at];
                if (floor[at] > cut) continue;
                float tint = Quads.color(0.01f, 0.02f, 0.06f, 0.62f - 0.34f * ground.loose(x + y * lightsOf.width));
                quads.tile(white, x, y, x + 1, y + 1, h, tint);
                for (int n = 0; n < 4; n++) {
                    int ni = i + SIDE_X[n], nj = j + SIDE_Y[n];
                    if (ni < 0 || nj < 0 || ni >= SPAN || nj >= SPAN) continue;
                    float low = top[ni + nj * SPAN];
                    if (low < h - 0.01f) side(white, x, y, n, h, Math.max(low, floor[at]), tint);
                }
            }
        }
    }

    private TextureRegion region(String atlasName, byte index) {
        String name = atlasName == null ? DEFAULT_ATLAS : atlasName;
        TextureAtlas atlas = atlases.get(name);
        if (atlas == null) {
            atlas = TextureAtlas.cachedRepeatingAtlases.get(name);
            if (atlas == null) atlas = TextureAtlas.cachedRepeatingAtlases.get(DEFAULT_ATLAS);
            if (atlas == null) return null;
            atlas.loadIfNeeded();
            atlases.put(name, atlas);
        }
        TextureRegion[] regions = atlas.getSpriteRegions();
        int i = index & 0xff;
        if (regions == null || regions.length == 0) return null;
        TextureRegion found = regions[i < regions.length ? i : 0];
        if (found != null && !tall.containsKey(found)) tall.put(found, Math.max(1, atlas.rowScale * (int) atlas.scale));
        return found;
    }

    /**
     * The player, standing as the game's own sprites stand and moving as its people move. Walking, they are turned
     * the way they walk; standing or fighting, towards the cursor. Turned away from the camera, they are drawn
     * from behind.
     */
    private void hero(Level level, Player p, Controls controls) {
        float dt = Math.min(0.1f, Gdx.graphics.getDeltaTime());
        if (lastHp != Integer.MIN_VALUE && p.hp < lastHp) hurt = 0.35f;
        lastHp = p.hp;
        hurt = Math.max(0f, hurt - dt);
        boolean swinging = p.handAnimation != null && p.handAnimation.playing && p.handAnimateTimer > 0f;
        swing = swinging ? Math.min(1f, swing + dt * 5f) : 0f;
        boolean walking = controls.moving > 0f && !p.isDead;

        boolean lit = figures && quads.lit(true);
        float tint, upper, lower;
        if (lit) {
            shine(level, p.x, p.y, p.z, LEAST_OURS);
            // Their light changes as they walk, and not from one step to the next.
            float ease = heroLit[0] < 0f ? 1f : Math.min(1f, dt * 6f);
            for (int c = 0; c < 3; c++) shone[c] = heroLit[c] += (shone[c] * OURS - heroLit[c]) * ease;
            tint = shoneTint(1f, 1f);
            upper = shoneTint(HEAD, 1f);
            lower = shoneTint(FEET, 1f);
        } else {
            level.getLightColorAt(p.x, p.y, p.z, null, light);
            tint = upper = lower = Quads.color(0.4f + light.r * 0.6f, 0.4f + light.g * 0.6f, 0.4f + light.b * 0.6f, 1f);
        }
        if (p.isDead) upper = lower = lit ? Quads.color(0.4f, 0.07f, 0.07f, 1f) : Quads.color(0.6f, 0.1f, 0.1f, 1f);
        float aimX = controls.faceX, aimY = controls.faceY;
        float across = aimX * cam.rightX + aimY * cam.rightY, away = aimX * cam.upX + aimY * cam.upY;
        boolean fighting = swinging || controls.eager > 0f;
        float turnX = walking && !fighting ? controls.walkX : aimX, turnY = walking && !fighting ? controls.walkY : aimY;
        float turnAcross = turnX * cam.rightX + turnY * cam.rightY, turnAway = turnX * cam.upX + turnY * cam.upY;
        // Side on, or straight up or down the screen, they stay turned as they were: no flickering to and fro.
        // Their back is shown only when they go well up the screen: going across it, they are seen from the front.
        if (turnAway > AWAY + TURN * 0.5f) heroAway = true;
        else if (turnAway < AWAY - TURN * 0.5f) heroAway = false;
        if (Math.abs(turnAcross) > TURN) heroLeft = turnAcross < 0f;
        float bob = walking ? (float) Math.abs(Math.sin(clock * 11f)) * 0.06f : 0f;
        float cz = p.z + 0.02f + bob;

        TextureRegion body = null;
        TextureAtlas thief = TextureAtlas.getCachedRegion(HERO_ATLAS);
        TextureRegion[] frames = thief == null ? null : thief.getSpriteRegions();
        boolean ownBlade = false;
        if (frames != null && frames.length > HERO_DEAD) {
            int f;
            if (p.isDead) f = HERO_DEAD;
            else if (hurt > 0f) f = HERO_HURT + Math.min(3, (int) ((1f - hurt / 0.35f) * 4f));
            else if (swinging) f = HERO_ATTACK + Math.min(3, (int) (swing * 4f));
            else if (p.attackCharge > 0f) f = HERO_ATTACK;
            else f = HERO_IDLE + (int) (clock * (walking ? 9f : 3f)) % 4;
            body = frames[f];
            TextureRegion back = heroAway ? backs.of(thief, f) : null;
            if (back != null) body = back;
            ownBlade = true;
        } else {
            TextureAtlas people = TextureAtlas.getCachedRegion("entity");
            TextureRegion[] regions = people == null ? null : people.getSpriteRegions();
            if (regions != null && regions.length > HERO_STILL) body = regions[HERO_STILL];
        }

        // What is held out away from the camera is behind them, what is held out towards it before them.
        if (away > 0f) {
            held(p, across, away, cz, swinging, ownBlade, tint);
            quads.flush();
        }
        GL20 gl = Gdx.gl;
        if (body != null) {
            float s = heroLeft ? -0.5f : 0.5f; // the picture faces right
            // First them through whatever stands in front, all but solid, then them. Not through a stub: it hides
            // no more than their legs, and shown over it they would stand on the wall and not behind it.
            boolean behind = markStubs(gl, p);
            gl.glDisable(GL20.GL_DEPTH_TEST);
            board(body, p.x, cz, p.y, -s, 0.5f, s, 0.5f, s, -0.5f, -s, -0.5f, fainter(upper));
            quads.lower(fainter(lower));
            quads.flush();
            if (behind) {
                gl.glStencilMask(0xFF);
                gl.glStencilFunc(GL20.GL_ALWAYS, 0, 0xFF);
                gl.glDisable(GL20.GL_STENCIL_TEST);
            }
            gl.glEnable(GL20.GL_DEPTH_TEST);
            board(body, p.x, cz, p.y, -s, 0.5f, s, 0.5f, s, -0.5f, -s, -0.5f, upper);
            quads.lower(lower);
            float bright = feel == null || p.isDead ? 0f : feel.flash();
            if (bright > 0f && quads.flat(true)) {
                board(body, p.x - cam.upX * 0.01f, cz + 0.01f, p.y - cam.upY * 0.01f, -s, 0.5f, s, 0.5f, s, -0.5f, -s, -0.5f, Quads.color(1f, 0.9f, 0.85f, 0.8f * bright));
                quads.flat(false);
            }
        } else {
            board(white, p.x, cz, p.y, -0.2f, 0.2f, 0.2f, 0.2f, 0.2f, -0.2f, -0.2f, -0.2f, Quads.color(0.9f, 0.8f, 0.3f, 1f));
        }

        if (away <= 0f) held(p, across, away, cz, swinging, ownBlade, tint);
        if (lit) quads.lit(false);
    }

    /** The light the player was last drawn in; less than nothing, not yet. */
    private final float[] heroLit = {-1f, -1f, -1f};

    /** The same tint, not quite solid. */
    private static float fainter(float tint) {
        return NumberUtils.intToFloatColor(NumberUtils.floatToIntColor(tint) & 0xFFFFFF | 0xD8000000);
    }

    /**
     * Marks in the stencil where the picture shows a stub near the player, and leaves the stencil set to draw
     * everywhere else. False, and nothing set, if there is none.
     */
    private boolean markStubs(GL20 gl, Player p) {
        if (stub <= 0.05f || stencilBits < 8) return false;
        int px = (int) Math.floor(p.x) - winX, py = (int) Math.floor(p.y) - winY;
        float any = Quads.color(1f, 1f, 1f, 1f), highest = p.z - 0.5f + stubTop();
        boolean marked = false;
        quads.flush();
        for (int j = Math.max(1, py - 2); j <= Math.min(SPAN - 2, py + 2); j++) {
            for (int i = Math.max(1, px - 2); i <= Math.min(SPAN - 2, px + 2); i++) {
                int at = i + j * SPAN, x = winX + i, y = winY + j;
                // One that bounds higher ground than theirs may hide all of them, and they show through it.
                if (kind[at] != WALL || !laid[at] || top[at] > highest || (cutOuts > 0 && cutOut[at])) continue;
                if (!marked) {
                    marked = true;
                    gl.glEnable(GL20.GL_STENCIL_TEST);
                    gl.glStencilMask(0x80);
                    gl.glClearStencil(0);
                    gl.glClear(GL20.GL_STENCIL_BUFFER_BIT);
                    gl.glStencilFunc(GL20.GL_ALWAYS, 0x80, 0x80);
                    gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_REPLACE);
                    gl.glColorMask(false, false, false, false);
                }
                quads.tile(white, x, y, x + 1, y + 1, top[at] + 0.004f, any);
                for (int n = 0; n < 4; n++) {
                    if (SIDE_X[n] * cam.upX + SIDE_Y[n] * cam.upY > -0.1f) continue;
                    float low = drop(i + SIDE_X[n], j + SIDE_Y[n], n, WALL, top[at], foot[at], under[at]);
                    if (low < top[at]) side(white, x, y, n, top[at], low, any, 0.004f);
                }
            }
        }
        if (!marked) return false;
        quads.flush();
        gl.glColorMask(true, true, true, true);
        gl.glStencilFunc(GL20.GL_NOTEQUAL, 0x80, 0x80);
        gl.glStencilOp(GL20.GL_KEEP, GL20.GL_KEEP, GL20.GL_KEEP);
        return true;
    }

    /** How high over the player's feet a stub may end and leave enough of them to be seen: also one by floor a step higher. */
    private float stubTop() {
        return Math.max(0.6f, stub + 0.05f);
    }

    /** What they hold, held out towards the cursor. The thief's pictures have a blade of their own. */
    private void held(Player p, float across, float away, float cz, boolean swinging, boolean ownBlade, float tint) {
        Item held = p.GetHeldItem();
        if (held == null || p.isDead) return;
        if (ownBlade && held.getClass().getSimpleName().equals("Sword")) return;
        TextureRegion item = itemRegion(held);
        if (item == null) return;
        float sweep = swinging ? (float) Math.sin(swing * Math.PI) * 1.1f - 0.55f : 0f;
        float angle = (float) Math.atan2(away, across) + sweep;
        float reach = 0.4f, half = 0.28f;
        float cx = (float) Math.cos(angle) * reach, cy = (float) Math.sin(angle) * reach - 0.12f;
        // Item pictures run from the grip at the bottom left to the tip at the top right.
        float rx = (float) Math.cos(angle - Math.PI / 4) * half, ry = (float) Math.sin(angle - Math.PI / 4) * half;
        float ux = (float) Math.cos(angle + Math.PI / 4) * half, uy = (float) Math.sin(angle + Math.PI / 4) * half;
        board(item, p.x, cz + 0.01f, p.y, cx - rx + ux, cy - ry + uy, cx + rx + ux, cy + ry + uy,
                cx + rx - ux, cy + ry - uy, cx - rx - ux, cy - ry - uy, tint);
    }

    /**
     * A piece on a board that stands at x, height, y leaning back as the game's sprites do: each corner is given
     * as across and up on the board, in the order top left, top right, bottom right, bottom left of the region.
     */
    private void board(TextureRegion region, float x, float height, float y, float aa, float au, float ba, float bu,
            float ca, float cu, float da, float du, float color) {
        float rx = cam.rightX, ry = cam.rightY, up = cam.leanUp, bx = cam.leanBack * cam.upX, by = cam.leanBack * cam.upY;
        quads.free(region,
                x + aa * rx + au * bx, height + au * up, y + aa * ry + au * by,
                x + ba * rx + bu * bx, height + bu * up, y + ba * ry + bu * by,
                x + ca * rx + cu * bx, height + cu * up, y + ca * ry + cu * by,
                x + da * rx + du * bx, height + du * up, y + da * ry + du * by, color);
    }

    private TextureRegion itemRegion(Item item) {
        try {
            String name = item.spriteAtlas != null ? item.spriteAtlas : item.artType != null ? item.artType.toString() : "item";
            TextureAtlas atlas = TextureAtlas.getCachedRegion(name);
            if (atlas == null) return null;
            TextureRegion[] regions = atlas.getSpriteRegions();
            int tex = item.heldTex != null ? item.heldTex : item.tex;
            return regions != null && tex >= 0 && tex < regions.length ? regions[tex] : null;
        } catch (RuntimeException unknown) {
            return null;
        }
    }

    void dispose() {
        quads.dispose();
        backs.dispose();
        props.dispose();
        crowns.dispose();
        if (picture != null) picture.dispose();
        picture = null;
    }
}
