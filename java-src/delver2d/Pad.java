package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.lwjgl.LwjglApplication;
import com.badlogic.gdx.controllers.Controller;
import com.badlogic.gdx.controllers.ControllerAdapter;
import com.badlogic.gdx.controllers.Controllers;
import com.badlogic.gdx.controllers.PovDirection;
import com.badlogic.gdx.controllers.desktop.OisControllers;
import com.badlogic.gdx.controllers.desktop.ois.Ois;
import com.badlogic.gdx.controllers.desktop.ois.OisJoystick;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.interrupt.dungeoneer.GameApplication;
import com.interrupt.dungeoneer.game.Game;
import com.interrupt.dungeoneer.input.Actions;
import com.interrupt.dungeoneer.input.ControllerState;
import com.interrupt.dungeoneer.input.GamepadBinding;
import com.interrupt.dungeoneer.input.GamepadManager;
import com.interrupt.dungeoneer.input.ReadableKeys;
import com.interrupt.dungeoneer.overlays.LevelUpOverlay;
import com.interrupt.dungeoneer.overlays.Overlay;
import com.interrupt.dungeoneer.overlays.OverlayManager;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Map;

/**
 * A controller, from above.
 *
 * The game reads controllers itself, with buttons the player can choose in its options, and all of that is left
 * to it: attacking, using, the inventory, the hotbar, its menus. What it does with the sticks is walk and turn
 * as in first person. From above the left stick walks along the screen and the right one aims, so the sticks are
 * read here, as the player has them set in the game, and the game is given sticks at rest while it runs.
 *
 * The game leaves some buttons without a use, and those do what this mod has keys for: the view, the zoom, the
 * tilt-shift; with Doom Delver, its saving, loading and menu. A button the player has given to something in the
 * game's options keeps to that.
 */
final class Pad extends ControllerAdapter {
    /** True while the controller was used last, not the keyboard or mouse. */
    boolean active;
    /** The sticks, across and down the screen, at most 1 long: at rest they are 0. */
    final Vector2 move = new Vector2(), look = new Vector2();

    private final Controls controls;
    private final Settings settings;
    private PovDirection cross = PovDirection.center;
    private boolean viewPressed, tiltPressed, attacking, failed;
    private float loadHeld;
    private Game lookedFor;
    private boolean wasPaused;
    private int searches;
    private volatile boolean searching;
    volatile Ois found;
    private Integer promptKey;
    private String promptName;
    /** The button pressed last, by its number, or -1: for whoever chooses one by pressing it. */
    int last = -1;
    /** For the dev tools: how long the last look for a controller took, in milliseconds. */
    volatile float searchCost;

    Pad(Controls controls, Settings settings) {
        this.controls = controls;
        this.settings = settings;
    }

    private static ControllerState state() {
        return Game.gamepadManager == null ? null : Game.gamepadManager.controllerState;
    }

    /** Once a frame in a game, whichever view is on, before anything else reads a stick or a button. */
    void frame(Game game, float dt) {
        if (failed) {
            keyPrompt();
            return;
        }
        try {
            boolean playing = Controls.playing(game);
            find(game);
            listen();
            ControllerState state = state();
            if (state == null) {
                keyPrompt();
                return;
            }
            stick(state.rawMove.x, state.rawMove.y, move);
            stick(-state.rawLook.x, -state.rawLook.y, look);
            if (!playing || pointing(game)) {
                move.set(0f, 0f);
                look.set(0f, 0f);
            }
            if (!playing) viewPressed = tiltPressed = false;
            doom(game, dt);
            prompt(playing && active);
        } catch (Throwable problem) {
            // Without a controller the mod is whole: only this is given up.
            failed = true;
            active = false;
            move.set(0f, 0f);
            look.set(0f, 0f);
            System.out.println("[Delver Diorama] no controller from now on: " + problem);
        }
    }

    /** With no controller to name a button of, the line still names the key that using has moved to. */
    private void keyPrompt() {
        try {
            prompt(false);
        } catch (Throwable unable) {
            // The game's line names its own key, then.
        }
    }

    /**
     * Out of a game: what was changed is put back. The buttons are listened to from the main menu on, so that B goes
     * back in its windows too, and whoever begins a game with a controller is told of its buttons and not of keys.
     */
    void rest() {
        prompt(false);
        cross = PovDirection.center;
        loadHeld = 0f;
        if (failed) return;
        try {
            listen();
        } catch (Throwable problem) {
            failed = true;
            System.out.println("[Delver Diorama] no controller from now on: " + problem);
        }
    }

    /** After the game's own reader, so that what it has made of a button is known here. */
    private void listen() {
        if (Game.gamepadManager != null && !Controllers.getListeners().contains(this, true)) Controllers.addListener(this);
    }

    /** The game walks and turns the player by these, as in first person. It works them out anew each frame. */
    void still(Game game) {
        ControllerState state = state();
        if (state == null || pointing(game)) return;
        state.controllerMove.set(0f, 0f);
        state.controllerLook.set(0f, 0f);
    }

    /** The sticks are moving a pointer: the inventory is open. */
    static boolean pointing(Game game) {
        return game.input != null && game.input.usingGamepad && game.input.showingGamepadCursor;
    }

    /** The attack button of the controller is down. */
    static boolean attackHeld() {
        ControllerState state = state();
        return state != null && state.attack;
    }

    /** 1 to show less, -1 to show more, 0 neither. */
    int zoom() {
        return cross == PovDirection.north ? 1 : cross == PovDirection.south ? -1 : 0;
    }

    boolean viewTaken() {
        boolean was = viewPressed;
        viewPressed = false;
        return was;
    }

    boolean tiltTaken() {
        boolean was = tiltPressed;
        tiltPressed = false;
        return was;
    }

    /** The quarters the view is to turn, asked for with the cross since this was last called: more than 0 to the left. */
    int turnTaken() {
        int asked = turnAsked;
        turnAsked = 0;
        return asked;
    }

    private int turnAsked;

    /** The keyboard or the mouse was used. A stick held over says otherwise. */
    void other() {
        if (move.isZero() && look.isZero()) active = false;
    }

    private static void stick(float x, float y, Vector2 out) {
        float dead = Math.max(0.2f, Game.gamepadManager.deadzoneMagnitude == null ? 0f : Game.gamepadManager.deadzoneMagnitude);
        float length = (float) Math.sqrt(x * x + y * y);
        if (length <= dead) {
            out.set(0f, 0f);
            return;
        }
        // From nothing at the edge of the dead middle to 1 just short of the rim, which not every stick reaches.
        float to = Math.min(1f, (length - dead) / (0.95f - dead));
        out.set(x / length * to, y / length * to);
    }

    @Override
    public boolean buttonDown(Controller controller, int button) {
        active = true;
        last = button;
        attack();
        Game game = Game.instance;
        ControllerState state = state();
        if (state == null) return false;
        Overlay over = OverlayManager.instance == null ? null : OverlayManager.instance.current();
        boolean free = inGame(game) && Controls.playing(game) && over == null && !pointing(game);
        if (button == menuButton() && !taken(button)) {
            // In a menu the button that goes back, which the game knows of but never asks for.
            // Not on the main menu itself: there the game takes it to mean that the save chosen is to be erased.
            if (!free) {
                if (over != null || inGame(game)) state.menuButtonEvents.add(ControllerState.MenuButtons.CANCEL);
            } else if (Doom.here()) {
                Doom.menu();
            }
        }
        // The game can jump, but has no button for it, and forgets one given in its options when it is next started.
        if (free && button == jumpButton() && !taken(button) && jumps()) state.buttonEvents.add(Actions.Action.JUMP);
        if (free && button == settings.padViewButton && !taken(button)) viewPressed = true;
        if (free && button == tiltButton() && !taken(button)) tiltPressed = true;
        // Going back from the choice of a new level would lose the point there is to give: that is not offered.
        if (over instanceof LevelUpOverlay) {
            for (int i = state.menuButtonEvents.size - 1; i >= 0; i--) {
                if (state.menuButtonEvents.get(i) == ControllerState.MenuButtons.CANCEL) state.menuButtonEvents.removeIndex(i);
            }
        }
        return false;
    }

    @Override
    public boolean axisMoved(Controller controller, int axis, float value) {
        // A stick at rest is never quite at 0, and trembles.
        if (Math.abs(value) > 0.35f) active = true;
        attack();
        return false;
    }

    @Override
    public boolean povMoved(Controller controller, int pov, PovDirection to) {
        if (to != PovDirection.center) active = true;
        PovDirection was = cross;
        cross = to;
        Game game = Game.instance;
        boolean free = was != to && inGame(game) && Controls.playing(game) && !pointing(game);
        if (to == PovDirection.west && free && Doom.here()) Doom.ask("save");
        // Left and right on the cross turn the view, where Doom Delver has not got them for saving and loading.
        if (free && !Doom.here() && !Doom.mapOpen()) turnAsked += to == PovDirection.west ? 1 : to == PovDirection.east ? -1 : 0;
        return false;
    }

    /** A shot goes off before this mod's next turn: the player is pointed at once, as for a key. */
    private void attack() {
        boolean now = attackHeld();
        if (now && !attacking) controls.pressed();
        attacking = now;
    }

    private static boolean inGame(Game game) {
        GameApplication app = GameApplication.instance;
        return game != null && game.player != null && game.level != null && app != null && app.getScreen() == app.mainScreen;
    }

    /** Whether the player has given the button to something in the game's options. */
    private static boolean taken(int button) {
        return use(button) != null;
    }

    /** What the player has the button for in the game's options, or null. */
    static Actions.Action use(int button) {
        for (Map.Entry<Actions.Action, GamepadBinding> one : Actions.gamepadBindings.entrySet()) {
            if (one.getKey() == Actions.Action.MENU_CANCEL || one.getKey() == Actions.Action.MENU_SELECT) continue;
            GamepadBinding b = one.getValue();
            if (b != null && b.type == GamepadBinding.GamepadInputType.BUTTON && b.number == button) return one.getKey();
        }
        return null;
    }

    /** How long the cross is held to the right to load: what has been done since the last save goes with it. */
    private static final float LOAD_AFTER = 0.7f;

    private void doom(Game game, float dt) {
        boolean right = cross == PovDirection.east && Doom.here() && !pointing(game) && (game.player.isDead || Controls.playing(game));
        if (!right) {
            loadHeld = 0f;
            return;
        }
        if (loadHeld < 0f) return;
        if (loadHeld == 0f && !game.player.isDead) Game.ShowMessage("Hold to load your saved game", 1f);
        loadHeld += dt;
        if (loadHeld < LOAD_AFTER) return;
        loadHeld = -1f;
        Doom.ask("load");
    }

    /**
     * The game looks for controllers once, as it starts, and one switched on later is never found. If there is
     * none it is looked for again as a game begins and each time the game is paused. Windows can take ten seconds
     * to say what there is, so it is asked aside from the game; not more often, since what each look opens cannot
     * be closed.
     */
    private void find(Game game) throws Exception {
        boolean paused = OverlayManager.instance != null && OverlayManager.instance.shouldPauseGame();
        boolean due = game != lookedFor || paused && !wasPaused;
        lookedFor = game;
        wasPaused = paused;
        Ois seen = found;
        if (seen != null) {
            found = null;
            if (Controllers.getControllers().size == 0) adopt(seen);
        }
        if (!due || searching || searches >= 20 || Game.gamepadManager == null || Controllers.getControllers().size > 0) return;
        searches++;
        searching = true;
        final long window = OisControllers.getWindowHandle();
        Thread search = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    long began = System.nanoTime();
                    Ois looked = new Ois(window);
                    searchCost = (System.nanoTime() - began) / 1e6f;
                    if (!looked.getJoysticks().isEmpty()) found = looked;
                } catch (Throwable none) {
                    System.out.println("[Delver Diorama] could not look for a controller: " + none);
                } finally {
                    searching = false;
                }
            }
        }, "Delver Diorama controllers");
        search.setDaemon(true);
        search.start();
    }

    /** Hands what was found to the game's own reader of controllers, as that does when the window is made anew. */
    private void adopt(Ois seen) throws Exception {
        Object reader = reader();
        if (reader == null) {
            System.out.println("[Delver Diorama] a controller was found, but nothing that reads it");
            return;
        }
        Field ois = OisControllers.class.getDeclaredField("ois"), list = OisControllers.class.getDeclaredField("controllers");
        ois.setAccessible(true);
        list.setAccessible(true);
        Class<?> type = list.getType().getComponentType();
        Constructor<?> make = type.getDeclaredConstructor(OisControllers.class, OisJoystick.class);
        make.setAccessible(true);
        int count = seen.getJoysticks().size();
        Object all = java.lang.reflect.Array.newInstance(type, count);
        for (int i = 0; i < count; i++) {
            Object one = make.newInstance(reader, seen.getJoysticks().get(i));
            java.lang.reflect.Array.set(all, i, one);
            Controllers.getControllers().add((Controller) one);
        }
        list.set(reader, all);
        ois.set(reader, seen);
        if (count == 0) return;
        // What the game does with one it finds as it starts. This is to be told of a button after the game is.
        GamepadManager games = Game.gamepadManager;
        games.init();
        if (!Controllers.getListeners().contains(games, true)) {
            Controllers.removeListener(this);
            Controllers.addListener(games);
        }
        Game.ShowMessage("Controller found", 2f);
        System.out.println("[Delver Diorama] controller found: " + Controllers.getControllers().first().getName());
    }

    /** The library's reader of controllers. Nothing keeps it but its own turn in each frame. */
    static Object reader() throws Exception {
        for (String name : new String[]{"runnables", "executedRunnables"}) {
            Field field = LwjglApplication.class.getDeclaredField(name);
            field.setAccessible(true);
            Array<?> turns = (Array<?>) field.get(Gdx.app);
            synchronized (turns) {
                for (int i = 0; i < turns.size; i++) {
                    Object turn = turns.get(i);
                    if (turn == null || turn.getClass().getEnclosingClass() != OisControllers.class) continue;
                    Field owner = turn.getClass().getDeclaredField("this$0");
                    owner.setAccessible(true);
                    return owner.get(turn);
                }
            }
        }
        return null;
    }

    private static final String[] NAMES = {"A", "B", "X", "Y", "LB", "RB", "BACK", "START", "LS", "RS"};
    private static final String[] SONY = {"SQUARE", "X", "O", "TRIANGLE", "L1", "R1", "BACK", "START", "", "", "L3", "R3"};

    static String name(int button) {
        String[] names = sony() ? SONY : NAMES;
        return button >= 0 && button < names.length && !names[button].isEmpty() ? names[button] : "BUTTON " + button;
    }

    /** The game's own test for a controller whose buttons are numbered another way. */
    private static boolean sony() {
        Array<Controller> all = Controllers.getControllers();
        return all.size > 0 && all.first().getName() != null && all.first().getName().toLowerCase().contains("sony");
    }

    /** The usual ones are the same buttons on such a controller. */
    int menuButton() {
        return settings.padMenuButton == 1 && sony() ? 2 : settings.padMenuButton;
    }

    /** The one that goes back in menus, which has nothing to do in play, but for Doom Delver's menu: beside that, the left stick pressed. */
    int jumpButton() {
        if (settings.padJumpButton != 1) return settings.padJumpButton;
        return Doom.here() ? sony() ? 10 : 8 : sony() ? 2 : 1;
    }

    /** Whether there is jumping in this game: a mod can be without. */
    private static boolean jumps() {
        return Game.gameData != null && Game.gameData.playerJumpEnabled;
    }

    /**
     * What the player is told of the controller as a game starts, after the mod's name. In short lines: the game writes
     * each on one line however long it is, and off the edge of a small screen such as the Steam Deck's.
     */
    String hint() {
        StringBuilder s = new StringBuilder();
        if (settings.padViewButton >= 0) s.append(": ").append(name(settings.padViewButton)).append(" for first person");
        s.append("\nD-pad: up and down zoom").append(Doom.here() ? "" : ", left and right turn");
        int jump = jumpButton();
        if (jump >= 0 && !taken(jump) && jumps()) s.append("\n").append(name(jump)).append(" jumps");
        return s.toString();
    }

    int tiltButton() {
        return settings.padTiltShiftButton == 9 && sony() ? 11 : settings.padTiltShiftButton;
    }

    /**
     * The game's lines, "E: OPEN" and such, name the key to press: while a controller is used, its button; and
     * from above, where the game's key for it turns the view, the key that using has moved to.
     */
    private void prompt(boolean want) {
        Integer key = Actions.keyBindings.get(Actions.Action.USE);
        GamepadBinding use = Actions.gamepadBindings.get(Actions.Action.USE);
        want &= key != null && use != null && use.type == GamepadBinding.GamepadInputType.BUTTON;
        String name = want ? name(use.number) : key == null ? null : controls.movedName(Actions.Action.USE);
        if (promptKey != null && (name == null || !promptKey.equals(key))) {
            if (promptName == null) ReadableKeys.keyNames.remove(promptKey);
            else ReadableKeys.keyNames.put(promptKey, promptName);
            promptKey = null;
        }
        if (name == null) return;
        if (promptKey == null) {
            promptKey = key;
            promptName = ReadableKeys.keyNames.get(key);
        }
        ReadableKeys.keyNames.put(key, name);
    }
}
