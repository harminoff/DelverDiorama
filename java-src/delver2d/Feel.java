package delver2d;

import com.badlogic.gdx.utils.Array;
import com.interrupt.dungeoneer.entities.Entity;
import com.interrupt.dungeoneer.entities.Monster;
import com.interrupt.dungeoneer.entities.Player;
import com.interrupt.dungeoneer.game.Level;

import java.util.IdentityHashMap;
import java.util.Iterator;

/**
 * What a blow feels like from above. In first person a blow is the weapon in the hand, a monster's face and the
 * whole view jolting; from overhead all of that is small or gone. So this watches who has lost health since the
 * last frame, and nothing more: it changes nothing in the game. From that come
 *
 *  - a flash on whoever was hit ({@link #flash}), which {@link World} draws in their own outline;
 *  - a jolt of the picture: a short push the way the player strikes when they hit, a shake when they are hit, and
 *    the game's own shake (explosions, heavy blows, doors broken down), which the view from above had lost.
 */
final class Feel {
    /** How long a flash lasts, in seconds. */
    private static final float FLASH = 0.16f;
    /** And the player's: the game fills the screen with red for a third of a second when they are hurt, and theirs has to outlast it. */
    private static final float FLASH_OURS = 0.5f;
    /** The furthest the picture is ever moved, in tiles, at the usual strength. */
    private static final float MOST = 0.3f;
    /** How long after a blow or a shot what is hurt is taken to be the player's doing: an arrow has to get there. */
    private static final float OURS = 1.2f;

    private static final class Health {
        int hp;
        float flash;
        boolean here;
    }

    private final IdentityHashMap<Monster, Health> known = new IdentityHashMap<Monster, Health>();
    private Level level;
    private Player player;
    private int playerHp;
    private float clock, playerFlash, shake, pushX, pushY, fought;

    /** How fast its time goes: slower only for a look at it (see {@link Dev}). */
    static float pace = 1f;

    /** Where the picture is moved to now: tiles across the screen and up it. */
    float acrossNow, upNow;

    void forget() {
        known.clear();
        level = null;
        player = null;
        playerFlash = shake = pushX = pushY = fought = acrossNow = upNow = 0f;
    }

    /**
     * Once a frame, before the game's own turn.
     *
     * @param across which way the player faces, across the screen and up it
     * @param strength the player's setting: 0 for no jolts at all
     */
    void update(Level in, Player p, Sight sight, boolean fighting, float across, float up, float strength, float dt) {
        if (in != level || p != player) {
            forget();
            level = in;
            player = p;
            playerHp = p.hp;
        }
        dt *= pace;
        clock += dt;
        fought = fighting ? OURS : Math.max(0f, fought - dt);
        playerFlash = Math.max(0f, playerFlash - dt);
        if (p.hp < playerHp) {
            playerFlash = FLASH_OURS;
            // By how much of their health it took: a scratch is felt, a bad wound is not missed.
            shake = Math.max(shake, Math.min(1f, 0.45f + 1.6f * (playerHp - p.hp) / Math.max(1f, p.getMaxHp())));
        }
        playerHp = p.hp;
        for (Health h : known.values()) h.here = false;
        Array<Entity> list = in.entities;
        for (int i = 0; list != null && i < list.size; i++) {
            Entity e = list.get(i);
            if (!(e instanceof Monster) || !e.isActive) continue;
            if (Math.abs(e.x - p.x) > 20f || Math.abs(e.y - p.y) > 20f) continue;
            Monster m = (Monster) e;
            Health h = known.get(m);
            if (h == null) {
                h = new Health();
                h.hp = m.hp;
                known.put(m, h);
            }
            h.here = true;
            h.flash = Math.max(0f, h.flash - dt);
            if (m.hp < h.hp && sight.visible((int) Math.floor(e.x), (int) Math.floor(e.y))) {
                h.flash = FLASH;
                if (fought > 0f) push(across, up, m.hp <= 0 ? 0.13f : 0.07f);
            }
            h.hp = m.hp;
        }
        for (Iterator<Health> it = known.values().iterator(); it.hasNext();) {
            if (!it.next().here) it.remove();
        }

        shake = Math.max(0f, shake - dt * 2.6f);
        float back = (float) Math.exp(-dt * 14f);
        pushX *= back;
        pushY *= back;
        float a = pushX + shake * shake * 0.2f * (float) Math.sin(clock * 61f), b = pushY + shake * shake * 0.2f * (float) Math.sin(clock * 53f + 1.3f);
        if (p.screenshakeAmount > 0f && p.screenshake != null) {
            // In degrees the eyes are thrown, at most about one and a half.
            a += p.screenshake.x * 0.13f;
            b += p.screenshake.y * 0.13f;
        }
        float far = (float) Math.sqrt(a * a + b * b), keep = far > MOST ? MOST / far : 1f;
        acrossNow = a * keep * strength;
        upNow = b * keep * strength;
    }

    private void push(float across, float up, float by) {
        // Several hit at once are one blow, not one on top of another.
        if (pushX * pushX + pushY * pushY > by * by) return;
        pushX = across * by;
        pushY = up * by;
    }

    /** How bright the flash on a monster is now, 0 to 1. */
    float flash(Monster m) {
        Health h = known.get(m);
        return h == null ? 0f : h.flash / FLASH;
    }

    /** The same for the player. */
    float flash() {
        return playerFlash / FLASH_OURS;
    }
}
