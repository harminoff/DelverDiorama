package delver2d;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.interrupt.dungeoneer.entities.Door;
import com.interrupt.dungeoneer.entities.Entity;
import com.interrupt.dungeoneer.entities.Ladder;
import com.interrupt.dungeoneer.entities.Player;
import com.interrupt.dungeoneer.game.Level;
import com.interrupt.dungeoneer.tiles.Tile;

/**
 * What the player can see from where they stand, tile by tile, as a top-down roguelike works it out: sight
 * runs out from the player until a wall or a shut door stops it.
 *
 * What has been seen before is remembered in the game's own "seen" mark on each tile, which the game saves
 * with the level and draws its map from, so the memory survives saving and the game's map fills in to match.
 */
final class Sight {
    static final int RADIUS = 13;

    private Level level;
    private int width, height;
    private boolean[] visible = new boolean[0];
    private boolean[] door = new boolean[0];
    private int atX = Integer.MIN_VALUE, atY, age;
    /** How many tiles' walk from the player counts as close by, and how high a step up they can take (a jump). */
    private static final int WALK = 14;
    private static final float CLIMB = 0.8f;
    /** The places the player can walk to from where they stand, close by, through what they know. */
    private boolean[] near = new boolean[0];
    /** For that: the top of the deck over each tile, how high a ladder by it goes, and what is stood on there. */
    private float[] deck = new float[0], rung = new float[0], stand = new float[0];
    private int[] queue = new int[0], walked = new int[0];
    /** For the dev tools. */
    int visibleCount;

    void forget() {
        level = null;
    }

    /** Whether what is known here is of that level, and sized to it. */
    boolean of(Level now) {
        return now == level && now.width == width && now.height == height;
    }

    void update(Level now, Player p) {
        if (now != level || now.width != width || now.height != height) {
            level = now;
            width = now.width;
            height = now.height;
            visible = new boolean[width * height];
            door = new boolean[width * height];
            near = new boolean[width * height];
            deck = new float[width * height];
            rung = new float[width * height];
            stand = new float[width * height];
            queue = new int[width * height];
            walked = new int[width * height];
            atX = Integer.MIN_VALUE;
        }
        int px = (int) Math.floor(p.x), py = (int) Math.floor(p.y);
        // Again when the player changes tile, and a few times a second anyway: doors open and shut.
        if (px == atX && py == atY && ++age < 8) return;
        atX = px;
        atY = py;
        age = 0;
        look(p.x, p.y);
        walk(p);
    }

    /**
     * Where the player can get to on foot from here, not far off: tile to tile through the places they know,
     * down any drop, up no more than a jump, up a ladder as far as it goes, and over bridges. Sight alone knows
     * nothing of height, so the floor of a storey overhead counts as seen from the room under it; this tells
     * the gallery the stairs in the room lead up to from one that is only over the player's head.
     */
    private void walk(Player p) {
        java.util.Arrays.fill(near, false);
        java.util.Arrays.fill(deck, Float.NaN);
        java.util.Arrays.fill(rung, Float.NaN);
        ways(level.entities);
        ways(level.static_entities);
        int px = (int) Math.floor(p.x), py = (int) Math.floor(p.y);
        if (!inside(px, py) || solid(px, py)) return;
        int start = px + py * width, head = 0, tail = 0;
        float feet = p.z - 0.5f;
        // On the floor, or on a bridge over it.
        stand[start] = !Float.isNaN(deck[start]) && feet > deck[start] - 0.4f ? deck[start] : Float.NaN;
        near[start] = true;
        walked[start] = 0;
        queue[tail++] = start;
        while (head < tail) {
            int a = queue[head++];
            if (walked[a] >= WALK) continue;
            int ax = a % width, ay = a / width;
            Tile from = level.tiles[a];
            float ha = Float.isNaN(stand[a]) ? from.getMaxFloorHeight() : stand[a];
            for (int n = 0; n < 4; n++) {
                int bx = ax + SIDE_X[n], by = ay + SIDE_Y[n];
                if (!inside(bx, by) || solid(bx, by)) continue;
                int b = bx + by * width;
                if (near[b] || !(visible[b] || remembered(bx, by))) continue;
                Tile to = level.tiles[b];
                if (to.data != null && to.data.darkenFloor) continue; // a pit with no bottom
                float limit = ha + CLIMB;
                if (!Float.isNaN(rung[a])) limit = Math.max(limit, rung[a]);
                if (!Float.isNaN(rung[b])) limit = Math.max(limit, rung[b]);
                float floor = to.getMinFloorHeight();
                if (!Float.isNaN(deck[b]) && deck[b] <= limit && deck[b] > floor) stand[b] = deck[b];
                else if (floor <= limit) stand[b] = Float.NaN;
                else continue;
                near[b] = true;
                walked[b] = walked[a] + 1;
                queue[tail++] = b;
            }
        }
    }

    private static final int[] SIDE_X = {0, 0, 1, -1}, SIDE_Y = {1, -1, 0, 0};

    /** The bridges and the ladders, for {@link #walk}. */
    private void ways(Array<Entity> list) {
        if (list == null) return;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (e == null || !e.isActive || e.collision == null) continue;
            if (e instanceof Ladder) {
                float top = e.z - 0.5f + e.collision.z + 0.3f;
                int x = (int) Math.floor(e.x), y = (int) Math.floor(e.y);
                for (int n = -1; n < 4; n++) {
                    int nx = n < 0 ? x : x + SIDE_X[n], ny = n < 0 ? y : y + SIDE_Y[n];
                    if (!inside(nx, ny)) continue;
                    int at = nx + ny * width;
                    rung[at] = Float.isNaN(rung[at]) ? top : Math.max(rung[at], top);
                }
            } else if (Veil.deck(e)) {
                float top = e.z - 0.5f + e.collision.z;
                for (int y = (int) Math.floor(e.y - e.collision.y - 0.3f); y <= (int) Math.floor(e.y + e.collision.y + 0.3f); y++) {
                    for (int x = (int) Math.floor(e.x - e.collision.x - 0.3f); x <= (int) Math.floor(e.x + e.collision.x + 0.3f); x++) {
                        if (!inside(x, y)) continue;
                        if (Math.abs(x + 0.5f - e.x) > e.collision.x + 0.3f || Math.abs(y + 0.5f - e.y) > e.collision.y + 0.3f) continue;
                        int at = x + y * width;
                        deck[at] = Float.isNaN(deck[at]) ? top : Math.max(deck[at], top);
                    }
                }
            }
        }
    }

    /** Whether the player can walk to the tile at x, y from where they stand, and it is not far. */
    boolean near(int x, int y) {
        return inside(x, y) && near[x + y * width];
    }

    private void look(float fromX, float fromY) {
        java.util.Arrays.fill(visible, false);
        java.util.Arrays.fill(door, false);
        doors(level.entities);
        doors(level.static_entities);

        int cx = (int) Math.floor(fromX), cy = (int) Math.floor(fromY);
        mark(cx, cy);
        for (int i = -RADIUS; i <= RADIUS; i++) {
            ray(fromX, fromY, cx + i + 0.5f, cy - RADIUS + 0.5f);
            ray(fromX, fromY, cx + i + 0.5f, cy + RADIUS + 0.5f);
            ray(fromX, fromY, cx - RADIUS + 0.5f, cy + i + 0.5f);
            ray(fromX, fromY, cx + RADIUS + 0.5f, cy + i + 0.5f);
        }
        // Rays leave gaps along walls seen at a slant: a wall or door beside a floor in sight is in sight.
        int count = 0;
        for (int y = Math.max(0, cy - RADIUS); y <= Math.min(height - 1, cy + RADIUS); y++) {
            for (int x = Math.max(0, cx - RADIUS); x <= Math.min(width - 1, cx + RADIUS); x++) {
                if (!visible[x + y * width] || solid(x, y)) continue;
                remember(x, y);
                if (door[x + y * width]) continue;
                count++;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx, ny = y + dy;
                        if (inside(nx, ny) && !visible[nx + ny * width] && blocks(nx, ny)) visible[nx + ny * width] = true;
                    }
                }
            }
        }
        visibleCount = count;
    }

    private void doors(Array<Entity> list) {
        if (list == null) return;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (!(e instanceof Door) || !e.isActive) continue;
            if (((Door) e).doorState != Door.DoorState.CLOSED) continue;
            int x = (int) Math.floor(e.x), y = (int) Math.floor(e.y);
            if (inside(x, y)) door[x + y * width] = true;
        }
    }

    private void ray(float x0, float y0, float x1, float y1) {
        float dx = x1 - x0, dy = y1 - y0;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length > RADIUS) {
            dx *= RADIUS / length;
            dy *= RADIUS / length;
            length = RADIUS;
        }
        int steps = (int) Math.ceil(length / 0.2f);
        int lastX = Integer.MIN_VALUE, lastY = 0;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / steps;
            int x = (int) Math.floor(x0 + dx * t), y = (int) Math.floor(y0 + dy * t);
            if (x == lastX && y == lastY) continue;
            lastX = x;
            lastY = y;
            if (!inside(x, y)) return;
            mark(x, y);
            if (blocks(x, y)) return;
        }
    }

    private void mark(int x, int y) {
        if (inside(x, y)) visible[x + y * width] = true;
    }

    private void remember(int x, int y) {
        Tile t = level.tiles[x + y * width];
        if (t == null || t == Tile.solidWall || t.seen) return;
        t.seen = true;
        if (level.dirtyMapTiles != null) level.dirtyMapTiles.add(new Vector2(x, y));
    }

    boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    /** A tile sight does not pass through: solid rock, or a shut door. */
    boolean blocks(int x, int y) {
        if (!inside(x, y)) return true;
        return solid(x, y) || door[x + y * width];
    }

    boolean solid(int x, int y) {
        if (!inside(x, y)) return true;
        Tile t = level.tiles[x + y * width];
        // A tile whose floor meets its ceiling is a pillar: the game draws its sides and nothing over it.
        return t == null || t.IsSolid() || t.floorAndCeilingAreSameHeight();
    }

    boolean visible(int x, int y) {
        return inside(x, y) && visible[x + y * width];
    }

    /** An open tile the player has seen at some time. */
    boolean remembered(int x, int y) {
        if (!inside(x, y)) return false;
        Tile t = level.tiles[x + y * width];
        return t != null && t.seen && !solid(x, y);
    }

    /** A wall is known once any open tile beside it has been seen. */
    boolean wallKnown(int x, int y) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                if ((dx != 0 || dy != 0) && remembered(x + dx, y + dy)) return true;
            }
        }
        return false;
    }

    Tile tile(int x, int y) {
        return inside(x, y) ? level.tiles[x + y * width] : null;
    }
}
