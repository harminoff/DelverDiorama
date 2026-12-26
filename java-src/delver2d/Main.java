package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g3d.decals.DecalBatch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ArrayMap;
import com.badlogic.gdx.utils.Pool;
import com.interrupt.dungeoneer.GameApplication;
import com.interrupt.dungeoneer.GameManager;
import com.interrupt.dungeoneer.entities.Entity;
import com.interrupt.dungeoneer.entities.Item;
import com.interrupt.dungeoneer.entities.Monster;
import com.interrupt.dungeoneer.game.Game;
import com.interrupt.dungeoneer.gfx.DynamicLightSorter;
import com.interrupt.dungeoneer.gfx.GlRenderer;
import com.interrupt.dungeoneer.gfx.TextureAtlas;
import com.interrupt.dungeoneer.gfx.decals.DDecal;

import java.lang.reflect.Field;

/**
 * Delver Diorama: Delver played from straight above, as a top-down roguelike.
 *
 * Nothing of the game is replaced on disk. Once a frame, before the game's own turn, this:
 *  - puts a camera that looks straight down where the renderer keeps its camera ({@link TopCamera}), so the
 *    game draws its own world, lights, water, sprites and particles from above;
 *  - gives the game's rules a camera of their own that still looks out of the player's eyes at whatever the
 *    cursor is on ({@link LogicCamera}), so fighting, shooting, using and picking up work as they always do;
 *  - walks the player along the screen and aims them at the cursor ({@link Controls});
 *  - works out what the player can see ({@link Sight}), and after the game has drawn the world draws the
 *    wall tops, the dark over what is out of sight, and the player ({@link World}).
 *
 * F6 switches between this and the game's own first-person view at any time, and Q and E turn the view from
 * above a quarter round. It runs only where a code mod loader is set up (Harminoff's Mod Loader, or an older one in
 * delver.jar). If anything here fails a few times it switches itself off and the game carries on in first person.
 */
public final class Main implements Runnable {
    /** As the change notes of the Workshop item have it (workshop/changenotes.txt). */
    static final String VERSION = "1.1";
    private static final String STARTED = "delver2d.started";
    static volatile Main instance;

    TopCamera top;
    final LogicCamera logic = new LogicCamera();
    final Controls controls = new Controls();
    final Sight sight = new Sight();
    final World world = new World();
    final Veil veil = new Veil();
    final Settings settings = new Settings();
    final Pad pad = new Pad(controls, settings);
    final Hud hud = new Hud();
    final Feel feel = new Feel();
    private Field sorterField, opaqueField, transparentField, poolField;
    private Pool<DDecal> pool;
    private int unanswered;
    private TopCamera settled;
    private final Cursor cursor = new Cursor();
    private final int[] ownKeys = new int[4];
    private final TiltShift tiltShift = new TiltShift();
    private final com.badlogic.gdx.math.Vector3 focus = new com.badlogic.gdx.math.Vector3();

    /** The player's choice (F6). */
    boolean wanted = true;
    /** True while the view from above is what is on screen. */
    boolean on;
    private GlRenderer hooked;
    /** The colour of the game's own cross in the middle of the picture while that is hidden, and how solid it was. */
    private Color cross;
    private float crossAlpha;
    private Field crossField;
    private boolean crossUnknown;
    private Game greeted;
    private int failures;
    volatile String problem = "";

    @Override
    public void run() {
        // The mod in the mods folder and from the Workshop, both switched on, would both start: only the first does.
        if (System.getProperty(STARTED) != null) return;
        System.setProperty(STARTED, "yes");
        instance = this;
        Thread waiter = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    // Mods are loaded before or just as the game's window opens; wait until there is one.
                    while (Gdx.app == null) Thread.sleep(50);
                    Gdx.app.postRunnable(new Runnable() {
                        @Override
                        public void run() {
                            if (everyFrame()) Gdx.app.postRunnable(this);
                        }
                    });
                } catch (InterruptedException stopped) {
                    // The game is closing.
                }
            }
        }, "Delver Diorama");
        waiter.setDaemon(true);
        waiter.start();
        try {
            Dev.start(this);
        } catch (Throwable absent) {
            // The test tools are not part of the mod as players get it.
        }
        System.out.println("[Delver Diorama] " + VERSION + " code started");
    }

    /** False once it has given up. */
    private boolean everyFrame() {
        try {
            frame();
            return true;
        } catch (Throwable error) {
            return failed("frame", error);
        }
    }

    private boolean failed(String where, Throwable error) {
        problem = where + ": " + error;
        System.out.println("[Delver Diorama] " + problem);
        // Where it happened, within the mod: without that a report of it can hardly be acted on.
        StackTraceElement[] at = error.getStackTrace();
        for (int i = 0, shown = 0; i < at.length && shown < 6; i++) {
            if (!at[i].getClassName().startsWith("delver2d.") && shown > 0) break;
            System.out.println("[Delver Diorama]     at " + at[i]);
            shown++;
        }
        if (++failures < 3) return true;
        try {
            wanted = false;
            off(GameManager.renderer, Game.instance);
        } catch (Throwable ignored) {
            // Nothing more to put back.
        }
        System.out.println("[Delver Diorama] the view from above is off until the game restarts");
        try {
            Game.ShowMessage("Delver Diorama ran into a problem and switched itself off", 6f);
        } catch (Throwable ignored) {
            // No game to tell.
        }
        return false;
    }

    /**
     * Puts back whatever a frame's drawing has left changed. In play, anything left means the game does not draw
     * as this mod takes it to, and the mod stops changing it for good. The main menu and the like draw a world of
     * their own with the same camera, and in fewer steps: the first frame after play always leaves something, and
     * it means nothing.
     */
    private void late() {
        GameApplication app = GameApplication.instance;
        if (app != null && app.getScreen() == app.mainScreen) {
            TopCamera.lightLate();
            veil.late();
        } else {
            TopCamera.lightBack();
            veil.back();
        }
    }

    private void frame() throws Exception {
        // Nothing of the last frame's drawing is to be left standing.
        late();
        GameApplication app = GameApplication.instance;
        if (app == null || Game.inEditor) return;
        GlRenderer renderer = GameManager.renderer;
        Game game = Game.instance;
        boolean inGame = renderer != null && renderer.camera != null && app.getScreen() == app.mainScreen
                && game != null && game.player != null && game.level != null;
        if (!inGame) {
            pad.rest();
            off(renderer, game);
            // The buttons chosen for a controller count in the main menu's windows too.
            if (Game.gamepadManager != null) {
                settings.ready();
                tools();
            }
            settings.tick(Gdx.graphics.getDeltaTime());
            return;
        }
        settings.ready();
        settings.tick(Gdx.graphics.getDeltaTime());
        controls.pad = pad;
        controls.turnLeftKey = settings.turnLeftKey;
        controls.turnRightKey = settings.turnRightKey;
        ownKeys[0] = settings.toggleKey();
        ownKeys[1] = settings.tiltShiftKey();
        ownKeys[2] = settings.zoomOutKey;
        ownKeys[3] = settings.zoomInKey;
        controls.ownKeys = ownKeys;
        pad.frame(game, Math.min(Gdx.graphics.getDeltaTime(), 0.1f));
        // A key pressed in the settings' window is one being chosen.
        boolean keys = Gdx.graphics.getFrameId() - windowFrame > 1;
        if (keys && Gdx.input.isKeyJustPressed(settings.toggleKey()) || pad.viewTaken()) {
            wanted = !wanted;
            Game.ShowMessage(wanted ? "Top-down view" : "First-person view", 2f);
        }
        if ((keys && Gdx.input.isKeyJustPressed(settings.tiltShiftKey()) || pad.tiltTaken()) && wanted && top != null) {
            settings.tiltShift = !settings.tiltShift;
            settings.changed();
            Game.ShowMessage(settings.tiltShift ? "Tilt-shift on" : "Tilt-shift off", 2f);
        }
        boolean cutscene = renderer.cutsceneCamera != null && renderer.cutsceneCamera.isActive;
        if (!wanted || cutscene) {
            off(renderer, game);
            return;
        }

        // The world's update came last frame and this mod's drawing after it did not: the hook is gone.
        unanswered = on && top != null && top.frameOpen ? unanswered + 1 : 0;
        if (unanswered > 120) {
            unanswered = 0;
            throw new IllegalStateException("the game is not calling this mod's drawing");
        }
        hook(renderer);
        if (!on) {
            on = true;
            sight.forget();
            feel.forget();
            top.leadX = top.leadY = top.joltX = top.joltY = 0f;
            if (Gdx.input.getInputProcessor() == app.input) Gdx.input.setInputProcessor(controls.wrap(app.input));
            controls.takeOver();
        }
        // Screens and menus put the game's own keyboard reader back when they close.
        if (Gdx.input.getInputProcessor() == app.input) {
            Gdx.input.setInputProcessor(controls.wrap(app.input));
            controls.takeOver();
        }
        if (top != settled) {
            // A camera just made takes up the zoom the player left it at.
            settled = top;
            top.tilesHigh = settings.zoom;
        }
        showBar(renderer);
        hideCross(renderer);
        top.active = true;
        TopCamera.lightStrength = settings.baseLight;
        world.animate = settings.buildAnimation;
        world.keep = settings.keepBehind;
        world.standWalls = settings.standingWalls;
        world.shading = settings.terrainShading;
        world.tints = settings.heightTints;
        world.figures = settings.figureLight;
        veil.shadowless = settings.figureLight;
        world.feel = settings.hitFlash ? feel : null;
        world.lids = veil.lids;
        world.standers = veil.drawn;
        world.veil = veil;
        world.shape = veil.shape;
        controls.autoAim = settings.autoAim;
        Game.camera = logic;

        if (game != greeted) {
            greeted = game;
            if (pad.active) Game.ShowMessage("Delver Diorama" + pad.hint(), 7f);
            else Game.ShowMessage("Delver Diorama: " + Input.Keys.toString(settings.toggleKey()) + " first person, "
                    + Input.Keys.toString(settings.zoomOutKey) + " and " + Input.Keys.toString(settings.zoomInKey) + " zoom" + controls.turnHint(), 7f);
        }
        boolean playing = Controls.playing(game);
        boolean mapped = Doom.mapOpen();
        // The view turns a quarter round for each press: not under a menu, nor under Doom Delver's map.
        int turn = controls.turnTaken() + pad.turnTaken();
        if (playing && !mapped) TopCamera.turn(turn);
        TopCamera.turning(Math.min(Gdx.graphics.getDeltaTime(), 0.1f));
        if (playing) {
            float step = 1f + 1.5f * Math.min(Gdx.graphics.getDeltaTime(), 0.1f);
            float before = top.tilesHigh;
            int cross = Pad.pointing(game) ? 0 : pad.zoom();
            // Doom Delver's map is zoomed with the same keys, which it reads itself.
            if (mapped) {
                if (cross != 0) Doom.zoomMap(cross > 0 ? 1f / step : step);
                cross = 0;
                step = 1f;
            }
            if (Gdx.input.isKeyPressed(settings.zoomOutKey) || cross < 0) top.tilesHigh = Math.min(22f, top.tilesHigh * step);
            if (Gdx.input.isKeyPressed(settings.zoomInKey) || cross > 0) top.tilesHigh = Math.max(7f, top.tilesHigh / step);
            if (top.tilesHigh != before) {
                settings.zoom = top.tilesHigh;
                settings.changed();
            }
            controls.moving -= Gdx.graphics.getDeltaTime();
            controls.walk(game, top);
            pad.still(game);
        } else {
            controls.ladder = null;
            controls.onLadder = false;
        }
        top.climbing = controls.onLadder && !game.player.isOnFloor;
        sight.update(game.level, game.player);
        controls.aim(game, top, logic, sight);
        if (playing) world.arm(game.level, game.player, controls);
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.1f);
        if (playing) lead(dt);
        feel.update(game.level, game.player, sight, controls.eager > 0f, controls.faceX * top.rightX + controls.faceY * top.rightY,
                controls.faceX * top.upX + controls.faceY * top.upY, settings.screenShake, dt);
        // Up the screen is along the ground, which the camera sees at a slant.
        float up = feel.upNow / Math.max(0.2f, top.sin);
        top.joltX = top.rightX * feel.acrossNow + top.upX * up;
        top.joltY = top.rightY * feel.acrossNow + top.upY * up;

        Stage ui = Game.ui;
        if (ui != null) {
            if (cursor.getStage() != ui) {
                cursor.remove();
                ui.addActor(cursor);
            } else {
                cursor.toFront();
            }
            cursor.setVisible(playing && controls.steering());
        }
    }

    /** The zoom was changed other than by zooming: the camera takes it up. */
    void zoomChanged() {
        settled = null;
    }

    /** The last frame the settings' window was open in. */
    long windowFrame = -2;
    private boolean toolsLooked;

    /** Says in the log, once, if there is no Mod Tools to open the settings' window from. Nothing else here knows of it. */
    private void tools() {
        if (toolsLooked) return;
        toolsLooked = true;
        try {
            Class.forName("harminoff.modtools.ModTools", false, Main.class.getClassLoader());
        } catch (Throwable absent) {
            System.out.println("[Delver Diorama] Harminoff's Mod Loader is not among the mods that are on, so there is no window for the settings: they are in save/delver2d.txt");
        }
    }

    /** How far towards the cursor the picture goes at the usual setting, as a part of its height; and how much of the middle of the screen does nothing. */
    private static final float LEAD = 0.14f, LEAD_FROM = 0.25f;

    /**
     * The picture goes a little way towards the cursor, so that more is seen of where the player is aiming. By
     * where the cursor is on the screen, not in the level: the level moves under it as the picture does, and one
     * would chase the other. With the pointer out for the inventory the picture stays where it is.
     */
    private void lead(float dt) {
        if (!controls.steering()) return;
        float half = Math.max(1, Gdx.graphics.getHeight()) * 0.5f;
        float x = (controls.cursorX - Gdx.graphics.getWidth() * 0.5f) / half, y = (half - controls.cursorY) / half;
        float far = (float) Math.sqrt(x * x + y * y), wantX = 0f, wantY = 0f;
        float part = Math.max(0f, Math.min(1f, (far - LEAD_FROM) / (1f - LEAD_FROM)));
        if (part > 0f && settings.lookAhead > 0f) {
            float go = part * part * (3f - 2f * part) * LEAD * settings.lookAhead * top.tilesHigh / far;
            wantX = (top.rightX * x + top.upX * y) * go;
            wantY = (top.rightY * x + top.upY * y) * go;
        }
        float ease = 1f - (float) Math.exp(-dt * 4f);
        top.leadX += (wantX - top.leadX) * ease;
        top.leadY += (wantY - top.leadY) * ease;
    }

    /** Back to the game as it is without this mod. */
    private void off(GlRenderer renderer, Game game) {
        if (on) settings.saveNow();
        late();
        veil.rest();
        showBar(renderer);
        showCross();
        if (top != null) {
            top.active = false;
            top.giveFogBack(game == null ? null : game.level);
        }
        if (!on) return;
        on = false;
        if (renderer != null && Game.camera == logic) Game.camera = renderer.camera;
        controls.letGo();
        cursor.remove();
    }

    /**
     * With a bow, a wand or a thing to throw in hand the game draws a cross in the middle of the picture, where
     * first person aims. From above that is on the player, and the cursor is what aims. The colour is used for
     * nothing else.
     */
    private void hideCross(GlRenderer renderer) {
        if (crossUnknown) return;
        try {
            if (crossField == null) crossField = field("crosshairColor");
            Color theirs = (Color) crossField.get(renderer);
            if (theirs == cross || theirs == null) return;
            showCross();
            cross = theirs;
            crossAlpha = theirs.a;
            theirs.a = 0f;
        } catch (Exception absent) {
            // A game without it: the cross stays, and nothing else is the worse for it.
            crossUnknown = true;
        }
    }

    /** The picture in the game's font that the corner bar is filled with. Nothing else of the game's interface uses it. */
    private static final int BAR_FILL = 55;
    private TextureRegion nothing, barFrame, barFill;
    private TextureRegion[] barSheet;
    private Field barFont, barText, barHp, barMost;
    private boolean barUnknown;

    /**
     * The health bar in the corner is left out where this mod draws the player's over their head: for the stretch
     * of the frame in which the game draws its interface, the bar's pictures are empty ones and its numbers
     * blank. With the inventory or a menu open the mod's own is not drawn, and the game's is there as ever.
     */
    private void hideBar(GlRenderer renderer, Game game) {
        if (barUnknown || barFrame != null || renderer == null || renderer.healthBarTextureRegion == null) return;
        try {
            if (barMost == null) {
                barFont = field("fontAtlas");
                barText = field("healthText");
                barHp = field("lastDrawnHp");
                barMost = field("lastDrawnMaxHp");
            }
            TextureAtlas font = (TextureAtlas) barFont.get(renderer);
            TextureRegion[] sheet = font == null ? null : font.getSpriteRegions();
            if (sheet == null || sheet.length <= BAR_FILL) return;
            if (nothing == null) {
                Pixmap clear = new Pixmap(2, 2, Pixmap.Format.RGBA8888);
                nothing = new TextureRegion(new Texture(clear));
                clear.dispose();
            }
            // The numbers are written anew only when they are not the ones written last.
            barText.set(renderer, " ");
            barHp.setInt(renderer, game.player.hp);
            barMost.setInt(renderer, game.player.getMaxHp());
            barFrame = renderer.healthBarTextureRegion;
            renderer.healthBarTextureRegion = nothing;
            barSheet = sheet;
            barFill = sheet[BAR_FILL];
            sheet[BAR_FILL] = nothing;
        } catch (Exception absent) {
            // A game without one of them: its bar stays, beside the mod's.
            barUnknown = true;
        }
    }

    private void showBar(GlRenderer renderer) {
        if (barFrame == null) return;
        if (barSheet[BAR_FILL] == nothing) barSheet[BAR_FILL] = barFill;
        if (renderer != null && renderer.healthBarTextureRegion == nothing) renderer.healthBarTextureRegion = barFrame;
        barFrame = barFill = null;
        barSheet = null;
        try {
            if (renderer != null) barHp.setInt(renderer, Integer.MIN_VALUE);
        } catch (Exception absent) {
            barUnknown = true;
        }
    }

    private void showCross() {
        if (cross != null) cross.a = crossAlpha;
        cross = null;
    }

    /** Puts the camera from above in the renderer's camera field, and this mod's drawing after the world's. */
    @SuppressWarnings("unchecked")
    private void hook(GlRenderer renderer) throws Exception {
        // Everything is found and read before anything is changed: a game this does not fit is left as it is.
        if (poolField == null) {
            Field sorter = field("lightSorter"), opaque = field("opaqueSpriteBatches");
            Field transparent = field("transparentSpriteBatches"), decals = field("decalPool");
            sorterField = sorter;
            opaqueField = opaque;
            transparentField = transparent;
            poolField = decals;
        }
        Object theirs = poolField.get(renderer);
        boolean camera = renderer.camera instanceof TopCamera;
        if (camera && renderer == hooked && theirs == pool) return;
        if (!(theirs instanceof Pool)) throw new IllegalStateException("the renderer has no sprite pool");
        ArrayMap<String, DecalBatch> opaque = (ArrayMap<String, DecalBatch>) opaqueField.get(renderer);
        ArrayMap<String, DecalBatch> transparent = (ArrayMap<String, DecalBatch>) transparentField.get(renderer);

        if (!camera) {
            TopCamera made = new TopCamera(renderer.camera);
            // What the renderer made with its old camera in hand is made again with this one.
            sorterField.set(renderer, new DynamicLightSorter(made));
            renderer.camera = made;
            top = made;
            clearBatches(opaque);
            clearBatches(transparent);
        } else {
            top = (TopCamera) renderer.camera;
        }
        // The renderer hands its sprites back to its pool as the last thing it does to the world each frame:
        // its own pool is kept, with this mod's drawing added after that.
        if (theirs != pool) {
            pool = new After((Pool<DDecal>) theirs);
            poolField.set(renderer, pool);
        }
        top.opening = new Runnable() {
            @Override
            public void run() {
                Game game = Game.instance;
                veil.fade = settings.standingWalls && (world.hide & 33554432) == 0;
                if (on && game != null) veil.drop(game.level, game.player, sight, top, settings.hideUnseen, settings.clearOverhead);
                top.lid = on && game != null ? veil.lowest : Float.NaN;
            }
        };
        top.closing = new Runnable() {
            @Override
            public void run() {
                veil.lift();
            }
        };
        top.shadows = new Runnable() {
            @Override
            public void run() {
                if (on && Game.instance != null) veil.narrow(Game.instance.player);
            }
        };
        hooked = renderer;
        System.out.println("[Delver Diorama] the view from above is in place");
    }

    /** The renderer's own sprite pool, with this mod's drawing after the sprites have been handed back. */
    private final class After extends Pool<DDecal> {
        private final Pool<DDecal> theirs;

        After(Pool<DDecal> theirs) {
            super(1, 1);
            this.theirs = theirs;
        }

        @Override
        protected DDecal newObject() {
            return theirs.obtain();
        }

        @Override
        public DDecal obtain() {
            return theirs.obtain();
        }

        @Override
        public void free(DDecal decal) {
            theirs.free(decal);
        }

        @Override
        public void freeAll(Array<DDecal> used) {
            theirs.freeAll(used);
            afterWorld();
        }

        @Override
        public void clear() {
            theirs.clear();
        }

        @Override
        public int getFree() {
            return theirs.getFree();
        }
    }

    private static Field field(String name) throws Exception {
        Field f = GlRenderer.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static void clearBatches(ArrayMap<String, DecalBatch> batches) {
        if (batches == null) return;
        for (int i = 0; i < batches.size; i++) {
            try {
                batches.getValueAt(i).dispose();
            } catch (RuntimeException ignored) {
                // An old batch that will not be used again.
            }
        }
        batches.clear();
    }

    /** Called by the renderer's sprite pool: the world is drawn, the frame is not yet finished. */
    void afterWorld() {
        late();
        TopCamera cam = top;
        if (!on || cam == null || !cam.active || !cam.frameOpen) return;
        cam.frameOpen = false;
        Game game = Game.instance;
        if (game == null || game.player == null || game.level == null) return;
        try {
            // Beside a ladder, how it is climbed from above: the game has cleared its own line by now, and
            // written it again if the player is at something of the game's to use.
            focus.set(game.player.x, game.player.z - 0.5f, game.player.y).prj(cam.plain);
            float line = 0.25f * Game.GetUiSize() * 1.4f;
            int under = (int) Math.ceil((-focus.y * 0.5f * Gdx.graphics.getHeight() + line * 0.9f) / Math.max(4f, line));
            String hint = controls.ladderHint(game.player, Math.max(0, Math.min(12, under)));
            if (hint != null && Game.useMessage.size == 0) Game.ShowUseMessage(hint);
            world.draw(cam, sight, controls, game);
            if (settings.tiltShift) {
                // The sharp band lies across the picture where the player stands.
                focus.set(game.player.x, game.player.z, game.player.y).prj(cam.plain);
                tiltShift.draw(Math.min(0.8f, Math.max(0.2f, focus.y * 0.5f + 0.5f)));
            }
        } catch (Throwable error) {
            failed("drawing", error);
        }
        if (on && settings.playerBar && cursor.isVisible()) hideBar(GameManager.renderer, game);
        // For whoever works on the finished picture after this: its depth and its camera as they really are.
        // Only where there is somebody who could: the game itself keeps no depth that can be read.
        if (TopCamera.tellOn && filtered() && trueDepth.draw(cam.seen, cam.seenNear, cam.seenFar)) cam.tell();
    }

    final TrueDepth trueDepth = new TrueDepth();

    /** Whether the game puts a filter over the finished picture, as its options stand. */
    private static boolean filtered() {
        com.interrupt.dungeoneer.game.Options o = com.interrupt.dungeoneer.game.Options.instance;
        return o != null && o.enablePostProcessing && o.postProcessingQuality > 0 && o.postProcessFilter != null;
    }

    /** The cursor: a small cross where the player aims, coloured by what it is on. */
    private final class Cursor extends com.badlogic.gdx.scenes.scene2d.Actor {
        private final Vector2 at = new Vector2();

        Cursor() {
            setTouchable(Touchable.disabled);
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            GlRenderer renderer = GameManager.renderer;
            TextureRegion white = renderer == null ? null : renderer.flashRegion;
            Stage stage = getStage();
            showBar(renderer);
            if (white == null || stage == null || !on) return;
            try {
                hud.draw(batch, stage, white, Main.this);
            } catch (Throwable error) {
                batch.setColor(1f, 1f, 1f, 1f);
                failed("overlay", error);
            }
        }
    }
}
