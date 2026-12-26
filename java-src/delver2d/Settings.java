package delver2d;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.files.FileHandle;
import com.interrupt.dungeoneer.game.Game;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The player's choices, kept in one small text file beside the game's own options (save/delver2d.txt): the
 * only file this mod ever writes. It is written once with everything at its default so that it can be found
 * and edited, and again when something is changed in the game: the tilt-shift and the zoom in play, all of it in
 * the window it has in Mod Tools ({@link SettingsWindow}). A line the mod cannot read is skipped and the default
 * stands.
 */
final class Settings {
    private static final String FILE = "save/delver2d.txt";

    int toggleKey = Input.Keys.F6, zoomOutKey = Input.Keys.MINUS, zoomInKey = Input.Keys.EQUALS;
    int tiltShiftKey = Input.Keys.F9;
    /** The keys that turn the view a quarter round, to the left and to the right. */
    int turnLeftKey = Input.Keys.Q, turnRightKey = Input.Keys.E;
    /** Buttons of a controller, as the game's own options number them; less than 0 for none. */
    int padViewButton = 6, padTiltShiftButton = 9, padMenuButton = 1, padJumpButton = 1;
    float zoom = 11f;
    /** 0 is the game's own darkness, 1 this mod's usual lift, 2 the most. */
    float baseLight = 1f;
    /** How near ground the player cannot see any more stays, in tiles; 0 keeps all of it. */
    float keepBehind = 6f;
    boolean autoAim = true, hideUnseen = true, buildAnimation = true;
    boolean healthBars = true, alertMarks = true, arrows = true, lightMeter = true, levelMarks = true, playerBar = true;
    boolean clearOverhead = true, terrainShading = true;
    /** The walls on the camera's side of a place stand as high as they are, with a window in them round you. */
    boolean standingWalls = true;
    boolean tiltShift, hitFlash = true, heightTints = true, figureLight = true;
    /** How far the picture goes towards the cursor, and how much a blow throws it: 0 not at all, 1 usual, 2 the most. */
    float lookAhead = 1f, screenShake = 1f;

    private boolean dirty, read;
    private float sinceChange;

    /** The key in use now: Doom Delver saves with F6 and loads with F9, so beside it F6 here is F7 and F9 is F11. */
    int toggleKey() {
        return toggleKey == Input.Keys.F6 && Doom.here() ? Input.Keys.F7 : toggleKey;
    }

    int tiltShiftKey() {
        return tiltShiftKey == Input.Keys.F9 && Doom.here() ? Input.Keys.F11 : tiltShiftKey;
    }

    /** Reads the file, the first time it is asked. */
    void ready() {
        if (read) return;
        read = true;
        load();
    }

    private void load() {
        try {
            FileHandle file = Game.getFile(FILE);
            if (!file.exists()) {
                write(file);
                return;
            }
            Map<String, String> read = new LinkedHashMap<String, String>();
            for (String line : file.readString("UTF-8").split("\\r?\\n")) {
                line = line.trim();
                int at = line.indexOf('=');
                if (line.isEmpty() || line.startsWith("#") || at < 1) continue;
                read.put(line.substring(0, at).trim().toLowerCase(), line.substring(at + 1).trim());
            }
            toggleKey = key(read.get("togglekey"), toggleKey);
            zoomOutKey = key(read.get("zoomoutkey"), zoomOutKey);
            zoomInKey = key(read.get("zoominkey"), zoomInKey);
            tiltShiftKey = key(read.get("tiltshiftkey"), tiltShiftKey);
            turnLeftKey = keyOrNone(read.get("turnleftkey"), turnLeftKey);
            turnRightKey = keyOrNone(read.get("turnrightkey"), turnRightKey);
            padViewButton = (int) number(read.get("padviewbutton"), padViewButton, -1f, 40f);
            padTiltShiftButton = (int) number(read.get("padtiltshiftbutton"), padTiltShiftButton, -1f, 40f);
            padMenuButton = (int) number(read.get("padmenubutton"), padMenuButton, -1f, 40f);
            padJumpButton = (int) number(read.get("padjumpbutton"), padJumpButton, -1f, 40f);
            zoom = number(read.get("zoom"), zoom, 7f, 22f);
            baseLight = number(read.get("baselight"), baseLight, 0f, 2f);
            autoAim = flag(read.get("autoaim"), autoAim);
            hideUnseen = flag(read.get("hideunseen"), hideUnseen);
            buildAnimation = flag(read.get("buildanimation"), buildAnimation);
            keepBehind = number(read.get("keepbehind"), keepBehind, 0f, 40f);
            if (keepBehind > 0f) keepBehind = Math.max(3f, keepBehind);
            healthBars = flag(read.get("healthbars"), healthBars);
            playerBar = flag(read.get("playerbar"), playerBar);
            alertMarks = flag(read.get("alertmarks"), alertMarks);
            arrows = flag(read.get("arrows"), arrows);
            lightMeter = flag(read.get("lightmeter"), lightMeter);
            levelMarks = flag(read.get("levelmarks"), levelMarks);
            clearOverhead = flag(read.get("clearoverhead"), clearOverhead);
            standingWalls = flag(read.get("standingwalls"), standingWalls);
            terrainShading = flag(read.get("terrainshading"), terrainShading);
            tiltShift = flag(read.get("tiltshift"), tiltShift);
            heightTints = flag(read.get("heighttints"), heightTints);
            figureLight = flag(read.get("figurelight"), figureLight);
            lookAhead = number(read.get("lookahead"), lookAhead, 0f, 2f);
            screenShake = number(read.get("screenshake"), screenShake, 0f, 2f);
            hitFlash = flag(read.get("hitflash"), hitFlash);
            // A file from an older version of the mod has not got every line, or has lines for the views and
            // the lens there were once a choice of, or for how high the near walls were once cut down to: it is
            // written out whole.
            if (!read.containsKey("tiltshift") || !read.containsKey("keepbehind") || read.containsKey("nearwalls") || !read.containsKey("standingwalls") || !read.containsKey("hitflash") || !read.containsKey("playerbar") || !read.containsKey("figurelight") || !read.containsKey("padviewbutton") || !read.containsKey("padjumpbutton") || !read.containsKey("turnleftkey") || read.containsKey("viewkey") || read.containsKey("view") || read.containsKey("seethroughwalls")) write(file);
        } catch (Throwable unreadable) {
            System.out.println("[Delver Diorama] settings not read, defaults used: " + unreadable);
        }
    }

    /** Something was changed in the game: written out once things have been still for a moment. */
    void changed() {
        dirty = true;
        sinceChange = 0f;
    }

    /** Everything as it is when the mod is new. */
    void defaults() {
        Settings fresh = new Settings();
        try {
            for (Field field : Settings.class.getDeclaredFields()) {
                int kind = field.getModifiers();
                if (!Modifier.isPrivate(kind) && !Modifier.isStatic(kind)) field.set(this, field.get(fresh));
            }
        } catch (IllegalAccessException never) {
            throw new IllegalStateException(never);
        }
        changed();
    }

    void tick(float dt) {
        if (!dirty) return;
        sinceChange += dt;
        if (sinceChange > 2f) saveNow();
    }

    void saveNow() {
        if (!dirty) return;
        dirty = false;
        try {
            write(Game.getFile(FILE));
        } catch (Throwable unwritable) {
            System.out.println("[Delver Diorama] settings not saved: " + unwritable);
        }
    }

    private void write(FileHandle file) {
        StringBuilder s = new StringBuilder();
        s.append("# Delver Diorama settings. They are changed inside the game: Mod Tools, on the main menu. This file can be edited too, with the game closed. Delete this file to get the defaults back.\n");
        s.append("# Keys are named as on the keyboard: F1 to F12, A to Z, 0 to 9, - and =, Tab, Home, End, Insert, ...\n");
        s.append("toggleKey = ").append(Input.Keys.toString(toggleKey)).append("\n");
        s.append("zoomOutKey = ").append(Input.Keys.toString(zoomOutKey)).append("\n");
        s.append("zoomInKey = ").append(Input.Keys.toString(zoomInKey)).append("\n");
        s.append("tiltShiftKey = ").append(Input.Keys.toString(tiltShiftKey)).append("\n");
        s.append("# Turn the view a quarter round. A key the game has for something of its own (as it has Q to drop and E to use) is this mod's while the view from above is on, and the game's action moves to a key nobody has: the mod says which as a game starts. To keep the game's keys as they are, name other keys here, or None\n");
        s.append("turnLeftKey = ").append(name(turnLeftKey)).append("\n");
        s.append("turnRightKey = ").append(name(turnRightKey)).append("\n");
        s.append("# Buttons of a controller, by the numbers the game's gamepad options show, or -1 for none: the view, tilt-shift, back in menus (in play, Doom Delver's menu), and jumping (1 is the left stick pressed beside Doom Delver)\n");
        s.append("padViewButton = ").append(padViewButton).append("\n");
        s.append("padTiltShiftButton = ").append(padTiltShiftButton).append("\n");
        s.append("padMenuButton = ").append(padMenuButton).append("\n");
        s.append("padJumpButton = ").append(padJumpButton).append("\n");
        s.append("# How many tiles fit up the screen, 7 to 22\n");
        s.append("zoom = ").append(Math.round(zoom * 10f) / 10f).append("\n");
        s.append("# Light on unlit places: 0 none (as dark as the game), 1 usual, up to 2\n");
        s.append("baseLight = ").append(baseLight).append("\n");
        s.append("# With nothing under the cursor, aim at the nearest monster in the way you face\n");
        s.append("autoAim = ").append(autoAim).append("\n");
        s.append("# Do not show monsters you cannot see from where you stand\n");
        s.append("hideUnseen = ").append(hideUnseen).append("\n");
        s.append("# Tiles drop into place as you first see them, and fall away once you have left them behind\n");
        s.append("buildAnimation = ").append(buildAnimation).append("\n");
        s.append("# How near you, in tiles, ground you cannot see any more stays and does not fall away: 3 or more, or 0 to keep all of it\n");
        s.append("keepBehind = ").append(keepBehind).append("\n");
        s.append("# The walls nearest the camera stand as high as they are, with a round window in them about you and about each monster you can see; false: they lie flat, and hide no floor\n");
        s.append("standingWalls = ").append(standingWalls).append("\n");
        s.append("# A health bar over each monster that has been hurt\n");
        s.append("healthBars = ").append(healthBars).append("\n");
        s.append("# Your own health bar over your head; off, it is the game's, in the corner of the screen\n");
        s.append("playerBar = ").append(playerBar).append("\n");
        s.append("# A mark over a monster at the moment it notices you\n");
        s.append("alertMarks = ").append(alertMarks).append("\n");
        s.append("# Arrows at the screen's edge towards monsters in sight but off the screen\n");
        s.append("arrows = ").append(arrows).append("\n");
        s.append("# A gem by the health bar that shows how well lit, and so how easily noticed, you are\n");
        s.append("lightMeter = ").append(lightMeter).append("\n");
        s.append("# An arrowhead beside a monster that stands higher or lower than you\n");
        s.append("levelMarks = ").append(levelMarks).append("\n");
        s.append("# Do not show vines, pipes and the like overhead (vines on back walls stay), nor the rock over low doorways and galleries, and cut the world off under a bridge you are under\n");
        s.append("clearOverhead = ").append(clearOverhead).append("\n");
        s.append("# Shade walls by the way they face, darker towards their foot, lift the floor you can walk on a little, dim ground below your level, light the brink of a drop that faces away, and shade stairs step by step\n");
        s.append("terrainShading = ").append(terrainShading).append("\n");
        s.append("# Tint ground by its height against yours, in plain steps: cooler and darker below you, warmer and lighter above (needs terrainShading)\n");
        s.append("heightTints = ").append(heightTints).append("\n");
        s.append("# Light you and the monsters to go with the floor you stand on, lighter at the head and darker at the feet; off, as the game lights them\n");
        s.append("figureLight = ").append(figureLight).append("\n");
        s.append("# How far the picture moves towards the cursor, to show more of where you aim: 0 not at all, 1 usual, up to 2\n");
        s.append("lookAhead = ").append(lookAhead).append("\n");
        s.append("# How much the picture shakes when you hit or are hit: 0 not at all, 1 usual, up to 2\n");
        s.append("screenShake = ").append(screenShake).append("\n");
        s.append("# Whoever is hit flashes white for a moment\n");
        s.append("hitFlash = ").append(hitFlash).append("\n");
        s.append("# Tilt-shift: the picture goes soft towards the top and the bottom of the screen, as a photograph of a small model does (the tilt-shift key switches it in the game)\n");
        s.append("tiltShift = ").append(tiltShift).append("\n");
        file.writeString(s.toString(), false, "UTF-8");
    }

    /** A key by its name, as it is written in the file; no key at all (0) is "None". */
    static String name(int key) {
        String known = key <= 0 ? null : Input.Keys.toString(key);
        return known == null ? "None" : known;
    }

    /** A key that may be left without one. */
    private static int keyOrNone(String name, int fallback) {
        return name != null && name.equalsIgnoreCase("none") ? 0 : key(name, fallback);
    }

    static int key(String name, int fallback) {
        if (name == null || name.isEmpty()) return fallback;
        for (int code = 0; code < 256; code++) {
            String known = Input.Keys.toString(code);
            if (known != null && known.equalsIgnoreCase(name)) return code;
        }
        return fallback;
    }

    private static float number(String text, float fallback, float low, float high) {
        if (text == null) return fallback;
        try {
            return Math.max(low, Math.min(high, Float.parseFloat(text)));
        } catch (NumberFormatException notOne) {
            return fallback;
        }
    }

    private static boolean flag(String text, boolean fallback) {
        if (text == null) return fallback;
        if (text.equalsIgnoreCase("true") || text.equalsIgnoreCase("yes") || text.equals("1")) return true;
        if (text.equalsIgnoreCase("false") || text.equalsIgnoreCase("no") || text.equals("0")) return false;
        return fallback;
    }
}
