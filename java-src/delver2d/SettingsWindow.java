package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.interrupt.dungeoneer.input.Actions;
import harminoff.modtools.LineRow;
import harminoff.modtools.ListRow;
import harminoff.modtools.ToolWindow;

import java.util.function.Consumer;

/**
 * The settings, in a window behind the Mod Tools button (tools/modtools.json names it): all that save/delver2d.txt
 * holds, on a few pages. What is changed counts from the next frame drawn, and is written to that file as the window
 * closes.
 *
 * This is the only class that names Mod Tools, which the loader's Workshop item brings. Nothing but the list of tools
 * makes one of these, so the mod is whole without that item.
 */
public final class SettingsWindow extends ToolWindow {
    private enum Page { ALL, PICTURE, GROUND, MARKS, KEYS, KEY, BUTTONS, BUTTON }

    private static final String[] KEYS = {"First person and back", "Tilt-shift", "Zoom out", "Zoom in", "Turn view left", "Turn view right"};
    private static final int TURN_LEFT = 4;
    private static final String[] BUTTONS = {"First person and back", "Tilt-shift", "Jump", "Back in menus"};
    private static final int JUMP = 2, BACK = 3;
    /** The furthest that ground is kept; one step more on the slider is all of it, which the file has as 0. */
    private static final float FURTHEST = 40f;

    private final Main main = Main.instance;
    private final Settings set = main.settings;
    private Page page = Page.ALL;
    /** Which of KEYS or BUTTONS is being chosen. */
    private int which;
    private LineRow pressed;
    private int pressedLast;

    public SettingsWindow() {
        super("Delver Diorama");
        set.ready();
    }

    // ---- The pages ----

    @Override
    protected void build() {
        pressed = null;
        switch (page) {
            case PICTURE: picture(); break;
            case GROUND: ground(); break;
            case MARKS: marks(); break;
            case KEYS: keys(); break;
            case KEY: key(); break;
            case BUTTONS: buttonsPage(); break;
            case BUTTON: button(); break;
            default: all();
        }
    }

    private void all() {
        title("Delver Diorama");
        about("The view from above. What you change here counts at once, and is kept.");
        button("The picture", () -> go(Page.PICTURE)).hint("Zoom, light, tilt-shift, and how the picture moves.");
        button("Walls and ground", () -> go(Page.GROUND)).hint("What is shown of the level, and how it is shaded.");
        button("Fighting and marks", () -> go(Page.MARKS)).hint("Aiming, health bars, and the other marks on the screen.");
        button("Keys", () -> go(Page.KEYS)).hint("The keys this view has: zoom, turning, first person.");
        button("Controller", () -> go(Page.BUTTONS)).hint("The controller buttons this view has.");
        footButton("Defaults", () -> ask("Put every setting of Delver Diorama back as it was when it was new?", "Put back", () -> {
            set.defaults();
            main.zoomChanged();
            say("Every setting is back as it was.");
            rebuild();
        })).hint("Puts every setting back as it was when the mod was new. It asks first.");
    }

    private void picture() {
        title("The picture");
        about("How the view from above looks.");
        slider("Zoom", 7f, 22f, 0.5f, set.zoom, to -> {
            set.zoom = to;
            main.zoomChanged();
            changed();
        }).reading(tiles -> tiles == Math.round(tiles) ? "" + Math.round(tiles) : "" + tiles)
                .hint("How many tiles fit up the screen: fewer is nearer. Also changed in play, by keys and the D-pad.");
        slider("Light in the dark", 0f, 2f, 0.05f, set.baseLight, to -> {
            set.baseLight = to;
            changed();
        }).reading(SettingsWindow::part).hint("Light on places nothing lights. Off is as dark as the game has them.");
        tick("Tilt-shift", set.tiltShift, on -> set.tiltShift = on,
                "The top and bottom of the picture go soft, as in a photograph of a small model.");
        slider("Look ahead", 0f, 2f, 0.05f, set.lookAhead, to -> {
            set.lookAhead = to;
            changed();
        }).reading(SettingsWindow::part).hint("How far the picture moves towards the cursor, to show more of where you aim.");
        slider("Shaking", 0f, 2f, 0.05f, set.screenShake, to -> {
            set.screenShake = to;
            changed();
        }).reading(SettingsWindow::part).hint("How much the picture shakes when you hit, are hit, or something blows up.");
        tick("Flash when hit", set.hitFlash, on -> set.hitFlash = on, "Whoever is hit flashes white for a moment.");
    }

    private void ground() {
        title("Walls and ground");
        about("What is shown of the level, and how it is shaded.");
        tick("See-through walls", set.standingWalls, on -> set.standingWalls = on,
                "Walls nearest the camera stand, with a round window about you and each monster you see. Off, they lie flat and hide no floor.");
        tick("Clear what hangs overhead", set.clearOverhead, on -> set.clearOverhead = on,
                "Leaves out vines, pipes and the rock over low doorways, and cuts the world off under a bridge you are under.");
        tick("Ground builds and falls", set.buildAnimation, on -> {
            set.buildAnimation = on;
            rebuild();
        }, "Tiles drop into place as you first see them, and fall away once you have left them behind.");
        slider("Ground kept", 3f, FURTHEST + 1f, 1f, set.keepBehind <= 0f ? FURTHEST + 1f : set.keepBehind, to -> {
            set.keepBehind = to > FURTHEST ? 0f : to;
            changed();
        }).reading(tiles -> tiles > FURTHEST ? "All" : Math.round(tiles) + " tiles").enabled(set.buildAnimation)
                .hint(set.buildAnimation ? "How near you ground that is out of sight stays. At All, none of it falls away."
                        : "Only for ground that builds and falls: with that off, all of it stays.");
        tick("Shade walls and ground", set.terrainShading, on -> {
            set.terrainShading = on;
            rebuild();
        }, "Walls by the way they face, ground below you darker, the brink of a drop lighter, stairs step by step.");
        tickBox("Tint ground by its height", set.heightTints, on -> {
            set.heightTints = on;
            changed();
        }).enabled(set.terrainShading).hint(set.terrainShading ? "Cooler and darker below you, warmer and lighter above, in plain steps."
                : "Needs the shading of walls and ground.");
        tick("Light people by the floor", set.figureLight, on -> set.figureLight = on,
                "You and the monsters are lit to go with the floor you stand on, with soft shadows. Off, as the game lights them.");
    }

    private void marks() {
        title("Fighting and marks");
        about("Aiming, and what is drawn over the picture to help.");
        tick("Aim at the nearest monster", set.autoAim, on -> set.autoAim = on,
                "With nothing under the cursor, you aim at the nearest monster in the way you face.");
        tick("Hide monsters out of sight", set.hideUnseen, on -> set.hideUnseen = on,
                "Monsters you could not see from where you stand are not shown.");
        tick("Your health over your head", set.playerBar, on -> set.playerBar = on,
                "Off, it is the game's own bar, in the corner of the screen.");
        tick("Light gem", set.lightMeter, on -> set.lightMeter = on,
                "A gem by your health that shows how well lit, and so how easily noticed, you are.");
        tick("Monsters' health", set.healthBars, on -> set.healthBars = on, "A bar over each monster that has been hurt.");
        tick("Mark a monster that notices you", set.alertMarks, on -> set.alertMarks = on, "A ! over it for a moment.");
        tick("Point to monsters off the screen", set.arrows, on -> set.arrows = on,
                "Arrows at the screen's edge towards monsters in your sight that the screen does not reach.");
        tick("Mark monsters higher or lower", set.levelMarks, on -> set.levelMarks = on,
                "A small arrowhead beside a monster that stands higher or lower than you.");
    }

    // ---- The keys ----

    private void keys() {
        title("Keys");
        about("Choose one to give it another key. Everything else has the game's own keys, in its options.");
        ListRow list = list(KEYS.length);
        for (int i = 0; i < KEYS.length; i++) {
            final int it = i;
            list.item(KEYS[i], keyName(key(i)), () -> {
                which = it;
                go(Page.KEY);
            });
        }
        text("A key the game has for something else turns the view while you are above, and the game's action moves to a free key. You are told which as a game starts.").dim();
    }

    private void key() {
        title(KEYS[which]);
        about("Press the key you want, or choose it here.");
        text("Press a key, or choose one. Now: " + keyName(key(which)));
        ListRow list = list(0);
        if (which >= TURN_LEFT) list.item("None", "", key(which) <= 0, () -> giveKey(0));
        for (int code : CHOICES) {
            if (!offered(code)) continue;
            final int it = code;
            list.item(keyName(code), keyUse(code), code == key(which), () -> giveKey(it));
        }
    }

    /** As the mod uses them: beside Doom Delver two of them are not as they are in the file. */
    private int key(int which) {
        switch (which) {
            case 0: return set.toggleKey();
            case 1: return set.tiltShiftKey();
            case 2: return set.zoomOutKey;
            case 3: return set.zoomInKey;
            case 4: return set.turnLeftKey;
            default: return set.turnRightKey;
        }
    }

    private void putKey(int which, int code) {
        switch (which) {
            case 0: set.toggleKey = code; break;
            case 1: set.tiltShiftKey = code; break;
            case 2: set.zoomOutKey = code; break;
            case 3: set.zoomInKey = code; break;
            case 4: set.turnLeftKey = code; break;
            default: set.turnRightKey = code;
        }
    }

    private void giveKey(int code) {
        int was = key(which), other = -1;
        for (int i = 0; i < KEYS.length && code > 0; i++) if (i != which && key(i) == code) other = i;
        // Each of them needs a key, but for the turning ones.
        if (other >= 0 && was <= 0 && other < TURN_LEFT) {
            say(keyName(code) + " is for: " + KEYS[other] + ". Give that another key first.");
            return;
        }
        putKey(which, code);
        if (other >= 0) putKey(other, was);
        changed();
        String use = other >= 0 || code <= 0 ? "" : keyUse(code);
        go(Page.KEYS);
        say(KEYS[which] + ": " + keyName(code) + "."
                + (other >= 0 ? " " + KEYS[other] + " has " + keyName(was) + " instead." : "")
                + (use.isEmpty() || which >= TURN_LEFT ? "" : " The game uses that key too (" + use + ")."));
    }

    /** What the key does already, in a few words. */
    private String keyUse(int code) {
        for (int i = 0; i < KEYS.length; i++) if (key(i) == code) return i == which ? "" : brief(KEYS[i]);
        for (Actions.Action action : Actions.keyBindings.keySet()) {
            Integer key = Actions.keyBindings.get(action);
            if (key != null && key == code) return words(action);
        }
        if (code >= Input.Keys.NUM_0 && code <= Input.Keys.NUM_9) return "hotbar";
        return code == Input.Keys.C ? "character" : "";
    }

    /** Not a walking key, nor one Doom Delver saves or loads with; and one whose name the file can hold. */
    private static boolean offered(int code) {
        if (Controls.walks(code)) return false;
        if (Doom.here() && (code == Input.Keys.F6 || code == Input.Keys.F9)) return false;
        return Settings.key(Settings.name(code), -1) == code;
    }

    private static final int[] CHOICES = choices();

    private static int[] choices() {
        int[] others = {Input.Keys.MINUS, Input.Keys.EQUALS, Input.Keys.LEFT_BRACKET, Input.Keys.RIGHT_BRACKET, Input.Keys.SEMICOLON,
            Input.Keys.APOSTROPHE, Input.Keys.COMMA, Input.Keys.PERIOD, Input.Keys.SLASH, Input.Keys.BACKSLASH, Input.Keys.GRAVE,
            Input.Keys.SPACE, Input.Keys.TAB, Input.Keys.BACKSPACE, Input.Keys.INSERT, Input.Keys.FORWARD_DEL, Input.Keys.HOME, Input.Keys.END,
            Input.Keys.PAGE_UP, Input.Keys.PAGE_DOWN, Input.Keys.SHIFT_LEFT, Input.Keys.SHIFT_RIGHT, Input.Keys.CONTROL_LEFT,
            Input.Keys.CONTROL_RIGHT, Input.Keys.ALT_LEFT, Input.Keys.ALT_RIGHT};
        int[] all = new int[12 + 26 + 10 + others.length + 10];
        int n = 0;
        for (int i = 0; i < 12; i++) all[n++] = Input.Keys.F1 + i;
        for (int i = 0; i < 26; i++) all[n++] = Input.Keys.A + i;
        for (int i = 0; i < 10; i++) all[n++] = Input.Keys.NUM_0 + i;
        for (int code : others) all[n++] = code;
        for (int i = 0; i < 10; i++) all[n++] = Input.Keys.NUMPAD_0 + i;
        return all;
    }

    /** In words where it is a sign: the game's letters have not got all of them. */
    private static String keyName(int code) {
        switch (code) {
            case Input.Keys.MINUS: return "Minus";
            case Input.Keys.EQUALS: return "Equals";
            case Input.Keys.LEFT_BRACKET: return "Left bracket";
            case Input.Keys.RIGHT_BRACKET: return "Right bracket";
            case Input.Keys.SEMICOLON: return "Semicolon";
            case Input.Keys.APOSTROPHE: return "Apostrophe";
            case Input.Keys.COMMA: return "Comma";
            case Input.Keys.PERIOD: return "Full stop";
            case Input.Keys.SLASH: return "Slash";
            case Input.Keys.BACKSLASH: return "Backslash";
            case Input.Keys.GRAVE: return "Key left of 1";
            case Input.Keys.BACKSPACE: return "Backspace";
            case Input.Keys.FORWARD_DEL: return "Delete";
            case Input.Keys.SHIFT_LEFT: return "Left Shift";
            case Input.Keys.SHIFT_RIGHT: return "Right Shift";
            case Input.Keys.CONTROL_LEFT: return "Left Ctrl";
            case Input.Keys.CONTROL_RIGHT: return "Right Ctrl";
            case Input.Keys.ALT_LEFT: return "Left Alt";
            case Input.Keys.ALT_RIGHT: return "Right Alt";
            default: return Settings.name(code);
        }
    }

    // ---- The controller ----

    private void buttonsPage() {
        title("Controller");
        about("Choose one to give it another button. Everything else has the game's own buttons, in its options.");
        ListRow list = list(BUTTONS.length);
        for (int i = 0; i < BUTTONS.length; i++) {
            final int it = i;
            list.item(BUTTONS[i], buttonName(button(i)), () -> {
                which = it;
                go(Page.BUTTON);
            });
        }
        text("The D-pad zooms" + (Doom.here() ? "" : " and turns the view") + ". The left stick walks, the right one aims.").dim();
    }

    private void button() {
        title(BUTTONS[which]);
        about(which == BACK ? "In play this button is free to jump with" + (Doom.here() ? ", but opens Doom Delver's menu." : ".")
                : "The game's own buttons are given in its options.");
        pressed = text(lastPressed());
        ListRow list = list(0);
        int now = button(which);
        list.item("None", "", now < 0, () -> giveButton(-1));
        for (int i = 0; i < 16 || i <= now; i++) {
            final int it = i;
            list.item(buttonName(i), buttonUse(i), i == now, () -> giveButton(it));
        }
    }

    private String lastPressed() {
        return "Press a button to find it. Last: " + (main.pad.last < 0 ? "none" : buttonName(main.pad.last));
    }

    /** As the mod uses them: some that are not changed go by the kind of controller, and by Doom Delver. */
    private int button(int which) {
        switch (which) {
            case 0: return set.padViewButton;
            case 1: return main.pad.tiltButton();
            case JUMP: return main.pad.jumpButton();
            default: return main.pad.menuButton();
        }
    }

    private void putButton(int which, int button) {
        switch (which) {
            case 0: set.padViewButton = button; break;
            case 1: set.padTiltShiftButton = button; break;
            case JUMP: set.padJumpButton = button; break;
            default: set.padMenuButton = button;
        }
    }

    private void giveButton(int button) {
        String game = gameUse(button);
        if (!game.isEmpty()) {
            say("The game has " + buttonName(button) + " for " + game + ". Change that in the game's options first.");
            return;
        }
        int was = button(which), other = -1;
        // Going back is for menus and the rest for play, so that one can share its button.
        for (int i = 0; i < BACK && button >= 0 && which != BACK; i++) if (i != which && button(i) == button) other = i;
        putButton(which, button);
        if (other >= 0) putButton(other, was);
        changed();
        go(Page.BUTTONS);
        say(BUTTONS[which] + ": " + buttonName(button(which)) + "."
                + (other >= 0 ? " " + BUTTONS[other] + " has " + buttonName(button(other)) + " instead." : ""));
    }

    private String buttonUse(int button) {
        String game = gameUse(button);
        if (!game.isEmpty()) return "game: " + game;
        for (int i = 0; i < BUTTONS.length; i++) if (i != which && button(i) == button) return brief(BUTTONS[i]);
        return "";
    }

    private static final Actions.Action[] USUAL = {Actions.Action.USE, null, Actions.Action.INVENTORY, Actions.Action.MAP,
        Actions.Action.ITEM_PREVIOUS, Actions.Action.ITEM_NEXT, null, Actions.Action.PAUSE};

    private static String gameUse(int button) {
        if (button < 0) return "";
        // The game has given no buttons out until it has found a controller: its usual ones, then.
        Actions.Action action = !Actions.gamepadBindings.isEmpty() ? Pad.use(button) : button < USUAL.length ? USUAL[button] : null;
        return action == null ? "" : words(action);
    }

    private static String buttonName(int button) {
        if (button < 0) return "None";
        String name = Pad.name(button);
        if (name.equals("LS") || name.equals("L3")) return "Left stick press";
        if (name.equals("RS") || name.equals("R3")) return "Right stick press";
        return name.startsWith("BUTTON") ? "Button " + button : name.length() > 2 ? name.charAt(0) + name.substring(1).toLowerCase() : name;
    }

    // ---- What the pages share ----

    private static String words(Actions.Action action) {
        switch (action) {
            case ITEM_NEXT:
            case ITEM_PREVIOUS: return "hotbar";
            default: return action.toString().toLowerCase().replace('_', ' ');
        }
    }

    /** Short enough for the right of a list. */
    private static String brief(String name) {
        return name.replace(" and back", "").replace("Turn view", "Turn");
    }

    /** A setting with 0 for not at all and 1 for the usual. */
    private static String part(float value) {
        return value < 0.01f ? "Off" : Math.round(value * 100f) + "%";
    }

    private void tick(String text, boolean on, Consumer<Boolean> to, String hint) {
        tickBox(text, on, now -> {
            to.accept(now);
            changed();
        }).hint(hint);
    }

    private void changed() {
        set.changed();
    }

    private void go(Page to) {
        page = to;
        say("");
        // Not the press that chose what to give a button to.
        main.pad.last = pressedLast = -1;
        rebuildFromTop();
    }

    @Override
    protected boolean onBack() {
        if (page == Page.ALL) return false;
        go(page == Page.KEY ? Page.KEYS : page == Page.BUTTON ? Page.BUTTONS : Page.ALL);
        return true;
    }

    @Override
    protected void onClosed() {
        set.saveNow();
    }

    @Override
    protected void everyFrame(float delta) {
        main.windowFrame = Gdx.graphics.getFrameId();
        if (page == Page.BUTTON && pressed != null && main.pad.last != pressedLast) {
            pressedLast = main.pad.last;
            pressed.set(lastPressed());
        }
        if (page != Page.KEY) return;
        for (int code : CHOICES) {
            // These go through the list.
            if (code == Input.Keys.TAB || code == Input.Keys.PAGE_UP || code == Input.Keys.PAGE_DOWN) continue;
            if (!Gdx.input.isKeyJustPressed(code)) continue;
            if (offered(code)) giveKey(code);
            else say(Controls.walks(code) ? keyName(code) + " is for walking." : keyName(code) + " is Doom Delver's.");
            return;
        }
    }
}
