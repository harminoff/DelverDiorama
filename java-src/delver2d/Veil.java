package delver2d;

import com.badlogic.gdx.utils.Array;
import com.interrupt.dungeoneer.entities.Actor;
import com.interrupt.dungeoneer.entities.Entity;
import com.interrupt.dungeoneer.entities.Foliage;
import com.interrupt.dungeoneer.entities.Light;
import com.interrupt.dungeoneer.entities.Model;
import com.interrupt.dungeoneer.entities.Monster;
import com.interrupt.dungeoneer.entities.Player;
import com.interrupt.dungeoneer.entities.Sprite;
import com.interrupt.dungeoneer.entities.SpriteDecal;
import com.interrupt.dungeoneer.game.Game;
import com.interrupt.dungeoneer.GameManager;
import com.interrupt.dungeoneer.game.Level;
import com.interrupt.dungeoneer.gfx.WorldChunk;
import com.interrupt.dungeoneer.gfx.drawables.DrawableMesh;
import com.interrupt.dungeoneer.tiles.Tile;

/**
 * Keeps out of the picture what should not be in it from above.
 *
 * In first person a monster round a corner is simply not on screen, and a vine hanging from the ceiling is over
 * the player's head. From above the monster would be in plain view and the vine would be between the camera and
 * the player. So for the short stretch of each frame in which the game decides what to draw, these are marked
 * hidden (the game's own mark for a thing not to be drawn):
 *
 *  - everything standing where the player has never looked, and whatever moves and is out of their sight;
 *  - decoration that hangs from the ceiling, unless it hangs against a wall at the back of the picture;
 *  - whatever hangs over the player's head and close by;
 *  - pipes and the like fixed high on a wall, over the player's head: the wall they are on is cut off;
 *  - a picture on a wall that stands between the camera and the floor before it: that wall is drawn cut down
 *    to the floor, and the picture would hang in the air with its back to the camera.
 *
 * A bridge cannot be marked like that: the game has it built into the level's own shape. What is done for the
 * bridge the player walks under is to tell the camera its height, and the camera cuts the world off under it.
 *
 * The pipes are built into the level's shape too. They are kept out of it: for the same short stretch of each
 * frame they are marked as things the game is to draw one by one (its own mark for a thing that moves), and
 * the pieces of the level are built again in that stretch, and so without them (see Lintels, which has them
 * built again for a reason of its own: the rock over low ways through). Drawn one by one, the mark for a thing
 * not to be drawn works on them like on anything else.
 *
 * The game's own shadows under monsters go the same way: hard purple patches, which no light from above casts; and so does the one under the player.
 * This mod lays its soft ones in their place (see World).
 *
 * The marks are taken off again before the frame's drawing is over, by the camera's own next update: the game's
 * rules, which run between frames, and the game's saves never see them.
 *
 * Both ends of that stretch are calls into this mod's own camera. Should the closing call ever not come (a
 * game version that draws in another order), the marks are taken off at the next chance anyway and this stops
 * marking for good: better monsters in the fog than a monster left hidden.
 */
final class Veil {
    private static final float REACH = 26f;
    /** How far over the player's own height a thing's underside must be to count as over their head. */
    private static final float OVERHEAD = 0.75f;
    /** How far over the player's feet the underside of a thing fixed up on a wall must be, and over its own floor. */
    private static final float HUNG = 1.1f, CLEAR = 1.2f;
    private final Array<Entity> marked = new Array<Entity>(false, 64);
    /** Those of this frame, kept until the next: the mark itself is off them again before the mod draws. */
    private final com.badlogic.gdx.utils.ObjectSet<Entity> hid = new com.badlogic.gdx.utils.ObjectSet<Entity>();
    /** Whether the mod lays the monsters' shadows, the monsters whose own are off for now, and what those were. */
    boolean shadowless;
    private final Array<Entity> bare = new Array<Entity>(true, 32);
    private final Array<Entity.ShadowType> bareOf = new Array<Entity.ShadowType>(true, 32);
    /**
     * The player has no mark for a shadow: the game makes one as wide as they are, and runs it down the wall of a
     * drop they stand at. While it lays its shadows they are next to no width. Who that is, and their real width.
     */
    private Player narrowed;
    private float width;
    /** The lights among them, and the glow each had: taken off and put back with the mark. */
    private final Array<Light> glows = new Array<Light>(true, 16);
    private final Array<Entity.HaloMode> glowModes = new Array<Entity.HaloMode>(true, 16);
    private final com.badlogic.gdx.utils.BooleanArray glowHad = new com.badlogic.gdx.utils.BooleanArray(true, 16);
    /** The decks (bridges, platforms) in the places the player knows: where cut away, the mod draws them itself. */
    final Array<Entity> lids = new Array<Entity>(false, 32);
    /** The underside of the lowest deck between the camera and the player, or NaN: the world is cut off under it. */
    float lowest = Float.NaN;
    /** True once the closing call has been missed: nothing is hidden any more. */
    boolean broken;
    /** For the dev tools. */
    int lastCount, lastCleared;

    /** The things fixed high on walls that the level's shape is built without, in the level they are of. */
    private final Array<Entity> loose = new Array<Entity>(false, 16);
    private Level looseOf;
    /** Whether the level's shape is built without them as it stands, and whether they bear their mark right now. */
    private boolean out, unfixed;
    /** True once that has gone wrong: they are left in the level's shape for good. */
    private boolean fixedForGood;
    /** Builds the level's shape again without the rock over low ways through, and so without those things too. */
    final Lintels shape = new Lintels();

    /**
     * Whether what stands on the floor like a wall (an arch, a pillar, stones piled against a wall) is clear
     * round the player as the near walls are. The game builds such things into the level's shape, where nothing
     * of them can be made clear; so those the window is on are taken out of that shape, as the things fixed
     * high on walls are, and the mod draws them itself with the window in them. The rest stay the game's.
     */
    boolean fade;
    /** All of them in the level, those taken out right now, and those the mod is to draw this frame. */
    private final Array<Entity> standers = new Array<Entity>(false, 32), taken = new Array<Entity>(false, 8);
    final Array<Entity> drawn = new Array<Entity>(false, 8);
    /** Those just put back, drawn here a frame or two more: until the game has built them in again. */
    private final Array<Entity> leaving = new Array<Entity>(false, 8);
    private final com.badlogic.gdx.utils.IntArray leavingFor = new com.badlogic.gdx.utils.IntArray(8);
    /** How near the window a thing is taken out, in tiles beside the player; and how much further off it is put back. */
    private static final float BESIDE = 2.3f, LINGER = 0.9f;

    private Sight sight;
    private Player p;
    private float upX, upY, rightX, rightY, slope;
    private boolean unseen, clear;

    /**
     * The opening call: the game is about to decide what to draw.
     *
     * @param hideUnseen the player's setting: monsters out of sight are not shown
     * @param clearOverhead the player's setting: hanging decoration and what is over the player's head are not shown
     */
    void drop(Level level, Player player, Sight seeing, TopCamera cam, boolean hideUnseen, boolean clearOverhead) {
        if (marked.size > 0 || bare.size > 0) late();
        lids.clear();
        hid.clear();
        lastCleared = 0;
        lowest = Float.NaN;
        if (broken || level == null || player == null) return;
        sight = seeing;
        p = player;
        upX = cam.upX;
        upY = cam.upY;
        rightX = cam.rightX;
        rightY = cam.rightY;
        slope = cam.cos / Math.max(0.2f, cam.sin);
        unseen = hideUnseen;
        cutAt = cam.cutHeight;
        fullAt = cam.fullCut;
        clear = clearOverhead;
        if (clear) {
            unfix(level);
            shape.tend(level, true, cam.cutHeight - 0.03f);
        } else {
            rest();
        }
        if (shadowless) baring(level.entities);
        mark(level.entities);
        mark(level.non_collidable_entities);
        mark(level.static_entities);
        // Only where the game's own building of the level stands is there still rock over a low way through.
        if (clear && !shape.active) lintels();
        lastCount = marked.size;
    }

    /** The game is about to lay its shadows. What comes after that, and is always called, is {@link #late}. */
    void narrow(Player player) {
        if (!shadowless || broken || player == null || narrowed != null) return;
        narrowed = player;
        width = player.collision.x;
        player.collision.x = 0.001f;
    }

    private void widen() {
        if (narrowed != null) narrowed.collision.x = width;
        narrowed = null;
    }

    private void baring(Array<Entity> list) {
        if (list == null) return;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (!(e instanceof Monster) || e.shadowType == Entity.ShadowType.NONE) continue;
            bare.add(e);
            bareOf.add(e.shadowType);
            e.shadowType = Entity.ShadowType.NONE;
        }
    }

    @SuppressWarnings("deprecation") // the game's older word for a glow, which its levels still use
    private void mark(Array<Entity> list) {
        if (list == null) return;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (e == null || e == p || !e.isActive || e.hidden) continue;
            if (Math.abs(e.x - p.x) > REACH || Math.abs(e.y - p.y) > REACH) continue;
            int x = (int) Math.floor(e.x), y = (int) Math.floor(e.y);
            boolean seen = sight.visible(x, y);
            boolean hide;
            if (apart(x, y)) {
                // A storey overhead that the player cannot walk up to from here is drawn as rock: what stands
                // on it, its torches too, would stand in the air over that rock.
                hide = true;
            } else if (e instanceof Light) {
                continue;
            } else if (!seen && !sight.remembered(x, y) && !sight.wallKnown(x, y)) {
                // Where the player has never looked there is only dark, whatever the settings say.
                hide = true;
            } else if (deck(e)) {
                hide = false;
                lids.add(e);
                if (clear && covers(e)) {
                    float under = e.z - 0.5f + hang(e);
                    lowest = Float.isNaN(lowest) ? under : Math.min(lowest, under);
                }
            } else if (!seen && e instanceof Actor) {
                // What stands still is remembered where it was seen; what moves is only ever seen.
                hide = unseen;
            } else {
                hide = clear && inTheWay(e, x, y);
                if (hide) lastCleared++;
            }
            if (!hide) continue;
            e.hidden = true;
            marked.add(e);
            hid.add(e);
            if (e instanceof Light) {
                // The game puts a light's glow in the picture before it asks whether the light is hidden.
                Light light = (Light) e;
                glows.add(light);
                glowModes.add(light.haloMode);
                glowHad.add(light.hasHalo);
                light.haloMode = Entity.HaloMode.NONE;
                light.hasHalo = false;
            }
        }
    }

    /** For the dev tools: how a deck stands with what this does. */
    String told(Entity e) {
        return "\"hid\":" + hid.contains(e) + ",\"loose\":" + loose.contains(e, true) + ",\"out\":" + out + ",\"unfixed\":" + unfixed + ",\"forGood\":" + fixedForGood + ",\"shape\":\"" + (shape.active ? "active" : shape.failed ? "failed" : "off") + "\"";
    }

    /** Whether a thing is in this frame's picture, as far as it is up to this: what is built into the level cannot be hidden. */
    boolean shows(Entity e) {
        if (!hid.contains(e)) return true;
        return e.drawable instanceof DrawableMesh && ((DrawableMesh) e.drawable).isStaticMesh && !(out && loose.contains(e, true));
    }

    /** Has the game draw the things fixed high on walls one by one, for this frame: see the top of this file. */
    private void unfix(Level level) {
        if (fixedForGood) return;
        try {
            if (looseOf != level) {
                // The shape of the level before this one went with that level.
                talls.clear();
                loose.clear();
                standers.clear();
                taken.clear();
                leaving.clear();
                leavingFor.clear();
                looseOf = level;
                out = false;
                Array<Entity> fixed = level.static_entities;
                for (int i = 0; fixed != null && i < fixed.size; i++) {
                    Entity e = fixed.get(i);
                    if (e == null || e.getClass() != Model.class || e.collision == null || !(e.drawable instanceof DrawableMesh)) continue;
                    DrawableMesh mesh = (DrawableMesh) e.drawable;
                    // Not a bridge or a platform: that is never hidden, and what is taken out of the level's
                    // shape the game does not draw at all (it marks a thing as built in again each time it
                    // comes to draw it), so a bridge would be gone from under the player's feet.
                    if (!mesh.isStaticMesh || mesh.bakeLighting || deck(e)) continue;
                    if (hung(e)) loose.add(e);
                    else if (!Crowns.treeName(mesh.meshFile)) standers.add(e);
                }
            }
            stand(level);
            if (loose.size == 0 && taken.size == 0) return;
            for (int i = 0; i < loose.size; i++) ((DrawableMesh) loose.get(i).drawable).isStaticMesh = false;
            for (int i = 0; i < taken.size; i++) ((DrawableMesh) taken.get(i).drawable).isStaticMesh = false;
            unfixed = true;
            if (loose.size > 0 && !out) {
                // The level's shape is built again right after this anyway, unless that has gone wrong.
                if (shape.failed) rebuild();
                out = true;
            }
        } catch (Throwable wrong) {
            fixedForGood = true;
            fix();
            release();
            System.out.println("[Delver Diorama] pipes over the player's head stay in the picture: " + wrong);
        }
    }

    /** Takes out of the level's shape the standing things the window has come to, and puts back those it has left. */
    private void stand(Level level) {
        drawn.clear();
        for (int i = leaving.size - 1; i >= 0; i--) {
            int frames = leavingFor.get(i) - 1;
            if (frames <= 0) {
                leaving.removeIndex(i);
                leavingFor.removeIndex(i);
            } else {
                leavingFor.set(i, frames);
            }
        }
        if (!fade) {
            release();
        } else {
            for (int i = 0; i < standers.size; i++) {
                Entity e = standers.get(i);
                if (Math.abs(e.x - p.x) > 9f || Math.abs(e.y - p.y) > 9f) {
                    if (taken.removeValue(e, true)) left(e);
                    continue;
                }
                boolean is = taken.contains(e, true), now = before(e, is ? LINGER : 0f);
                if (now == is) continue;
                if (now) {
                    taken.add(e);
                    int gone = leaving.indexOf(e, true);
                    if (gone >= 0) {
                        leaving.removeIndex(gone);
                        leavingFor.removeIndex(gone);
                    }
                    again(e);
                } else {
                    taken.removeValue(e, true);
                    left(e);
                }
            }
        }
        drawn.addAll(taken);
        drawn.addAll(leaving);
    }

    private void left(Entity e) {
        ((DrawableMesh) e.drawable).isStaticMesh = true;
        leaving.add(e);
        leavingFor.add(3);
        again(e);
    }

    /** Puts them all back: the window in the walls is off, or the mod is. */
    private void release() {
        for (int i = 0; i < taken.size; i++) {
            Entity e = taken.get(i);
            if (e.drawable instanceof DrawableMesh) ((DrawableMesh) e.drawable).isStaticMesh = true;
            try {
                again(e);
            } catch (RuntimeException gone) {
                // The level it was of is gone, and its shape with it.
            }
        }
        taken.clear();
    }

    /** Has the game build again, when it next draws the world, the piece of the level a thing is in. */
    private void again(Entity e) {
        if (GameManager.renderer == null) return;
        WorldChunk piece = GameManager.renderer.GetWorldChunkAt((int) Math.floor(e.x), (int) Math.floor(e.y));
        // Built again in this same frame where the level's shape is built here: left to the game, the piece
        // would be in the picture for a frame as the game builds it, with the rock over its low ways.
        if (piece != null && piece.hasBuilt && !shape.again(piece)) piece.refresh();
    }

    /** How high each shape goes over its own foot: worked out once a shape. */
    private final java.util.IdentityHashMap<com.badlogic.gdx.graphics.Mesh, Float> talls = new java.util.IdentityHashMap<com.badlogic.gdx.graphics.Mesh, Float>();

    /**
     * Whether a thing that stands like a wall is where the window in the near walls is: in a place the player
     * knows, tall enough to hide someone, and before the player as the camera looks, or beside them.
     */
    private boolean before(Entity e, float more) {
        DrawableMesh d = (DrawableMesh) e.drawable;
        com.badlogic.gdx.graphics.Mesh shape = d.loadedMesh;
        if (shape == null) return false;
        Float tall = talls.get(shape);
        if (tall == null) {
            try {
                shape.calculateBoundingBox(box);
                tall = box.max.y;
            } catch (RuntimeException shapeless) {
                tall = 0f;
            }
            talls.put(shape, tall);
        }
        float foot = e.z - 0.5f, high = Math.min(cutAt, foot + tall * d.scale) - Math.max(foot, p.z - 0.5f);
        if (high < 0.7f) return false;
        int x = (int) Math.floor(e.x), y = (int) Math.floor(e.y);
        if (!sight.visible(x, y) && !sight.remembered(x, y) && !sight.wallKnown(x, y)) return false;
        float dx = e.x - p.x, dy = e.y - p.y, wide = Math.max(0.5f, Math.max(e.collision.x, e.collision.y));
        float along = -(dx * upX + dy * upY), across = Math.abs(dx * rightX + dy * rightY);
        return across < BESIDE + wide + more && along > -0.3f - more && along < high * slope + BESIDE + wide + more;
    }

    /** Takes that mark off again: outside the frame's drawing everything is as the game left it. */
    private void fix() {
        if (!unfixed) return;
        unfixed = false;
        for (int i = 0; i < loose.size; i++) {
            Entity e = loose.get(i);
            if (e.drawable instanceof DrawableMesh) ((DrawableMesh) e.drawable).isStaticMesh = true;
        }
        for (int i = 0; i < taken.size; i++) {
            Entity e = taken.get(i);
            if (e.drawable instanceof DrawableMesh) ((DrawableMesh) e.drawable).isStaticMesh = true;
        }
    }

    /** The mod is switched off, or is not to clear overhead things: the level's shape is built with them again. */
    void rest() {
        fix();
        release();
        drawn.clear();
        Level level = Game.instance == null ? null : Game.instance.level;
        shape.tend(level, false, Float.NaN);
        if (!out) return;
        out = false;
        try {
            if (shape.failed && level != null && level == looseOf) rebuild();
        } catch (Throwable wrong) {
            System.out.println("[Delver Diorama] the level's shape was not built again: " + wrong);
        }
    }

    /** Has the game build again, when it next draws the world, the pieces of the level those things are in. */
    private void rebuild() {
        if (GameManager.renderer == null) return;
        for (int i = 0; i < loose.size; i++) {
            Entity e = loose.get(i);
            WorldChunk piece = GameManager.renderer.GetWorldChunkAt((int) Math.floor(e.x), (int) Math.floor(e.y));
            if (piece != null && piece.hasBuilt) piece.refresh();
        }
    }

    /** Fixed up on a wall, well clear of the floor under it. (A thing's z is half a tile over its foot.) */
    private boolean hung(Entity e) {
        int x = (int) Math.floor(e.x), y = (int) Math.floor(e.y);
        if (sight.solid(x, y)) return true;
        Tile t = sight.tile(x, y);
        return t != null && e.z - 0.5f - t.getFloorHeight(e.x, e.y) >= CLEAR;
    }

    /** Land over the cut that the player cannot walk to from where they are: see World, which draws it as rock. */
    private boolean apart(int x, int y) {
        if (!upper) return false;
        if (!sight.solid(x, y)) return high(x, y);
        // In the rock (a torch on a wall is): that land's own wall, if no other place the player knows is by it.
        boolean by = false;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int nx = x + dx, ny = y + dy;
                if (sight.solid(nx, ny)) continue;
                if (high(nx, ny)) by = true;
                else if (sight.visible(nx, ny) || sight.remembered(nx, ny)) return false;
            }
        }
        return by;
    }

    private boolean high(int x, int y) {
        if (sight.near(x, y)) return false;
        Tile t = sight.tile(x, y);
        return t != null && t.getMinFloorHeight() > cutAt;
    }

    /** Whether such land is hidden at all (a dev switch), and where the world is cut off. */
    static boolean upper = true;
    private float cutAt, fullAt;

    /** A thing to walk on and under: solid, wide and flat. */
    static boolean deck(Entity e) {
        return e.getClass() == Model.class && e.isSolid && e.collision != null
                && e.collision.z <= 0.3f && e.collision.x >= 0.4f && e.collision.y >= 0.4f;
    }

    /** How far each shape goes down under its own foot: worked out once a shape. */
    private final java.util.IdentityHashMap<com.badlogic.gdx.graphics.Mesh, Float> hangs = new java.util.IdentityHashMap<com.badlogic.gdx.graphics.Mesh, Float>();
    private final com.badlogic.gdx.math.collision.BoundingBox box = new com.badlogic.gdx.math.collision.BoundingBox();

    /**
     * How far a deck's shape hangs under the box the game gives it to stand on, as a number under zero: the
     * beams under a bridge's boards. The world is cut off under those too, or they are left over the player.
     */
    private float hang(Entity e) {
        if (!(e.drawable instanceof DrawableMesh)) return 0f;
        com.badlogic.gdx.graphics.Mesh shape = ((DrawableMesh) e.drawable).loadedMesh;
        if (shape == null) return 0f;
        Float low = hangs.get(shape);
        if (low == null) {
            try {
                shape.calculateBoundingBox(box);
                low = Math.max(-1f, Math.min(0f, box.min.y));
            } catch (RuntimeException shapeless) {
                low = 0f;
            }
            hangs.put(shape, low);
        }
        return low * (e.scale > 0f ? e.scale : 1f);
    }

    private static final int[] SIDE_X = {0, 0, 1, -1}, SIDE_Y = {1, -1, 0, 0};

    /**
     * The rock over a low place the player knows, on the side of it that is turned to the camera and to a higher
     * place: where that face is over the player's head and between them and the camera, the world is cut off
     * under it, as under a bridge. Only for a level whose shape stands as the game built it: see Lintels.
     */
    private void lintels() {
        float feet = p.z - 0.5f, full = fullAt;
        int px = (int) Math.floor(p.x), py = (int) Math.floor(p.y);
        for (int y = py - 3; y <= py + 3; y++) {
            for (int x = px - 3; x <= px + 3; x++) {
                if (sight.solid(x, y) || !(sight.visible(x, y) || sight.remembered(x, y))) continue;
                Tile low = sight.tile(x, y);
                float under = low.ceilHeight - feet;
                // Lower than the player's head it is no way through for them; at the cut there is no face.
                if (under < 0.8f || low.ceilHeight > full - 0.15f) continue;
                for (int n = 0; n < 4; n++) {
                    if (-(SIDE_X[n] * upX + SIDE_Y[n] * upY) < 0.15f || sight.solid(x + SIDE_X[n], y + SIDE_Y[n])) continue;
                    Tile high = sight.tile(x + SIDE_X[n], y + SIDE_Y[n]);
                    // A face too low to hide much is left: the cut is not to go up and down at every dip of a cave's roof.
                    if (high == null || Math.min(high.ceilHeight, full) < low.ceilHeight + 0.45f) continue;
                    float top = Math.min(high.ceilHeight, full) - feet;
                    // The line from the player to the camera, over the ground: how far along it the face stands,
                    // and whether it meets the face there at all, somewhere between their feet and their head.
                    boolean eastWest = SIDE_X[n] != 0;
                    float toward = eastWest ? -upX : -upY;
                    float plane = eastWest ? x + 0.5f + SIDE_X[n] * 0.5f : y + 0.5f + SIDE_Y[n] * 0.5f;
                    float far = (plane - (eastWest ? p.x : p.y)) / toward;
                    if (far < 0f || far < (under - 1.1f) * slope - 0.2f || far > top * slope + 0.45f) continue;
                    float across = eastWest ? p.y - upY * far - y : p.x - upX * far - x;
                    if (across < -0.45f || across > 1.45f) continue;
                    lowest = Float.isNaN(lowest) ? low.ceilHeight : Math.min(lowest, low.ceilHeight);
                }
            }
        }
    }

    /** Whether a deck is over the player's head and between them and the camera. */
    private boolean covers(Entity e) {
        float under = e.z - p.z; // how far its underside is over the player's feet
        if (under < 0.8f || under > 6f) return false;
        float dx = e.x - p.x, dy = e.y - p.y, wide = Math.max(e.collision.x, e.collision.y);
        if (Math.abs(dx * rightX + dy * rightY) > wide + 0.45f) return false;
        // The line from the player to the camera is at the deck's height this far towards the camera: from
        // their head to their feet.
        float along = -(dx * upX + dy * upY);
        return along > (under - 1.1f) * slope - wide - 0.35f && along < under * slope + wide + 0.35f;
    }

    /** Decoration between the camera and the floor: hanging from a ceiling, or over the player's head. */
    private boolean inTheWay(Entity e, int x, int y) {
        Class<?> kind = e.getClass();
        if (kind == SpriteDecal.class) return turnedAway(e, x, y);
        if (kind != Foliage.class && kind != Sprite.class && kind != Model.class) return false;
        if (e.collision == null) return false;
        // Fixed up on a wall, clear of the floor under it and of the player's head: what of it is under the cut
        // is a stump in the air, wherever in the picture it is.
        if (kind == Model.class && e.z - p.z >= HUNG && hung(e)) return true;
        // What else is solid stays: the game has most of it built into the level's shape anyway.
        if (e.isSolid) return false;
        // Over the player's head and close by: a vine, a banner, a chain.
        float reach = 2.6f + Math.max(e.collision.x, e.collision.y);
        if (e.z >= p.z + OVERHEAD && Math.abs(e.x - p.x) < reach && Math.abs(e.y - p.y) < reach) return true;
        Tile t = sight.tile(x, y);
        if (t == null) return false;
        // Hanging: its middle near the ceiling and well off the floor. (A thing on the floor has z half a tile up.)
        if (t.ceilHeight - e.z > 0.8f || e.z - t.getFloorHeight(e.x, e.y) < 0.9f) return false;
        // Against a wall at the back of the picture it covers only that wall, and stays.
        if (Math.abs(upX) > 0.3f && sight.solid((int) Math.floor(e.x + Math.signum(upX) * 0.8f), y)) return false;
        if (Math.abs(upY) > 0.3f && sight.solid(x, (int) Math.floor(e.y + Math.signum(upY) * 0.8f))) return false;
        return true;
    }

    /**
     * Whether a picture on a wall (a grate, a crack, a banner painted on) is on a wall that lies towards the
     * camera from the floor before it. Which wall it is on is told by where it is: flat against the line between
     * two tiles, one of them rock at the picture's height.
     */
    private boolean turnedAway(Entity e, int x, int y) {
        if (e.collision == null) return false;
        boolean acrossX = e.collision.x < e.collision.y; // thin from west to east: it lies on a line x = a whole number
        float along = acrossX ? e.x : e.y;
        int line = Math.round(along);
        if (Math.abs(along - line) > 0.15f) return false;
        int ax = acrossX ? line - 1 : x, ay = acrossX ? y : line - 1, bx = acrossX ? line : x, by = acrossX ? y : line;
        boolean a = rock(ax, ay, e.z), b = rock(bx, by, e.z);
        if (a == b) return false;
        // The way from the floor to the wall.
        float wx = a ? ax - bx : bx - ax, wy = a ? ay - by : by - ay;
        return wx * upX + wy * upY < -0.3f;
    }

    private boolean rock(int x, int y, float height) {
        if (sight.solid(x, y)) return true;
        Tile t = sight.tile(x, y);
        return t == null || t.floorHeight > height || t.ceilHeight < height;
    }

    /** The closing call: the game has decided what to draw. */
    @SuppressWarnings("deprecation") // the game's older word for a glow, which its levels still use
    void lift() {
        for (int i = 0; i < marked.size; i++) marked.get(i).hidden = false;
        marked.clear();
        for (int i = 0; i < bare.size; i++) bare.get(i).shadowType = bareOf.get(i);
        bare.clear();
        bareOf.clear();
        for (int i = 0; i < glows.size; i++) {
            glows.get(i).haloMode = glowModes.get(i);
            glows.get(i).hasHalo = glowHad.get(i);
        }
        glows.clear();
        glowModes.clear();
        glowHad.clear();
        fix();
    }

    /** The marks taken off with nothing held against the game: it has left play, and other screens draw as they like. */
    void back() {
        widen();
        lift();
    }

    /** Any later chance to take the marks off. If there were any left, the closing call did not come. */
    void late() {
        widen();
        if (marked.size == 0 && bare.size == 0) {
            fix();
            return;
        }
        lift();
        rest();
        broken = true;
        lids.clear();
        lowest = Float.NaN;
        System.out.println("[Delver Diorama] the game did not draw in the order expected: nothing is hidden from now on");
    }
}
