package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.math.collision.Ray;
import com.badlogic.gdx.utils.Array;
import com.interrupt.dungeoneer.GameInput;
import com.interrupt.dungeoneer.GameManager;
import com.interrupt.dungeoneer.collision.Collidor;
import com.interrupt.dungeoneer.collision.CollisionTriangle;
import com.interrupt.dungeoneer.entities.Actor;
import com.interrupt.dungeoneer.entities.Door;
import com.interrupt.dungeoneer.entities.Entity;
import com.interrupt.dungeoneer.entities.Item;
import com.interrupt.dungeoneer.entities.Ladder;
import com.interrupt.dungeoneer.entities.Light;
import com.interrupt.dungeoneer.entities.Monster;
import com.interrupt.dungeoneer.entities.Particle;
import com.interrupt.dungeoneer.entities.Player;
import com.interrupt.dungeoneer.entities.Sprite;
import com.interrupt.dungeoneer.entities.Stairs;
import com.interrupt.dungeoneer.entities.items.Gun;
import com.interrupt.dungeoneer.entities.triggers.ButtonModel;
import com.interrupt.dungeoneer.entities.triggers.Trigger;
import com.interrupt.dungeoneer.game.Game;
import com.interrupt.dungeoneer.game.Level;
import com.interrupt.dungeoneer.tiles.Tile;
import com.interrupt.dungeoneer.input.Actions;
import com.interrupt.dungeoneer.overlays.Overlay;
import com.interrupt.dungeoneer.overlays.OverlayManager;

/**
 * Moving and aiming from above.
 *
 * In first person the walking keys move the player relative to where they look, and the mouse turns them.
 * From above the keys move the player up, down, left and right on the screen, and the mouse moves a cursor
 * the player faces. So this sits between the keyboard and the game: the walking keys never reach the game
 * (which would walk relative to the facing), and the same push the game would give is given here, along the
 * screen. Two more keys turn the view a quarter round, and those are kept from the game as well: what the
 * game had on them (it has Q to drop and E to use) is given a key nobody has, for as long as the view from
 * above is on. Everything else goes through untouched.
 *
 * The cursor is this mod's own. The game keeps the real mouse pointer caught while playing, as it does in
 * first person, and that is left alone: the game's own rules about clicks then hold as they are (a click
 * with the pointer caught is an attack; with the inventory open the pointer is free and clicks are for it).
 *
 * It is one of the game's own kind of keyboard reader for the sake of one thing: as a window opens over the game,
 * the game lets go of every key that is down, but only if the reader in place is of that kind ({@link #clear}).
 */
final class Controls extends GameInput {
    private static final Actions.Action[] WALK = {
        Actions.Action.FORWARD, Actions.Action.BACKWARD, Actions.Action.STRAFE_LEFT, Actions.Action.STRAFE_RIGHT,
        Actions.Action.LOOK_UP, Actions.Action.LOOK_DOWN, Actions.Action.TURN_LEFT, Actions.Action.TURN_RIGHT,
    };

    private GameInput game;
    /** The controller. */
    Pad pad;
    /** While true the walking keys are kept from the game. */
    boolean swallow;
    private final boolean[] held = new boolean[300];

    /** The keys that turn the view, from the player's settings; 0 for none. */
    int turnLeftKey, turnRightKey;
    /** Quarters the player has asked the view to turn since {@link #turnTaken}: more than 0 to the left. */
    private int turnAsked;
    /**
     * The game's own keys that are this mod's while the view from above is on, the key each one's action has
     * moved to, and whether the game has been told that one is down.
     */
    private final int[] movedFrom = new int[2], movedTo = new int[2];
    private final boolean[] movedDown = new boolean[2];
    private int movedCount;
    /** Keys for an action that has had to move, in the order they are tried: by the left hand, and free in the game as it comes. */
    private static final int[] SPARE = {
        com.badlogic.gdx.Input.Keys.F, com.badlogic.gdx.Input.Keys.G, com.badlogic.gdx.Input.Keys.R, com.badlogic.gdx.Input.Keys.X,
        com.badlogic.gdx.Input.Keys.C, com.badlogic.gdx.Input.Keys.V, com.badlogic.gdx.Input.Keys.Z, com.badlogic.gdx.Input.Keys.T,
    };
    /** The keys of this mod's that are not the turning ones: an action is not moved onto one of them. */
    int[] ownKeys = {};

    /** The cursor, in pixels from the top left. */
    float cursorX = -1f, cursorY;
    /** The cursor in the level. */
    float levelX, levelY;
    /** Which way the player faces on screen (level x and y), for drawing them. */
    float faceX = 0f, faceY = 1f;
    /** What the cursor is on, or what is in reach to be used. */
    Entity target;
    /** True when the target was not under the cursor but picked for the player along the way they face. */
    boolean locked;
    /** True when the target is the thing the cursor is on, not one chosen for being near or ahead. */
    boolean pointed;
    /** Where the target monster is on screen (pixels from the top left) and about how big, for marking it. */
    float markX, markY, markSize;
    private final Vector3 aim = new Vector3(0f, 0f, 1f);
    private final Vector3 low = new Vector3(), high = new Vector3();
    /** Where on the level a shot is meant to pass: the thing aimed at, else the place the cursor is on. */
    float shotX, shotY;
    /** The monster a shot is meant for, if the cursor or the pad has picked one. */
    Entity shotFor;
    /** Above zero while and just after the player attacks: aiming then goes before using. */
    float eager;
    /** The player's setting. */
    boolean autoAim = true;
    /** How far along the facing a monster is aimed at without the cursor being on it. */
    private static final float LOCK_RANGE = 12f;

    /** Counts down from the last push of a walking key: above zero, the player is walking. */
    float moving;
    /** The way they were last pushed (level x and y), for drawing them. */
    float walkX = 0f, walkY = 1f;

    /** For the dev tools: a walk and a cursor without a keyboard or mouse. */
    float devWalkX, devWalkY;
    long devWalkUntil;
    boolean devCursor;

    InputProcessor wrap(GameInput input) {
        game = input;
        return this;
    }

    /**
     * A window has opened over the game, and takes the keys: none of them is down any more. Without this the key that
     * began a conversation stayed down for the game, and every page of it was turned in a frame each and the window
     * shut before it was seen; and a walking key let go under a window stayed down after it.
     */
    @Override
    public void clear() {
        java.util.Arrays.fill(held, false);
        java.util.Arrays.fill(movedDown, false);
        if (game != null) game.clear();
    }

    boolean wraps(InputProcessor processor) {
        return processor == this;
    }

    /** Called when the view from above comes on: keys already down are taken over from the game. */
    void takeOver() {
        Player p = Game.instance == null ? null : Game.instance.player;
        if (p != null) {
            // As they stood in first person.
            padX = (float) Math.sin(p.rot);
            padY = (float) Math.cos(p.rot);
        }
        swallow = true;
        if (game == null) return;
        for (Actions.Action action : WALK) {
            Integer key = Actions.keyBindings.get(action);
            if (key == null || key <= 0 || key >= held.length) continue;
            held[key] = Gdx.input.isKeyPressed(key);
            game.keysDown[key] = false;
        }
        // The game's keys may have been changed in its options since.
        release();
        move();
        for (int i = 0; i < movedCount; i++) {
            if (movedFrom[i] < game.keysDown.length) game.keysDown[movedFrom[i]] = false;
        }
        turnAsked = 0;
    }

    void letGo() {
        swallow = false;
        java.util.Arrays.fill(held, false);
        release();
        movedCount = 0;
        turnAsked = 0;
    }

    /** A moved action whose key is still down is let go for the game: it would never hear of it otherwise. */
    private void release() {
        for (int i = 0; i < movedCount; i++) {
            if (movedDown[i] && game != null) game.keyUp(movedFrom[i]);
            movedDown[i] = false;
        }
    }

    /**
     * Finds what the game has on the turning keys, and a key for each such action to move to. An action of
     * walking is not moved: a turning key set to one of those is the game's still, and turns nothing.
     */
    private void move() {
        movedCount = 0;
        for (int n = 0; n < 2; n++) {
            int key = n == 0 ? turnRightKey : turnLeftKey;
            if (key <= 0 || walks(key) || (n == 1 && key == turnRightKey) || !Actions.keyBindings.containsValue(key)) continue;
            for (int spare : SPARE) {
                boolean free = spare != turnLeftKey && spare != turnRightKey && !Actions.keyBindings.containsValue(spare);
                for (int own : ownKeys) free &= spare != own;
                for (int i = 0; i < movedCount; i++) free &= spare != movedTo[i];
                if (!free) continue;
                movedFrom[movedCount] = key;
                movedTo[movedCount++] = spare;
                break;
            }
        }
    }

    /** 1 for the key that turns the view to the left, -1 for the one that turns it to the right, else 0. */
    private int turns(int code) {
        if (code <= 0 || walks(code)) return 0;
        return code == turnLeftKey ? 1 : code == turnRightKey ? -1 : 0;
    }

    /** The game's key for the key pressed: its own, unless it is one an action has moved to. */
    private int gameKey(int code, boolean down) {
        for (int i = 0; i < movedCount; i++) {
            if (movedTo[i] != code) continue;
            movedDown[i] = down;
            return movedFrom[i];
        }
        return code;
    }

    /** The key a player presses for one of the game's: its own, unless the view from above has moved its action. */
    int playerKey(int code) {
        for (int i = 0; swallow && i < movedCount; i++) {
            if (movedFrom[i] == code) return movedTo[i];
        }
        return code;
    }

    /** The key an action of the game's has moved to while the view from above is on, by its name, or null if it has not moved. */
    String movedName(Actions.Action action) {
        Integer key = Actions.keyBindings.get(action);
        if (key == null || !swallow) return null;
        int now = playerKey(key);
        if (now == key) return null;
        String name = com.interrupt.dungeoneer.input.ReadableKeys.keyNames.get(now);
        return name != null ? name : com.badlogic.gdx.Input.Keys.toString(now);
    }

    /** What the player is to be told of the turning keys as a game starts, after what else they are told; nothing with none set. */
    String turnHint() {
        if (turnLeftKey <= 0 && turnRightKey <= 0) return "";
        // On a line of its own: the game writes a message on one line however long it is, and off the screen's edge.
        StringBuilder s = new StringBuilder("\n");
        if (turnLeftKey > 0) s.append(com.badlogic.gdx.Input.Keys.toString(turnLeftKey));
        if (turnLeftKey > 0 && turnRightKey > 0) s.append(" and ");
        if (turnRightKey > 0) s.append(com.badlogic.gdx.Input.Keys.toString(turnRightKey));
        s.append(" turn the view");
        // What has had to move, by what the game calls it.
        for (Actions.Action action : new Actions.Action[] {Actions.Action.USE, Actions.Action.DROP, Actions.Action.JUMP, Actions.Action.INVENTORY, Actions.Action.MAP, Actions.Action.ATTACK}) {
            String name = movedName(action);
            if (name != null) s.append(", ").append(name).append(" is ").append(action.toString().toLowerCase());
        }
        return s.toString();
    }

    /** The quarters the view is to turn, asked for since this was last called. */
    int turnTaken() {
        int asked = turnAsked;
        turnAsked = 0;
        return asked;
    }

    /** Whether the game walks or turns the player with the key. */
    static boolean walks(int code) {
        for (Actions.Action action : WALK) {
            Integer key = Actions.keyBindings.get(action);
            if (key != null && key == code) return true;
        }
        return false;
    }

    private boolean down(Actions.Action action) {
        Integer key = Actions.keyBindings.get(action);
        return key != null && key > 0 && key < held.length && held[key];
    }

    /** What the player was last pointed with, to do it again within the same frame. */
    private Game aimedGame;
    private TopCamera aimedFrom;
    private LogicCamera aimedLook;
    private Sight aimedSight;
    private boolean again;

    /**
     * An attack just begun. The game hears of it after this mod's turn and shoots before the next one, so the
     * player is pointed anew here: not at the thing beside them they could have picked up, but at the enemy.
     */
    void pressed() {
        if (!swallow || game == null || aimedGame == null || aimedGame != Game.instance || !(game.isAttackPressed() || Pad.attackHeld()) || !playing(aimedGame)) return;
        again = true;
        try {
            aim(aimedGame, aimedFrom, aimedLook, aimedSight);
        } finally {
            again = false;
        }
    }

    @Override
    public boolean keyDown(int code) {
        if (pad != null) pad.other();
        if (swallow && walks(code)) {
            if (code > 0 && code < held.length) held[code] = true;
            return false;
        }
        if (swallow) {
            int turn = turns(code);
            if (turn != 0) {
                turnAsked += turn;
                return false;
            }
            code = gameKey(code, true);
        }
        boolean before = game.isAttackPressed(), taken = game.keyDown(code);
        if (!before) pressed();
        return taken;
    }

    @Override
    public boolean keyUp(int code) {
        if (code > 0 && code < held.length) held[code] = false;
        if (swallow) {
            if (turns(code) != 0) return false;
            code = gameKey(code, false);
        }
        return game.keyUp(code);
    }

    @Override
    public boolean keyTyped(char c) {
        return game.keyTyped(c);
    }

    @Override
    public boolean touchDown(int x, int y, int pointer, int button) {
        // With the inventory open the game itself makes touches out of the controller's button.
        if (pad != null && !game.showingGamepadCursor) pad.other();
        boolean before = game.isAttackPressed(), taken = game.touchDown(x, y, pointer, button);
        if (!before) pressed();
        return taken;
    }

    @Override
    public boolean touchUp(int x, int y, int pointer, int button) {
        return game.touchUp(x, y, pointer, button);
    }

    @Override
    public boolean touchDragged(int x, int y, int pointer) {
        return game.touchDragged(x, y, pointer);
    }

    @Override
    public boolean mouseMoved(int x, int y) {
        return game.mouseMoved(x, y);
    }

    @Override
    public boolean scrolled(int amount) {
        return game.scrolled(amount);
    }

    /** True while the game is running the player: not paused, not in a menu that takes the keys, not dead. */
    static boolean playing(Game g) {
        OverlayManager overlays = OverlayManager.instance;
        if (overlays != null) {
            if (overlays.shouldPauseGame()) return false;
            Overlay top = overlays.current();
            if (top != null && top.catchInput) return false;
        }
        return g.player != null && !g.player.isDead && !g.gameOver;
    }

    /** Once a frame, before the game's own turn: push the player along the screen. */
    void walk(Game g, TopCamera cam) {
        Player p = g.player;
        float mx = 0f, my = 0f;
        if (down(Actions.Action.STRAFE_RIGHT) || down(Actions.Action.TURN_RIGHT)) mx += 1f;
        if (down(Actions.Action.STRAFE_LEFT) || down(Actions.Action.TURN_LEFT)) mx -= 1f;
        if (down(Actions.Action.BACKWARD) || down(Actions.Action.LOOK_DOWN)) my += 1f;
        if (down(Actions.Action.FORWARD) || down(Actions.Action.LOOK_UP)) my -= 1f;
        if (System.currentTimeMillis() < devWalkUntil) {
            mx = devWalkX;
            my = devWalkY;
        }
        float length = (float) Math.sqrt(mx * mx + my * my), pace = 1f;
        if (length < 0.001f && pad.active) {
            // A stick not pushed all the way walks slower.
            mx = pad.move.x;
            my = pad.move.y;
            length = pad.move.len();
            pace = Math.min(1f, length);
        }
        findLadder(g.level, p);
        if (length < 0.001f) return;
        mx /= length;
        my /= length;
        // Across and down the screen, turned into the level's own directions.
        float across = mx, down = my;
        mx = cam.rightX * across - cam.upX * down;
        my = cam.rightY * across - cam.upY * down;
        moving = 0.25f;
        walkX = mx;
        walkY = my;

        // The game's own sums (Player.tick), with the screen's directions in place of the facing's.
        float walkVel = 0.05f;
        if (p.attackCharge > 0f) {
            float slow = Math.min(p.attackCharge / p.attackChargeTime, 1f);
            walkVel *= (float) (1.0 - 0.5f * slow * (1.2 - p.stats.DEX * 0.06f));
        }
        float delta = Math.min(Gdx.graphics.getDeltaTime(), 0.083f) * 60f * p.actorTimeScale;
        float push = walkVel * p.getWalkSpeed() * delta * Math.min(p.friction * 1.4f, 1f) * pace;
        if (onLadder) {
            push *= 0.5f;
            // In first person a ladder is climbed by walking into it looking up, and gone down looking down.
            // From above nobody looks up or down: walking into the ladder climbs it, walking away from it
            // goes down it, and the game holds the player on it meanwhile, as it does anyone on a ladder.
            float into = mx * ladderX + my * ladderY, step = CLIMB * delta;
            if (into > 0.3f) {
                Tile t = g.level.getTileOrNull((int) Math.floor(p.x), (int) Math.floor(p.y));
                if (t == null || p.z + p.collision.z + step < t.ceilHeight + 0.5f) p.z += step;
            } else if (into < -0.3f && !p.isOnFloor) {
                Tile t = g.level.getTileOrNull((int) Math.floor(p.x), (int) Math.floor(p.y));
                float least = t == null ? p.z - step : t.getFloorHeight(p.x, p.y) + 0.5f;
                p.z = Math.max(least, p.z - step);
                // Not walked off it meanwhile: that would be a fall.
                if (p.z > least + 0.02f) return;
            }
        }
        p.xa += mx * push;
        p.ya += my * push;
    }

    /** How fast a ladder is climbed, as the game has it: a tile and a bit each second. */
    private static final float CLIMB = 0.02f;
    /** A ladder in reach to be climbed, or none; and whether the player is on it, as the game counts that. */
    Ladder ladder;
    boolean onLadder;
    /** Which way along the ground is into that ladder: towards the wall it is fixed to. */
    private float ladderX, ladderY;
    private final Vector3 ladderArea = new Vector3();

    private void findLadder(Level level, Player p) {
        ladder = null;
        onLadder = false;
        Array<Entity> list = level.entities;
        float best = Float.MAX_VALUE;
        for (int i = 0; list != null && i < list.size; i++) {
            Entity e = list.get(i);
            if (!(e instanceof Ladder) || !e.isActive || e.collision == null) continue;
            if (Math.abs(e.x - p.x) > 1.6f || Math.abs(e.y - p.y) > 1.6f) continue;
            // Its foot is half a tile under its middle, like anything's; the player's too.
            if (p.z - 0.5f > e.z - 0.5f + e.collision.z + 0.3f || p.z - 0.5f + p.collision.z < e.z - 0.5f - 0.3f) continue;
            float dx = Math.max(0f, Math.abs(e.x - p.x) - e.collision.x - p.collision.x);
            float dy = Math.max(0f, Math.abs(e.y - p.y) - e.collision.y - p.collision.y);
            float far = Math.max(dx, dy);
            if (far > NEAR || far >= best) continue;
            best = far;
            ladder = (Ladder) e;
        }
        if (ladder == null) return;
        // The game's own measure of being on it (Ladder.tick): within a tenth of a tile of it all round.
        onLadder = best <= 0.1f;
        // It is thin the way it faces, and the wall is on the side where there is rock, or higher ground.
        boolean alongX = ladder.collision.x >= ladder.collision.y;
        float nx = alongX ? 0f : 1f, ny = alongX ? 1f : 0f;
        float ahead = ground(level, ladder.x + nx * 0.6f, ladder.y + ny * 0.6f), behind = ground(level, ladder.x - nx * 0.6f, ladder.y - ny * 0.6f);
        if (Math.abs(ahead - behind) < 0.2f) {
            // No telling from the ground: into it is from where the player is.
            float side = (ladder.x - p.x) * nx + (ladder.y - p.y) * ny;
            ahead = side >= 0f ? 1f : 0f;
            behind = 1f - ahead;
        }
        ladderX = ahead > behind ? nx : -nx;
        ladderY = ahead > behind ? ny : -ny;
    }

    /** How near a ladder the player is told of it. */
    private static final float NEAR = 0.45f;

    private static float ground(Level level, float x, float y) {
        Tile t = level.getTileOrNull((int) Math.floor(x), (int) Math.floor(y));
        return t == null || t.blockMotion ? 1000f : t.getFloorHeight(x, y);
    }

    /** For the dev tools. */
    String ladderDebug(Player p) {
        return (ladder == null ? "none" : onLadder ? "on" : "near") + " into " + ladderX + "," + ladderY + " floor " + p.isOnFloor
                + " col " + p.collision.x + " xa " + p.xa + " ya " + p.ya + " za " + p.za + " game " + p.isOnLadder;
    }

    /**
     * What to tell the player beside a ladder, or nothing. The game writes such a line across the middle of the
     * picture, where from above the player stands: this one is put so many lines lower, under them.
     */
    String ladderHint(Player p, int under) {
        if (ladder == null) return null;
        String BELOW = "";
        for (int i = 0; i < under; i++) BELOW += " \n";
        return onLadder && !p.isOnFloor ? BELOW + "WALK INTO THE LADDER : UP\nWALK AWAY FROM IT : DOWN" : BELOW + "WALK INTO THE LADDER : CLIMB";
    }

    /** Once a frame, before the game's own turn: move the cursor and point the player's eyes at what it is on. */
    void aim(Game g, TopCamera cam, LogicCamera logic, Sight sight) {
        Player p = g.player;
        Level level = g.level;
        aimedGame = g;
        aimedFrom = cam;
        aimedLook = logic;
        aimedSight = sight;
        int w = Math.max(1, Gdx.graphics.getWidth()), h = Math.max(1, Gdx.graphics.getHeight());
        if (cursorX < 0f) {
            cursorX = w * 0.5f;
            cursorY = h * 0.35f;
        }
        boolean caught = Gdx.input.isCursorCatched();
        // The mouse taken up again.
        if (pad.active && caught && Math.abs(Gdx.input.getDeltaX()) + Math.abs(Gdx.input.getDeltaY()) > 4) pad.other();
        boolean byPad = pad.active && !devCursor;
        // The mouse's way this frame is counted once, in the mod's own turn.
        if (byPad) {
            padCursor(p, cam, w, h);
        } else if (!devCursor && !again) {
            if (caught) {
                cursorX += Gdx.input.getDeltaX();
                cursorY += Gdx.input.getDeltaY();
            } else {
                cursorX = Gdx.input.getX();
                cursorY = Gdx.input.getY();
            }
        }
        cursorX = Math.max(0f, Math.min(w - 1f, cursorX));
        cursorY = Math.max(0f, Math.min(h - 1f, cursorY));
        // The cursor points at things about waist high above the floor the player stands on.
        cam.pick(cursorX, cursorY, w, h, p.z - 0.15f);
        levelX = cam.pickX;
        levelY = cam.pickY;

        float eye = p.z + p.getStepUpValue() + p.eyeHeight;
        float dx = levelX - p.x, dy = levelY - p.y;
        float far = (float) Math.sqrt(dx * dx + dy * dy);
        // With the inventory open the pointer is for the inventory: the player keeps facing as they were.
        boolean steering = steering();
        if (steering && far > 0.05f) {
            faceX = dx / far;
            faceY = dy / far;
        }
        if (!byPad) {
            // A controller taken up goes on from here.
            padX = faceX;
            padY = faceY;
        }

        Entity before = target;
        if (!byPad) {
            target = steering ? under(level, p, sight, cam, w, h) : null;
        } else {
            // A stick points a way, not at a thing: how far out its cross is says nothing of who is meant.
            boolean aiming = steering && !pad.look.isZero();
            target = !aiming ? null : autoAim ? about(level, p, sight, before) : under(level, p, sight, cam, w, h);
            if (!(target instanceof Monster)) target = null;
        }
        locked = byPad && autoAim && target != null;
        pointed = target != null;
        boolean attacking = game != null && game.isAttackPressed() || Pad.attackHeld();
        // A bow is let go by letting the button go: the aim has to outlast the press a little.
        if (attacking || p.attackCharge > 0f) eager = 0.4f;
        else eager = Math.max(0f, eager - Gdx.graphics.getDeltaTime());
        // What the cursor is on is for fighting and for picking out one thing among several. A door, a lever
        // or a thing on the floor that the player stands by is theirs to use wherever the cursor happens to
        // be, unless the cursor is on a monster or on another thing in reach.
        if (eager <= 0f && !(target instanceof Monster) && !(usable(target) && reach(target, p) < REACH * REACH)) {
            Entity by = inReach(level, p);
            if (by != null && by != target) {
                target = by;
                pointed = false;
            }
        }
        if (target == null && steering && autoAim) {
            // Nothing under the cursor: as in the oldest shooters, the player turns and the game aims up and
            // down, at the nearest monster standing in the way they face, however high or low it is.
            target = byPad ? about(level, p, sight, before) : ahead(level, p, sight);
            locked = target != null;
        }
        if (byPad && eager > 0f && target instanceof Monster) {
            // They fight who was picked for them, and are drawn facing them. With both sticks let go they stay so.
            float ex = target.x - p.x, ey = target.y - p.y, away = (float) Math.sqrt(ex * ex + ey * ey);
            if (away > 0.05f) {
                faceX = ex / away;
                faceY = ey / away;
                if (pad.look.isZero() && pad.move.isZero()) {
                    padX = faceX;
                    padY = faceY;
                }
            }
        }
        markSize = 0f;
        if (target instanceof Monster) {
            // A sprite is drawn with its middle at the thing's own height.
            cam.screen(target.x, target.z + target.yOffset, target.y, w, h, low);
            markX = low.x;
            markY = low.y;
            markSize = Math.max(0.5f, target.collision.x * 1.3f) * h / cam.tilesHigh;
        }
        // A thing to use that the player stands by, and whether it is one the game finds by its box: a door, a
        // lever, a button on a wall.
        boolean hand = target != null && eager <= 0f && usable(target) && reach(target, p) < REACH * REACH;
        boolean boxed = hand && !(target instanceof Item || target instanceof Stairs || target instanceof Actor) && target.collision != null;
        float tx = 0f, ty = 0f, tz = 0f, squareX = 0f, squareY = 0f;
        if (target != null) {
            tx = target.x;
            ty = target.y;
            tz = target instanceof Item ? target.z - 0.34f : target instanceof Stairs ? target.z : target.z + target.collision.z * 0.5f;
            // A gun's shot is a straight line from the eye, and the box it has to meet starts half a tile under
            // the thing's own height: aimed into that box, or it goes over the head of all but the tallest.
            if (target instanceof Monster && straight(p.GetHeldItem())) tz = clear(level, p, eye, target);
            if (boxed) {
                // Looked at squarely: at the part of it nearest the player, level with their eye. A door frame
                // or an arch round it is in the way of a look that comes at it steeply or from the side.
                float wide = Math.max(0f, target.collision.x - 0.25f), deep = Math.max(0f, target.collision.y - 0.25f);
                tx = Math.max(target.x - wide, Math.min(target.x + wide, p.x));
                ty = Math.max(target.y - deep, Math.min(target.y + deep, p.y));
                float foot = target.z - 0.4f, head = Math.max(foot, target.z - 0.6f + target.collision.z);
                tz = Math.max(foot, Math.min(head, eye));
                // A flat thing, a door or a button on a wall, straight at its face from the player's side of
                // it, wherever along it they stand: not past the jamb beside them.
                if (target.collision.x < target.collision.y * 0.6f && Math.abs(target.x - p.x) > 0.01f) {
                    squareX = target.x > p.x ? 1f : -1f;
                    tx = target.x;
                } else if (target.collision.y < target.collision.x * 0.6f && Math.abs(target.y - p.y) > 0.01f) {
                    squareY = target.y > p.y ? 1f : -1f;
                    ty = target.y;
                }
            }
            aim.set(tx - p.x, tz - eye, ty - p.y);
            if (squareX != 0f || squareY != 0f) aim.set(squareX, 0f, squareY);
            if (aim.len2() < 0.0004f) aim.set(faceX, -0.6f, faceY);
        } else {
            aim.set(faceX, 0f, faceY);
        }
        shotX = target != null ? tx : levelX;
        shotY = target != null ? ty : levelY;
        shotFor = target instanceof Monster ? target : null;
        aim.nor();
        if (Math.abs(aim.y) > 0.96f) {
            // Straight down or up would leave the camera without a side: lean it a little the way the player faces.
            aim.set(faceX * 0.28f, aim.y, faceY * 0.28f).nor();
        }
        // The player's own angles, as the game works them out from a direction (forward is sin, cos of rot).
        p.rot = (float) Math.atan2(aim.x, aim.z);
        p.yrot = (float) Math.max(-1.3, Math.min(1.3, Math.asin(aim.y)));
        // The game uses what is within arm's length of the eye, along the way it looks: in first person the
        // player walks up to a door until their nose is on it. Standing by it is enough from above, so for a
        // thing in reach the game's look starts a short arm's length before it.
        float ox = p.x, oy = eye, oz = p.y;
        if (hand) {
            float away = (float) Math.sqrt((tx - p.x) * (tx - p.x) + (tz - eye) * (tz - eye) + (ty - p.y) * (ty - p.y));
            // A boxed thing always from a good arm's length: the game takes the wall for what is looked at if
            // any of it is nearer than the thing by a tenth of the way, and a frame stands a little before a door.
            float arm = boxed ? LONG_ARM : ARM;
            if (away > arm || (boxed && away > 0.05f)) {
                ox = tx - aim.x * arm;
                oy = tz - aim.y * arm;
                oz = ty - aim.z * arm;
            }
        }
        logic.look(ox, oy, oz, aim);
    }

    /** A gun whose shot lands at once. One that throws something, or casts a spell, is aimed as a bow is. */
    private static boolean straight(Item held) {
        return held instanceof Gun && ((Gun) held).projectile == null && ((Gun) held).spell == null;
    }

    /** The parts of a monster a shot is tried at, from its feet (0) to its head (1): the middle if it can be. */
    private static final float[] PARTS = {0.5f, 0.72f, 0.9f, 0.25f};
    private final Ray shot = new Ray(new Vector3(), new Vector3());
    private final Vector3 met = new Vector3(), boxLow = new Vector3(), boxHigh = new Vector3();
    private final BoundingBox box = new BoundingBox();
    private Entity shotAt;
    private float shotPart;
    private long shotTime;
    /** The longest that took, in milliseconds, for the dev tools. */
    float shotCost;

    /**
     * The height to shoot a monster at. One up on a ledge has its middle behind the edge, seen from below, and
     * the game lets what lies on the floor stop a shot: a player looking for themselves would aim at its head.
     * The level and the things in it are asked in the way the gun will ask them.
     *
     * Asking for the walls on a line is slow where a level has many small pieces, as Doom's have, so it is done
     * once for all the parts, no further than the monster, and a few times a second.
     */
    private float clear(Level level, Player p, float eye, Entity target) {
        float foot = target.z - 0.5f, tall = target.collision.z;
        long now = System.currentTimeMillis();
        if (target == shotAt && now - shotTime < 150 && !again) return foot + tall * shotPart;
        shotAt = target;
        shotTime = now;
        shotPart = PARTS[0];
        if (GameManager.renderer == null) return foot + tall * shotPart;
        long began = System.nanoTime();
        Array<CollisionTriangle> walls = null;
        for (int i = 0; i < PARTS.length; i++) {
            float at = foot + tall * PARTS[i];
            shot.origin.set(p.x, eye, p.y);
            shot.direction.set(target.x - p.x, at - eye, target.y - p.y);
            float far = shot.direction.len() - target.collision.x;
            if (far <= 0.05f) break;
            shot.direction.nor();
            if (walls == null) walls = GameManager.renderer.GetCollisionTrianglesAlong(shot, far + 1f);
            if (Collidor.intersectRayTriangles(shot, walls, met, null) && shot.origin.dst(met) < far) continue;
            if (thingBefore(level, p, target, far)) continue;
            shotPart = PARTS[i];
            break;
        }
        shotCost = Math.max(shotCost, (System.nanoTime() - began) / 1e6f);
        return foot + tall * shotPart;
    }

    /** Whether the shot would meet another solid thing first. */
    private boolean thingBefore(Level level, Player p, Entity target, float far) {
        for (int i = 0; i < level.entities.size; i++) {
            Entity e = level.entities.get(i);
            if (e == null || e == target || e == p || !e.isSolid || e instanceof Sprite || e instanceof Light) continue;
            boxLow.set(e.x - e.collision.x, e.z - 0.5f, e.y - e.collision.y);
            boxHigh.set(e.x + e.collision.x, e.z - 0.5f + e.collision.z, e.y + e.collision.y);
            box.set(boxLow, boxHigh);
            if (Intersector.intersectRayBounds(shot, box, met) && shot.origin.dst(met) < far) return true;
        }
        return false;
    }

    /** How near a thing must be to be used from where the player stands, and how far before it the game's look at it starts. */
    private static final float REACH = 0.85f, ARM = 0.4f, LONG_ARM = 0.6f;

    /** A thing the use key does something to. */
    private static boolean usable(Entity e) {
        return e instanceof Item || e instanceof Door || e instanceof Stairs || e instanceof ButtonModel
                // A button painted on a wall or a door answers to the use key whatever kind of trigger it says it is.
                || e instanceof com.interrupt.dungeoneer.entities.triggers.ButtonDecal
                || (e instanceof Trigger && ((Trigger) e).triggerType == Trigger.TriggerType.USE)
                || (e instanceof Actor && !(e instanceof Monster) && ((Actor) e).getUseTrigger() != null);
    }

    /** How far along the ground a thing is from the player, squared: a door or a button from its nearest part, a door is a tile wide. */
    private static float reach(Entity e, Player p) {
        float dx = e.x - p.x, dy = e.y - p.y;
        if ((e instanceof Door || e instanceof ButtonModel || e instanceof com.interrupt.dungeoneer.entities.triggers.ButtonDecal) && e.collision != null) {
            // Not from further off than the game itself goes looking for things round the player.
            if (Math.abs(dx) > 1f || Math.abs(dy) > 1f) return Float.MAX_VALUE;
            dx = Math.max(0f, Math.abs(dx) - e.collision.x);
            dy = Math.max(0f, Math.abs(dy) - e.collision.y);
        }
        return dx * dx + dy * dy;
    }

    /**
     * The thing in sight nearest under the cursor, if the cursor is on one. Judged on the screen, where the
     * player sees it: a thing on a ledge or in the air is drawn well away from the floor under it.
     */
    private Entity under(Level level, Player p, Sight sight, TopCamera cam, int w, int h) {
        Entity best = null;
        float bestScore = 1f;
        Array<Entity> list = level.entities;
        if (list == null) return null;
        float perTile = h / cam.tilesHigh;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (e == null || e == p || !e.isActive || e.hidden) continue;
            if (e instanceof Sprite || e instanceof Light || e instanceof Particle) continue;
            if (!(e instanceof Actor || e instanceof Item || e instanceof Door || e instanceof Stairs || e.isSolid)) continue;
            if (Math.abs(e.x - p.x) > 24f || Math.abs(e.y - p.y) > 24f) continue;
            // From its foot to its head, as it stands on the screen.
            float foot, head;
            if (e instanceof Item) {
                foot = head = e.z - 0.3f;
            } else if (e instanceof Stairs) {
                foot = head = e.z;
            } else if (e instanceof Actor) {
                // As the sprite stands on the screen: its middle is at the thing's own height.
                foot = e.z + e.yOffset - 0.35f;
                head = e.z + e.yOffset + 0.35f;
            } else {
                foot = e.z;
                head = e.z + e.collision.z * 0.7f;
            }
            cam.screen(e.x, foot, e.y, w, h, low);
            cam.screen(e.x, head, e.y, w, h, high);
            float sx = high.x - low.x, sy = high.y - low.y, span = sx * sx + sy * sy;
            float t = span < 0.01f ? 0f : ((cursorX - low.x) * sx + (cursorY - low.y) * sy) / span;
            t = Math.max(0f, Math.min(1f, t));
            float dx = low.x + sx * t - cursorX, dy = low.y + sy * t - cursorY;
            float reach = Math.max(0.42f, e.collision.x + 0.22f) * perTile;
            float score = (dx * dx + dy * dy) / (reach * reach);
            if (score >= bestScore) continue;
            if (!sight.visible((int) Math.floor(e.x), (int) Math.floor(e.y))) continue;
            // A monster under the cursor wins over an item lying beside it.
            if (best instanceof Monster && !(e instanceof Monster)) continue;
            best = e;
            bestScore = score;
        }
        return best;
    }

    /** The nearest monster in sight standing in the way the player faces, at whatever height. */
    private Entity ahead(Level level, Player p, Sight sight) {
        Entity best = null;
        float bestAlong = LOCK_RANGE;
        Array<Entity> list = level.entities;
        if (list == null) return null;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (!(e instanceof Monster) || !e.isActive || e.hidden) continue;
            Monster m = (Monster) e;
            // Only what comes for the player: a trap lying in wait is a monster too, and is not to be pointed out.
            if (m.hp <= 0 || !m.hostile || m.speed <= 0f) continue;
            float dx = e.x - p.x, dy = e.y - p.y;
            float along = dx * faceX + dy * faceY;
            if (along < 0.15f || along >= bestAlong) continue;
            // A lane as wide as the monster and a little more, opening slightly with distance.
            float aside = Math.abs(dx * faceY - dy * faceX);
            if (aside > e.collision.x + 0.25f + along * 0.05f) continue;
            if (!sight.visible((int) Math.floor(e.x), (int) Math.floor(e.y))) continue;
            best = e;
            bestAlong = along;
        }
        return best;
    }

    /** True while the player is turned by the mouse or the sticks, and not a pointer moved over the inventory. */
    boolean steering() {
        if (devCursor) return true;
        return pad != null && pad.active && game != null ? !game.showingGamepadCursor : Gdx.input.isCursorCatched();
    }

    /** The way a controller has the player face (level x and y): where its right stick points, else where they last went. */
    private float padX = 0f, padY = 1f;

    /** Where the cursor would be for a mouse, by the sticks. */
    private void padCursor(Player p, TopCamera cam, int w, int h) {
        float height = p.z - 0.15f;
        cam.screen(p.x, height, p.y, w, h, low);
        if (!pad.look.isZero()) {
            // As far out as the stick is pushed: the picture leans that way too, as it does after a mouse.
            float length = pad.look.len(), out = h * (0.1f + 0.24f * length) / length;
            cursorX = low.x + pad.look.x * out;
            cursorY = low.y + pad.look.y * out;
            cam.pick(cursorX, cursorY, w, h, height);
            float dx = cam.pickX - p.x, dy = cam.pickY - p.y, far = (float) Math.sqrt(dx * dx + dy * dy);
            if (far > 0.05f) {
                padX = dx / far;
                padY = dy / far;
            }
            return;
        }
        if (!pad.move.isZero()) {
            float length = pad.move.len(), across = pad.move.x / length, down = pad.move.y / length;
            padX = cam.rightX * across - cam.upX * down;
            padY = cam.rightY * across - cam.upY * down;
        }
        cam.screen(p.x + padX * 1.2f, height, p.y + padY * 1.2f, w, h, high);
        cursorX = high.x;
        cursorY = high.y;
    }

    /**
     * The monster a controller's player means. A thumb is no mouse: so the nearest one a good way to either side
     * of where they face, less so while the right stick aims, and with both sticks let go one close by on any
     * side. Who was meant a moment ago is kept to, unless another is clearly nearer.
     */
    private Entity about(Level level, Player p, Sight sight, Entity before) {
        Entity best = null;
        float bestScore = Float.MAX_VALUE;
        boolean aiming = !pad.look.isZero(), idle = !aiming && pad.move.isZero();
        // The tangent of 15 degrees, and of 35.
        float wide = aiming ? 0.27f : 0.7f;
        Array<Entity> list = level.entities;
        if (list == null) return null;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (!(e instanceof Monster) || !e.isActive || e.hidden) continue;
            Monster m = (Monster) e;
            if (m.hp <= 0 || !m.hostile || m.speed <= 0f) continue;
            float dx = e.x - p.x, dy = e.y - p.y, far = (float) Math.sqrt(dx * dx + dy * dy);
            if (far >= LOCK_RANGE) continue;
            float along = dx * padX + dy * padY, aside = Math.abs(dx * padY - dy * padX);
            boolean within = along > 0f && aside <= e.collision.x + 0.25f + along * wide;
            if (!within && !(idle && far < 1.6f)) continue;
            // How far off the way they face it is counts, more so while that is aimed: one further off but just
            // there is meant before a near one at the edge.
            float off = far < 0.5f || along <= 0f ? 0f : Math.max(0f, aside - e.collision.x) / along / wide;
            float score = far * (1f + off * (aiming ? 3f : 1f));
            if (e == before) score *= 0.7f;
            if (score >= bestScore) continue;
            if (!sight.visible((int) Math.floor(e.x), (int) Math.floor(e.y))) continue;
            best = e;
            bestScore = score;
        }
        return best;
    }

    /** With nothing under the cursor, the nearest thing close enough to use: the use key works on what you stand by. */
    private Entity inReach(Level level, Player p) {
        Entity best = null;
        float bestFar = REACH * REACH;
        Array<Entity> list = level.entities;
        if (list == null) return null;
        for (int i = 0; i < list.size; i++) {
            Entity e = list.get(i);
            if (e == null || e == p || !e.isActive || !usable(e)) continue;
            // What a player talks to is a trigger standing in the person, and triggers are never drawn. The game
            // finds the solid ones, as it does here; the rest are set off by other things.
            if (e.hidden && !(e instanceof Trigger && e.isSolid)) continue;
            if (Math.abs(e.z - p.z) > 1.2f) continue;
            float dx = e.x - p.x, dy = e.y - p.y;
            float far = reach(e, p);
            // Things the player faces are preferred a little over things behind them.
            far *= dx * faceX + dy * faceY > 0f ? 0.7f : 1f;
            if (far < bestFar) {
                bestFar = far;
                best = e;
            }
        }
        return best;
    }
}
