package delver2d;

import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntIntMap;
import com.badlogic.gdx.utils.IntMap;
import com.interrupt.dungeoneer.GameManager;
import com.interrupt.dungeoneer.collision.CollisionTriangle;
import com.interrupt.dungeoneer.game.Level;
import com.interrupt.dungeoneer.game.OverworldLevel;
import com.interrupt.dungeoneer.gfx.GlRenderer;
import com.interrupt.dungeoneer.gfx.WorldChunk;
import com.interrupt.dungeoneer.tiles.Tile;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.IdentityHashMap;

/**
 * Leaves the rock over low ways through out of the picture.
 *
 * Where a low place opens into a higher one, the game draws the rock over the low one as a face that stands on
 * nothing: from the low ceiling up. In first person that is the wall over a doorway. From above, with the world
 * cut off over the player's head, it is a board hanging in the air over the floor of the way through, and every
 * gallery along a hall has one over each of its mouths.
 *
 * The game draws that face wherever two open tiles meet whose ceilings are not level with each other, and it
 * builds the level's shape piece by piece, each piece once. So the pieces are built here a second time, by the
 * game's own code and just before the game draws the world, with every ceiling made to meet its neighbours: each corner of the grid is given the highest
 * ceiling of the open tiles round it, and for as long as the building of the pieces takes, each open tile's
 * ceiling goes through its four corners, and no ceilings are made at all: from above none is ever seen from its
 * right side. Where two tiles meet they are level, so no face is made over the way through; and a wall still
 * goes as high as the ceiling it stands under, a tile away from any higher place.
 *
 * A place whose ceiling lies well under the level the world is cut off at is not a low way through but a lower
 * storey, and the rock over it is the ground of the storey the player is on: it is left as it is, and the game
 * draws that rock's face as it always did. Which places those are changes as the player goes up and down, and
 * the pieces whose places have changed are built again then, a few times a second at most.
 *
 * The tiles are put back as they were before this returns: the game's rules, the things that collide with the
 * level and the game's saves only ever see the level as it is. The game's own record of the level's shape, for
 * what is to collide with it, is made from the game's own building: the building of a piece here only puts
 * the fixed things in it into that record once more, and what is in it twice for that is taken out again (see
 * {@link #note}).
 *
 * To have the level as the game builds it again (the mod switched off, or told not to clear what is overhead),
 * the game is only told that its pieces want building: it builds them itself when it next draws the world.
 *
 * Should any of it go wrong, the tiles are put back, the game is told to build its pieces again itself, and this
 * is not tried again.
 */
final class Lintels {
    /** How high the level's shape goes at each corner of the grid, as built here: NaN where no open tile is. */
    private float[] corner = new float[0];
    private int width, height;
    private Level cornersOf;

    /** The open tiles that are left as they are, as a lower storey, and the cut they were last told by. */
    private boolean[] low = new boolean[0];
    private Level lowOf;
    private float lowCut = Float.NaN;
    private long lowAt;

    /** The tiles changed for the time of the building, and what they were. */
    private int[] slot = new int[0];
    private float[] kept = new float[0];
    private int changed;

    /**
     * Rock whose own faces are left out too: a pillar or a thin wall the window in the near walls has come to
     * (see World.standing), which this view draws itself there, clear in the window as the game's own faces
     * cannot be. For the time of the building such a tile is rock that has no faces, as the game has it for
     * rock under the open sky: the tiles round it make no wall towards it, and the light is stopped by it as
     * ever. Wanted, and as the pieces now stand.
     */
    private boolean[] wanted = new boolean[0], made = new boolean[0], mark = new boolean[0];
    private int[] wantedList = new int[0], madeList = new int[0];
    private int wantedCount, madeCount;
    private Level facesOf;
    private Tile faceless;
    private int[] swapAt = new int[0];
    private Tile[] swapWas = new Tile[0];
    private int swapped;

    private Level of;
    private Array<WorldChunk> pieces;
    /** The pieces of the level built here: TRUE without the rock over low ways, FALSE as the game builds them. */
    private final IdentityHashMap<WorldChunk, Boolean> state = new IdentityHashMap<WorldChunk, Boolean>();
    private final Array<WorldChunk> todo = new Array<WorldChunk>(false, 64);
    /** The game's own switch on a piece of the level: whether its ceilings are made. */
    private Field makeCeilings;
    /** Whether any piece may be other than the game would build it. */
    private boolean touched;

    /** True while the level's shape, as it stands, is built without the rock over low ways. */
    boolean active;
    /** True once it has gone wrong: the game's own building stands from then on. */
    boolean failed;
    /** For the dev tools. */
    int lastBuilt;
    int builds;
    float lastMillis;

    /**
     * Sees to it that the pieces of the level are built the way wanted: called before the game draws the world,
     * and when the mod is switched off.
     *
     * @param cut the height the world is cut off at
     */
    void tend(Level level, boolean want, float cut) {
        if (failed) return;
        try {
            GlRenderer renderer = GameManager.renderer;
            Array<WorldChunk> now = renderer == null ? null : renderer.chunks;
            if (now != pieces || level != of) {
                // Another level, or the game has thrown its pieces away: whatever was built here went with them.
                state.clear();
                pieces = now;
                of = level;
                touched = false;
                active = false;
                forget();
            }
            if (now == null || level == null || level.isDirty || renderer.loadedLevel != level
                    || level instanceof OverworldLevel || renderer.editorIsRendering || level.tiles == null) {
                // The game is about to build the whole level itself, or builds it another way: left to it.
                active = false;
                if (want) touched = true;
                return;
            }
            if (!want && !touched) return;
            if (want) storeys(level, renderer, cut);
            todo.clear();
            boolean theirs = false;
            for (int i = 0; i < now.size; i++) {
                WorldChunk piece = now.get(i);
                if (piece == null) continue;
                if (!piece.hasBuilt || piece.needsRetessellation) {
                    // The game builds this one again in a moment, as the level is: here, then, in the next frame.
                    if (want) state.remove(piece);
                    else state.put(piece, Boolean.FALSE);
                    theirs = true;
                    continue;
                }
                Boolean is = state.get(piece);
                if (is == null || is.booleanValue() != want) todo.add(piece);
            }
            if (todo.size > 0 && want) build(level, renderer);
            if (todo.size > 0 && !want) release();
            if (failed) return;
            if (want) touched = true;
            else touched = false;
            active = want && cornersOf == level;
            // The pieces now stand as wanted, but for one the game is building itself: with all its faces.
            if (!want) noneMade();
            else if (!theirs) allMade();
        } catch (Throwable wrong) {
            fail(wrong);
        }
    }

    /**
     * Tells the lower storeys from the low ways through, and has the pieces built again in which a tile has
     * gone from the one to the other.
     */
    private void storeys(Level level, GlRenderer renderer, float cut) {
        int w = level.width, h = level.height;
        Tile[] tiles = level.tiles;
        boolean fresh = lowOf != level || low.length != w * h;
        if (fresh) {
            low = new boolean[w * h];
            lowOf = level;
        } else {
            if (Float.isNaN(cut) || Math.abs(cut - lowCut) < 0.02f) return;
            long now = System.nanoTime();
            if (now - lowAt < 250000000L) return;
            lowAt = now;
        }
        if (Float.isNaN(cut)) return;
        lowCut = cut;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = x + y * w;
                Tile t = i < tiles.length ? tiles[i] : null;
                boolean is = open(t) && cut - t.ceilHeight > World.UNDER;
                if (is == low[i]) continue;
                low[i] = is;
                if (fresh) continue;
                // The corners it shares with the eight tiles round it change with it.
                for (int b = -1; b <= 1; b++) {
                    for (int a = -1; a <= 1; a++) {
                        WorldChunk piece = renderer.GetWorldChunkAt(x + a, y + b);
                        if (piece != null) state.remove(piece);
                    }
                }
            }
        }
    }

    /**
     * Has the game build these pieces again itself, as the level is, when it next draws the world. Nothing is
     * built here for that: this is also called when the mod is switched off, which may be while the game is
     * putting a level away, and with it things a piece is built from.
     */
    private void release() {
        for (int i = 0; i < todo.size; i++) {
            WorldChunk piece = todo.get(i);
            piece.refresh();
            state.put(piece, Boolean.FALSE);
        }
        lastBuilt = -todo.size;
        todo.clear();
    }

    /** Builds these pieces without the rock over low ways. Only ever called as the game is about to draw the world. */
    private void build(Level level, GlRenderer renderer) {
        long from = System.nanoTime();
        Throwable wrong = null;
        try {
            if (makeCeilings == null) {
                // The game keeps this to itself, and has no other way to be asked for a piece without ceilings.
                makeCeilings = WorldChunk.class.getDeclaredField("makeCeilings");
                makeCeilings.setAccessible(true);
            }
            raise(level);
            note();
            for (int i = 0; i < todo.size; i++) {
                WorldChunk piece = todo.get(i);
                // As the game does it: what the piece holds is let go of first, the fixed things built into it
                // too, or the game takes the piece for built and leaves those as they were.
                piece.refresh();
                // A ceiling that goes steeply up to a higher place beside it would stand in the picture like a
                // wall, and from above no ceiling is ever seen from its right side: none are made.
                boolean ceilings = makeCeilings.getBoolean(piece);
                makeCeilings.setBoolean(piece, false);
                try {
                    piece.Tesselate(level, renderer);
                } finally {
                    makeCeilings.setBoolean(piece, ceilings);
                }
                state.put(piece, Boolean.TRUE);
            }
        } catch (Throwable thrown) {
            wrong = thrown;
        } finally {
            lower(level);
            unnote();
        }
        lastBuilt = todo.size;
        lastMillis = (System.nanoTime() - from) / 1000000f;
        builds += todo.size;
        todo.clear();
        if (wrong != null) fail(wrong);
    }

    /**
     * The game keeps what is to collide with the level in a table of triangles, by where they are. Building a
     * piece puts the triangles of the fixed things in it (a statue, a pillar that is a model) into that table,
     * every time: when the game builds a piece again itself, it empties the table round the piece first. That
     * cannot be done here, since the walls and floors in it are the game's own building's and are not to be
     * made again from this one. So each building here would leave the same triangles in the table once more, for
     * good: more to remember with every step the player takes, and more for the game to try each time anything
     * moves. How long each list of the table is, is kept here before the pieces are built; what a building adds,
     * it adds at a list's end, and of that, every triangle the list had already is taken out again afterwards
     * ({@link #unnote}). One it had not stays: a thing put back into the level's shape after the game built the
     * piece without it is to be walked into again.
     *
     * If the table is not as it is taken to be, it is left alone.
     */
    private void note() {
        noted = false;
        if (tableBroken) return;
        try {
            if (GlRenderer.triangleSpatialHash == null) return;
            if (table == null) {
                table = GlRenderer.triangleSpatialHash.getClass().getDeclaredField("hash");
                table.setAccessible(true);
            }
            Object at = GlRenderer.triangleSpatialHash;
            // The game holds the table so while it adds to it.
            synchronized (at) {
                IntMap<?> lists = (IntMap<?>) table.get(at);
                if (lists == null) return;
                lengths.clear();
                for (IntMap.Entry<?> one : lists.entries()) {
                    if (one.value != null) lengths.put(one.key, ((Array<?>) one.value).size);
                }
                notedOf = at;
                noted = true;
            }
        } catch (Throwable unknown) {
            tableBroken = true;
        }
    }

    /** Takes out of the game's table what the building since {@link #note} has put into it a second time. */
    private void unnote() {
        if (!noted) return;
        noted = false;
        try {
            Object at = GlRenderer.triangleSpatialHash;
            if (at == null || at != notedOf) return;
            synchronized (at) {
                IntMap<?> lists = (IntMap<?>) table.get(at);
                if (lists == null) return;
                for (IntMap.Entry<?> one : lists.entries()) {
                    if (one.value == null) continue;
                    Array<?> list = (Array<?>) one.value;
                    int was = lengths.get(one.key, 0), keep = was;
                    if (list.size <= was) continue;
                    Object[] items = list.items;
                    for (int i = was; i < list.size; i++) {
                        boolean twice = false;
                        for (int j = 0; j < keep && !twice; j++) twice = same(items[i], items[j]);
                        if (!twice) items[keep++] = items[i];
                    }
                    tookOut += list.size - keep;
                    list.truncate(keep);
                }
            }
        } catch (Throwable unknown) {
            tableBroken = true;
        } finally {
            notedOf = null;
        }
    }

    /** Whether two of the table's triangles are one and the same: of the same kind, with the same three corners. */
    static boolean same(Object one, Object other) {
        if (one == other) return true;
        if (!(one instanceof CollisionTriangle) || !(other instanceof CollisionTriangle)) return false;
        CollisionTriangle a = (CollisionTriangle) one, b = (CollisionTriangle) other;
        return a.collisionType == b.collisionType && at(a.v1, b.v1) && at(a.v2, b.v2) && at(a.v3, b.v3);
    }

    private static boolean at(Vector3 a, Vector3 b) {
        return a == b || (a != null && b != null && a.x == b.x && a.y == b.y && a.z == b.z);
    }

    private Field table;
    private boolean tableBroken, noted;
    private Object notedOf;
    private final IntIntMap lengths = new IntIntMap();
    /** For the dev tools: how many triangles have been taken out again so far. */
    int tookOut;

    private void forget() {
        Arrays.fill(wanted, false);
        Arrays.fill(made, false);
        wantedCount = 0;
        madeCount = 0;
        facesOf = null;
    }

    private void noneMade() {
        for (int n = 0; n < madeCount; n++) if (madeList[n] < made.length) made[madeList[n]] = false;
        madeCount = 0;
    }

    private void allMade() {
        noneMade();
        if (madeList.length < wantedCount) madeList = new int[wantedList.length];
        for (int n = 0; n < wantedCount; n++) {
            madeList[n] = wantedList[n];
            made[wantedList[n]] = true;
        }
        madeCount = wantedCount;
    }

    /**
     * Which rock is to be without its own faces from now on: tiles as x + y * the level's width. The pieces
     * such a tile's faces are in are built again when the level's shape is next seen to, before the game next
     * draws the world.
     */
    void faceless(Level level, int[] tiles, int count) {
        if (failed || level == null || level != of || pieces == null) return;
        try {
            int w = level.width, h = level.height;
            if (facesOf != level || wanted.length != w * h) {
                wanted = new boolean[w * h];
                made = new boolean[w * h];
                mark = new boolean[w * h];
                wantedCount = 0;
                madeCount = 0;
                facesOf = level;
            }
            GlRenderer renderer = GameManager.renderer;
            if (renderer == null) return;
            for (int n = 0; n < count; n++) if (tiles[n] >= 0 && tiles[n] < w * h) mark[tiles[n]] = true;
            // Those no longer wanted, then the new ones: the pieces round either are built again.
            for (int n = 0; n < wantedCount; n++) {
                int i = wantedList[n];
                if (mark[i]) continue;
                stale(renderer, i, w);
                wanted[i] = false;
            }
            if (wantedList.length < count) wantedList = new int[Math.max(16, count * 2)];
            wantedCount = 0;
            for (int n = 0; n < count; n++) {
                int i = tiles[n];
                if (i < 0 || i >= w * h || !mark[i]) continue;
                mark[i] = false;
                if (!wanted[i]) {
                    stale(renderer, i, w);
                    wanted[i] = true;
                }
                wantedList[wantedCount++] = i;
            }
        } catch (Throwable wrong) {
            fail(wrong);
        }
    }

    /** The pieces round a tile are no longer as wanted. */
    private void stale(GlRenderer renderer, int i, int w) {
        int x = i % w, y = i / w;
        for (int b = -1; b <= 1; b++) {
            for (int a = -1; a <= 1; a++) {
                WorldChunk piece = renderer.GetWorldChunkAt(x + a, y + b);
                if (piece != null) state.remove(piece);
            }
        }
    }

    /** Whether the rock at x, y is to be without its faces. */
    boolean wants(int x, int y) {
        if (failed || facesOf == null || x < 0 || y < 0 || x >= facesOf.width || y >= facesOf.height) return false;
        int i = x + y * facesOf.width;
        return i < wanted.length && wanted[i];
    }

    /** Whether the rock at x, y is without its own faces in the level's shape as it is built now. */
    boolean bare(int x, int y) {
        if (!active || facesOf == null || facesOf != of || x < 0 || y < 0 || x >= facesOf.width || y >= facesOf.height) return false;
        int i = x + y * facesOf.width;
        return i < made.length && made[i];
    }

    /**
     * Has a piece built again here, when the level's shape is next seen to: false if that is not in this's
     * hands, and the game is to be told to do it.
     */
    boolean again(WorldChunk piece) {
        if (failed || !active || piece == null || !piece.hasBuilt) return false;
        state.remove(piece);
        return true;
    }

    private void fail(Throwable wrong) {
        failed = true;
        active = false;
        state.clear();
        todo.clear();
        forget();
        System.out.println("[Delver Diorama] the rock over low ways stays in the picture: " + wrong);
        try {
            if (of != null) lower(of);
            GlRenderer renderer = GameManager.renderer;
            if (renderer == null || renderer.chunks == null) return;
            for (int i = 0; i < renderer.chunks.size; i++) {
                WorldChunk piece = renderer.chunks.get(i);
                if (piece != null && piece.hasBuilt) piece.refresh();
            }
        } catch (Throwable worse) {
            System.out.println("[Delver Diorama] the level's shape was not built again: " + worse);
        }
    }

    private static boolean open(Tile t) {
        // A tile whose floor meets its ceiling is a pillar: rock, as far as this goes.
        return t != null && !t.IsSolid() && !t.floorAndCeilingAreSameHeight();
    }

    /**
     * Gives each corner of the grid the highest ceiling of the open tiles round it, and each open tile a ceiling
     * through its four corners. In a tile the game names the corner at the tile's own x and y its north-east,
     * the one at x + 1 its north-west, and the two at y + 1 its south-east and south-west.
     */
    private void raise(Level level) {
        int w = level.width, h = level.height, across = w + 1;
        Tile[] tiles = level.tiles;
        if (tiles.length < w * h || low.length != w * h) throw new IllegalStateException("a level smaller than it says");
        if (corner.length != across * (h + 1)) corner = new float[across * (h + 1)];
        Arrays.fill(corner, Float.NaN);
        width = w;
        height = h;
        cornersOf = level;
        int count = 0;
        float most = -Float.MAX_VALUE;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                Tile t = tiles[x + y * w];
                if (!open(t) || low[x + y * w]) continue;
                count++;
                most = Math.max(most, lift(x + y * across, t.getNECeilHeight()));
                most = Math.max(most, lift(x + 1 + y * across, t.getNWCeilHeight()));
                most = Math.max(most, lift(x + (y + 1) * across, t.getSECeilHeight()));
                most = Math.max(most, lift(x + 1 + (y + 1) * across, t.getSWCeilHeight()));
            }
        }
        if (slot.length < count) {
            slot = new int[count];
            kept = new float[count * 5];
        }
        // Every tile's corners are counted from the same height, so that two tiles work out the height of a
        // corner they share to the very same number: a hair's difference, and the game draws a face there.
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = x + y * w;
                Tile t = tiles[i];
                if (!open(t) || low[i]) continue;
                int k = changed * 5;
                slot[changed] = i;
                kept[k] = t.ceilHeight;
                kept[k + 1] = t.ceilSlopeNE;
                kept[k + 2] = t.ceilSlopeNW;
                kept[k + 3] = t.ceilSlopeSE;
                kept[k + 4] = t.ceilSlopeSW;
                changed++;
                t.ceilHeight = most;
                t.ceilSlopeNE = corner[x + y * across] - most;
                t.ceilSlopeNW = corner[x + 1 + y * across] - most;
                t.ceilSlopeSE = corner[x + (y + 1) * across] - most;
                t.ceilSlopeSW = corner[x + 1 + (y + 1) * across] - most;
            }
        }
        // What the game will make of them is what counts from here on.
        for (int n = 0; n < changed; n++) {
            int i = slot[n], x = i % w, y = i / w;
            Tile t = tiles[i];
            corner[x + y * across] = t.getNECeilHeight();
            corner[x + 1 + y * across] = t.getNWCeilHeight();
            corner[x + (y + 1) * across] = t.getSECeilHeight();
            corner[x + 1 + (y + 1) * across] = t.getSWCeilHeight();
        }
        // Last, the rock that is to have no faces: rock still, with the game's own mark of rock no wall is made
        // towards. Another tile stands in its place for as long, so that the level's own is never touched.
        if (facesOf != level || wantedCount == 0) return;
        if (faceless == null) {
            faceless = Tile.NewSolidTile();
            faceless.drawWalls = false;
        }
        if (swapAt.length < wantedCount) {
            swapAt = new int[wantedList.length];
            swapWas = new Tile[wantedList.length];
        }
        for (int n = 0; n < wantedCount; n++) {
            int i = wantedList[n];
            if (i < 0 || i >= w * h) continue;
            Tile t = tiles[i];
            // Open by now, a wall the player has broken through: left as it is.
            if (t != null && !t.IsSolid()) continue;
            swapAt[swapped] = i;
            swapWas[swapped] = t;
            swapped++;
            tiles[i] = faceless;
        }
    }

    private float lift(int at, float to) {
        if (Float.isNaN(corner[at]) || corner[at] < to) corner[at] = to;
        return corner[at];
    }

    /** Puts every tile back as it was: the last one changed first, should one tile ever stand in two places. */
    private void lower(Level level) {
        Tile[] tiles = level.tiles;
        while (changed > 0) {
            changed--;
            Tile t = tiles[slot[changed]];
            int k = changed * 5;
            t.ceilHeight = kept[k];
            t.ceilSlopeNE = kept[k + 1];
            t.ceilSlopeNW = kept[k + 2];
            t.ceilSlopeSE = kept[k + 3];
            t.ceilSlopeSW = kept[k + 4];
        }
        while (swapped > 0) {
            swapped--;
            tiles[swapAt[swapped]] = swapWas[swapped];
            swapWas[swapped] = null;
        }
    }

    /** Whether the open tile at x, y is built with its ceiling through its corners: not rock, and not a lower storey. */
    boolean raised(int x, int y) {
        if (!active || x < 0 || y < 0 || x >= width || y >= height || low.length != width * height) return false;
        return !low[x + y * width];
    }

    /** How high the level's shape goes at the grid's corner x, y, as it is built now: NaN where that is not known. */
    float at(int x, int y) {
        if (!active || x < 0 || y < 0 || x > width || y > height) return Float.NaN;
        return corner[x + y * (width + 1)];
    }
}
