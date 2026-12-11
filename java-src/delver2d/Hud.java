package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.Array;
import com.interrupt.dungeoneer.entities.Entity;
import com.interrupt.dungeoneer.entities.Item;
import com.interrupt.dungeoneer.entities.Monster;
import com.interrupt.dungeoneer.entities.Player;
import com.interrupt.dungeoneer.game.Game;
import com.interrupt.dungeoneer.game.Level;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * What is drawn flat on the screen over the picture: the cursor, and what the player needs to be told that
 * first person told them by being in front of their eyes.
 *
 *  - the cursor, whose shape says what it is on (a square round it for a thing to pick up, a diamond for a
 *    thing to use, four corners round the monster that will be hit);
 *  - a health bar over each monster in sight that has been hurt;
 *  - a mark over a monster for a moment when it notices the player;
 *  - an arrow at the edge of the screen towards each monster in sight that the screen does not reach;
 *  - the player's own health bar over their head, in place of the game's in the corner of the screen;
 *  - a gem by the health bar that is small and blue in the dark and large and gold in the light: how easily
 *    the player is noticed (the game's own number for it).
 *
 * Nothing here says more than the player could see from where they stand. Each can be switched off.
 */
final class Hud {
    private static final float ALERT_SHOWN = 1.3f;
    private final Vector2 a = new Vector2(), b = new Vector2();
    private final Vector3 at = new Vector3();
    private final IdentityHashMap<Monster, Float> noticed = new IdentityHashMap<Monster, Float>();
    private Level noticedIn;
    private float clock;
    private TextureRegion white;
    private Batch batch;
    private float unit;
    /** Screen pixels (from the top left) to the stage's own measure. */
    private float ox, oy, sx, sy;
    private int w, h;
    /** For the dev tools: arrows drawn in the last frame. */
    int arrowsShown, arrowsLast;

    void draw(Batch to, Stage stage, TextureRegion region, Main m) {
        Game game = Game.instance;
        if (game == null || game.player == null || game.level == null || m.top == null) return;
        batch = to;
        white = region;
        w = Math.max(1, Gdx.graphics.getWidth());
        h = Math.max(1, Gdx.graphics.getHeight());
        a.set(0f, 0f);
        stage.screenToStageCoordinates(a);
        b.set(w, h);
        stage.screenToStageCoordinates(b);
        ox = a.x;
        oy = a.y;
        sx = (b.x - a.x) / w;
        sy = (b.y - a.y) / h;
        unit = Math.max(2f, Math.round(h / 360f)) * Math.abs(sy);
        clock += Math.min(0.1f, Gdx.graphics.getDeltaTime());

        Settings set = m.settings;
        arrowsShown = 0;
        if (Doom.mapOpen()) {
            // The world is covered: marks on things in it would lie on the map, where those things are not.
            arrowsLast = 0;
            return;
        }
        monsters(game.level, game.player, m, set);
        if (set.playerBar) player(game.player, m.top, set);
        else if (set.lightMeter) gem(game.player, px(h * 0.275f), py(h * 0.957f), unit * 7f);
        cursor(m.controls);
        arrowsLast = arrowsShown;
        batch.setColor(1f, 1f, 1f, 1f);
    }

    private float px(float screenX) {
        return ox + screenX * sx;
    }

    private float py(float screenY) {
        return oy + screenY * sy;
    }

    /** A plain block, its middle at x, y (the stage's measure), turned by degrees. */
    private void block(float x, float y, float width, float height, float degrees) {
        batch.draw(white, x - width * 0.5f, y - height * 0.5f, width * 0.5f, height * 0.5f, width, height, 1f, 1f, degrees);
    }

    /** The same block twice: dark and a little larger, then in the colour given. */
    private void piece(float x, float y, float width, float height, float degrees, float r, float g, float bl) {
        batch.setColor(0f, 0f, 0f, 0.75f);
        block(x, y, width + unit * 1.6f, height + unit * 1.6f, degrees);
        batch.setColor(r, g, bl, 1f);
        block(x, y, width, height, degrees);
    }

    private void monsters(Level level, Player p, Main m, Settings set) {
        if (noticedIn != level) {
            noticedIn = level;
            noticed.clear();
        }
        Array<Entity> list = level.entities;
        if (list == null) return;
        TopCamera cam = m.top;
        float tile = h / cam.tilesHigh;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (!(e instanceof Monster) || !e.isActive || e.hidden) continue;
            Monster monster = (Monster) e;
            if (monster.hp <= 0 || !monster.hostile) continue;
            if (Math.abs(e.x - p.x) > 20f || Math.abs(e.y - p.y) > 20f) continue;
            boolean seen = m.sight.visible((int) Math.floor(e.x), (int) Math.floor(e.y));
            // When it noticed the player is only learnt by watching it happen.
            if (monster.alerted && !noticed.containsKey(monster)) noticed.put(monster, seen ? clock : -100f);
            if (!seen) continue;
            // A thing that cannot move is a trap lying in wait: nothing is to give it away.
            boolean trap = monster.speed <= 0f && !monster.alerted;
            if (trap) continue;

            cam.screen(e.x, e.z + 0.62f, e.y, w, h, at);
            float headX = at.x, headY = at.y;
            boolean onScreen = headX > 0f && headX < w && headY > 0f && headY < h;
            if (!onScreen) {
                if (set.arrows) arrow(e, cam, monster.alerted);
                continue;
            }
            float barY = py(headY) + unit * 2f;
            // On another level than the player: an arrowhead beside it, up or down.
            float rise = e.z - p.z;
            if (set.levelMarks && Math.abs(rise) > 0.9f) level(px(headX) + Math.max(unit * 7f, tile * 0.42f * Math.abs(sx)), barY + unit * 3f, rise > 0f);
            if (set.healthBars && monster.hp < monster.maxHp && monster.maxHp > 0) {
                float width = barWidth(cam);
                bar(px(headX) - width * 0.5f, barY, width, unit * 1.4f, monster.hp / (float) monster.maxHp);
                barY += unit * 4f;
            }
            Float since = noticed.get(monster);
            if (set.alertMarks && since != null && clock - since < ALERT_SHOWN) {
                // An exclamation mark that jumps up as it appears.
                float t = (clock - since) / ALERT_SHOWN, hop = (float) Math.sin(Math.min(1f, t * 4f) * Math.PI) * unit * 2f;
                float x = px(headX), y = barY + unit * 2f + hop;
                piece(x, y + unit * 5.5f, unit * 2f, unit * 6f, 0f, 1f, 0.8f, 0.2f);
                piece(x, y, unit * 2f, unit * 2f, 0f, 1f, 0.8f, 0.2f);
            }
        }
        // Monsters that are gone are forgotten.
        if (noticed.size() > 64) {
            for (Iterator<Map.Entry<Monster, Float>> it = noticed.entrySet().iterator(); it.hasNext();) {
                Monster monster = it.next().getKey();
                if (!monster.isActive || monster.hp <= 0) it.remove();
            }
        }
    }

    private float barWidth(TopCamera cam) {
        return Math.max(unit * 9f, h / cam.tilesHigh * 0.62f * Math.abs(sx));
    }

    /** A health bar, its lower left corner at x, y. */
    private void bar(float x, float y, float width, float high, float part) {
        batch.setColor(0f, 0f, 0f, 0.8f);
        batch.draw(white, x - unit, y - unit, width + unit * 2f, high + unit * 2f);
        health(x, y, width, high, part, false);
    }

    /** What is in it: red, or the green the game has for the poisoned. */
    private void health(float x, float y, float width, float high, float part, boolean poisoned) {
        if (poisoned) batch.setColor(0.08f, 0.26f, 0.07f, 1f);
        else batch.setColor(0.32f, 0.07f, 0.07f, 1f);
        batch.draw(white, x, y, width, high);
        if (poisoned) batch.setColor(0.35f, 0.85f, 0.25f, 1f);
        else batch.setColor(0.95f, 0.25f, 0.2f, 1f);
        batch.draw(white, x, y, width * Math.max(0f, Math.min(1f, part)), high);
    }

    /**
     * The player's own bar, always there, with the gem at its left end. In a pale frame: in a fight it is close to
     * the bars of monsters, and has to be told from them at a glance.
     */
    private void player(Player p, TopCamera cam, Settings set) {
        cam.screen(p.x, p.z + 0.55f, p.y, w, h, at);
        float width = barWidth(cam) * 1.15f, high = unit * 3f, x = px(at.x) - width * 0.5f, y = py(at.y) + unit * 2f;
        batch.setColor(0f, 0f, 0f, 0.8f);
        batch.draw(white, x - unit * 2f, y - unit * 2f, width + unit * 4f, high + unit * 4f);
        batch.setColor(0.86f, 0.8f, 0.66f, 1f);
        batch.draw(white, x - unit, y - unit, width + unit * 2f, high + unit * 2f);
        health(x, y, width, high, p.hp / (float) Math.max(1, p.getMaxHp()), p.isPoisoned());
        if (set.lightMeter) gem(p, x - unit * 3f, y + high * 0.5f, unit * 5f);
    }

    /** A chevron at the screen's edge, pointing from the middle of the screen towards a monster beyond it. */
    private void arrow(Entity e, TopCamera cam, boolean alerted) {
        cam.screen(e.x, e.z, e.y, w, h, at);
        float cx = w * 0.5f, cy = h * 0.5f, dx = at.x - cx, dy = at.y - cy;
        float inset = h * 0.045f;
        float reach = Math.min((cx - inset) / Math.max(1f, Math.abs(dx)), (cy - inset) / Math.max(1f, Math.abs(dy)));
        if (reach >= 1f) return;
        arrowsShown++;
        float x = px(cx + dx * reach), y = py(cy + dy * reach);
        // The stage's measure runs up where the screen's runs down.
        float degrees = (float) Math.toDegrees(Math.atan2(dy * sy, dx * sx));
        float arm = unit * (alerted ? 9f : 7f), thick = unit * 2f;
        float r = alerted ? 1f : 0.85f, g = alerted ? 0.3f : 0.75f, bl = alerted ? 0.25f : 0.7f;
        double turn = Math.toRadians(degrees);
        float tipX = x + (float) Math.cos(turn) * arm * 0.35f, tipY = y + (float) Math.sin(turn) * arm * 0.35f;
        for (int pass = 0; pass < 2; pass++) {
            float grow = pass == 0 ? unit * 1.6f : 0f;
            if (pass == 0) batch.setColor(0f, 0f, 0f, 0.75f);
            else batch.setColor(r, g, bl, 1f);
            // Two arms running back from the point.
            for (int side = -1; side <= 1; side += 2) {
                float along = degrees + side * 135f;
                double way = Math.toRadians(along);
                block(tipX + (float) Math.cos(way) * arm * 0.5f, tipY + (float) Math.sin(way) * arm * 0.5f, arm + grow, thick + grow, along);
            }
        }
    }

    /** An arrowhead pointing up or down: this monster stands higher or lower than the player. */
    private void level(float x, float y, boolean up) {
        float arm = unit * 4f, thick = unit * 1.4f, dir = up ? 1f : -1f;
        for (int pass = 0; pass < 2; pass++) {
            float grow = pass == 0 ? unit * 1.4f : 0f;
            if (pass == 0) batch.setColor(0f, 0f, 0f, 0.75f);
            else if (up) batch.setColor(0.6f, 0.85f, 1f, 1f);
            else batch.setColor(1f, 0.7f, 0.45f, 1f);
            for (int side = -1; side <= 1; side += 2) {
                // Each arm runs from the point down and out (or up and out).
                block(x + side * arm * 0.35f, y - dir * arm * 0.35f, arm + grow, thick + grow, -side * dir * 45f);
            }
        }
    }

    /** How easily the player is noticed: the game's own measure of the light on them, 0 to 1. */
    private void gem(Player p, float x, float y, float size) {
        float lit = Math.max(0f, Math.min(1f, p.visiblityMod));
        batch.setColor(0f, 0f, 0f, 0.8f);
        block(x, y, size + unit * 2f, size + unit * 2f, 45f);
        batch.setColor(0.16f, 0.17f, 0.24f, 1f);
        block(x, y, size, size, 45f);
        // Small and blue in the dark, filling the setting and gold in the light.
        float fill = size * (0.25f + 0.75f * lit);
        batch.setColor(0.35f + 0.65f * lit, 0.5f + 0.4f * lit, 1f - 0.7f * lit, 1f);
        block(x, y, fill, fill, 45f);
    }

    private void cursor(Controls controls) {
        float x = px(controls.cursorX), y = py(controls.cursorY);
        Entity target = controls.target;
        float r = 1f, g = 1f, bl = 1f;
        if (target instanceof Monster) {
            g = 0.35f;
            bl = 0.3f;
        } else if (!controls.pointed) {
            // Something in reach, but not what the cursor is on: the game's own prompt says what.
        } else if (target instanceof Item) {
            bl = 0.35f;
        } else if (target != null) {
            r = 0.5f;
            bl = 0.6f;
        }
        if (target instanceof Monster && controls.markSize > 0f) brackets(controls);
        // With a controller there is a cross only while its stick aims: at rest the player faces the way they went.
        if (controls.pad != null && controls.pad.active && controls.pad.look.isZero()) return;
        float arm = unit * 4f, gap = unit * 2f, far = gap + arm * 0.5f;
        for (int pass = 0; pass < 2; pass++) {
            float grow = pass == 0 ? unit * 2f : 0f;
            if (pass == 0) batch.setColor(0f, 0f, 0f, 0.7f);
            else batch.setColor(r, g, bl, 1f);
            block(x - far, y, arm + grow, unit + grow, 0f);
            block(x + far, y, arm + grow, unit + grow, 0f);
            block(x, y - far, unit + grow, arm + grow, 0f);
            block(x, y + far, unit + grow, arm + grow, 0f);
            // The shape round the cross: a square for a thing to pick up, a diamond for a thing to use.
            boolean item = controls.pointed && target instanceof Item, use = controls.pointed && target != null && !(target instanceof Monster) && !item;
            if (!item && !use) continue;
            float side = unit * (item ? 9f : 8f), turn = item ? 0f : 45f;
            double angle = Math.toRadians(turn);
            float ux = (float) Math.cos(angle), uy = (float) Math.sin(angle);
            block(x + ux * side, y + uy * side, unit + grow, side * 2f + unit + grow, turn);
            block(x - ux * side, y - uy * side, unit + grow, side * 2f + unit + grow, turn);
            block(x - uy * side, y + ux * side, side * 2f + unit + grow, unit + grow, turn);
            block(x + uy * side, y - ux * side, side * 2f + unit + grow, unit + grow, turn);
        }
    }

    /**
     * Four corners round the monster that will be hit: it is the shape that says so, not only the colour.
     * Closed in tight and amber when the game picked it for the player, wider and red when the cursor is on it.
     */
    private void brackets(Controls controls) {
        float x = px(controls.markX), y = py(controls.markY);
        float half = Math.max(unit * 5f, controls.markSize * Math.abs(sx)) * (controls.locked ? 1f : 1.15f);
        float arm = Math.max(unit * 3f, half * 0.45f);
        for (int pass = 0; pass < 2; pass++) {
            float grow = pass == 0 ? unit * 2f : 0f;
            if (pass == 0) batch.setColor(0f, 0f, 0f, 0.7f);
            else if (controls.locked) batch.setColor(1f, 0.82f, 0.3f, 1f);
            else batch.setColor(1f, 0.35f, 0.3f, 1f);
            for (int c = 0; c < 4; c++) {
                float cx = (c & 1) == 0 ? -1f : 1f, cy = c < 2 ? -1f : 1f;
                // One arm along the top or bottom, one up the side, both running inwards from the corner.
                block(x + cx * (half - arm * 0.5f), y + cy * half, arm + grow, unit + grow, 0f);
                block(x + cx * half, y + cy * (half - arm * 0.5f), unit + grow, arm + grow, 0f);
            }
        }
    }
}
