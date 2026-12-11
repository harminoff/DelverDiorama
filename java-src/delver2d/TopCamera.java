package delver2d;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.interrupt.dungeoneer.entities.Player;
import com.interrupt.dungeoneer.game.Game;
import com.interrupt.dungeoneer.game.Level;
import com.interrupt.dungeoneer.gfx.GlRenderer;

/**
 * The camera the game draws the world with: above and to one side of the player, looking down at them at a
 * slant. Which side is the player's to choose, a quarter of the way round at a time ({@link #turn}).
 *
 * The game's renderer has one camera field, which it points out of the player's eyes every frame and then asks
 * to update itself. This camera is put in that field. When it is asked to update it throws away where the game
 * pointed it and looks down on the player from behind instead, so the game's own world, lighting, water,
 * sprites and particles are all drawn by the game's own code. Ceilings, and walls that face away, are not drawn
 * at all: the game does not draw the backs of things. Switched off ({@link #active} false) it is an ordinary
 * perspective camera.
 *
 * Three things the renderer does with its camera after the update are steered from here:
 *  - sprites are turned to face (minus) the camera's direction, with its height squashed to a tenth, so the
 *    direction left in the field is the one that leans them back a little towards the real eye;
 *  - things are culled and sorted by their distance to the camera's position, so the position left in the
 *    field is the player's, as in the first-person game, not the real eye point far overhead;
 *  - the first-person weapon is drawn after a second update. That update gets a matrix that puts everything
 *    off screen, so the weapon in the hand is not drawn at all.
 */
final class TopCamera extends PerspectiveCamera {
    /**
     * The one view there is, an isometric one: which way the camera looks along the ground (0 north, 45
     * north-west; the player turns it by quarters, to 135, 225 and 315), how steeply it looks down, its field
     * of view, and how far sprites lean back to meet it. The
     * lens is a wide one, from near by, not the flat one of a map: what stands higher is a little larger and
     * leans away from the middle of the screen, and the levels slide over one another as the camera moves.
     * (Not final: the dev tools try others.)
     */
    static float yawDegrees = 45f, pitchDegrees = 48f, fieldDegrees = 24f, leanDegrees = 22f;
    /** Where a turn asked for is to end, or NaN when the camera is not turning. */
    private static float yawTo = Float.NaN;
    /** How fast a turn closes: nine tenths of a quarter in a fifth of a second. */
    private static final float TURN = 11f;

    /**
     * Turns the view about the player by so many quarters: more than 0 to the left (what was on the left of
     * the screen comes to the top), less to the right. Asked again before it is done, it goes on from where
     * the turn was to end.
     */
    static void turn(int quarters) {
        if (quarters == 0) return;
        yawTo = (Float.isNaN(yawTo) ? yawDegrees : yawTo) + 90f * quarters;
    }

    /** Once a frame, before the world is drawn: a turn asked for goes on, quickly at first and gently to its end. */
    static void turning(float dt) {
        if (Float.isNaN(yawTo)) return;
        float left = yawTo - yawDegrees;
        if (Math.abs(left) > 0.3f) {
            yawDegrees += left * (1f - (float) Math.exp(-dt * TURN));
            return;
        }
        yawDegrees = ((yawTo % 360f) + 360f) % 360f;
        yawTo = Float.NaN;
    }
    /** What the first-person game's projection multiplies an up-and-down distance by; lights are sized to it. */
    private static final float LIGHT_SCALE = 1.43f * 0.72f; // a little under: lights reach further, seen from afar

    /** Up the screen and right across it, along the ground, in level x and y. */
    float upX, upY = -1f, rightX = 1f, rightY;
    /** A sprite's own "up" in the world: this much straight up, and this much along (upX, upY). */
    float leanUp = 1f, leanBack;
    float sin = 1f, cos;
    private float standing = Float.NaN;
    /** The player is on a ladder: set from outside, each frame. */
    boolean climbing;
    /** How far the player's ground may be above or below what the camera looks at, and how fast that closes. */
    private static final float BAND = 2.2f, DRIFT = 0.35f;
    /** The height of the ground under the player, followed quickly. */
    float head = Float.NaN;
    /**
     * The ground the world is cut off over: the player's, as it was when the cut last had to move, and that
     * followed softly. It moves when they have gone this far up from it, or this far down; or, having gone down
     * at all, stand under a ceiling more than so far under the cut.
     */
    private float held = Float.NaN, level = Float.NaN;
    private static final float RISE = 0.55f, FALL = 1.3f, ROOF = 1.1f;
    /** Where the world is cut off when no bridge brings the cut down. */
    float fullCut;
    /** The view without the cut: for drawing what is above it. */
    final Matrix4 plain = new Matrix4();

    /**
     * A little cold light on the world. Underground the renderer's base light is the colour library's own
     * black, and nothing else can be given to it: so that black is lifted from the update the game draws the
     * world with until the very next update the game asks of this camera (the one for the weapon in the hand),
     * which comes when the world and everything standing in it have been drawn and before anything else is.
     * Both ends are calls into this class. From above, pitch dark is not atmosphere, just nothing to see.
     *
     * Should the second update ever not come, the black is put back at the next chance and never lifted again.
     */
    private static boolean lifted, lightBroken;
    /** The player's setting: 0 none, 1 usual, 2 the most. */
    static float lightStrength = 1f;

    /** That light, by colour (0 red, 1 green, 2 blue). */
    static float baseLight(int colour) {
        return lightBroken ? 0f : BASE[colour] * Math.max(0f, Math.min(2f, lightStrength));
    }

    private static final float[] BASE = {0.085f, 0.095f, 0.14f};

    private static void liftLight() {
        if (lightBroken) return;
        float s = Math.max(0f, Math.min(2f, lightStrength));
        if (s <= 0f) return;
        com.badlogic.gdx.graphics.Color.BLACK.set(BASE[0] * s, BASE[1] * s, BASE[2] * s, 1f);
        lifted = true;
    }

    private static void dropLight() {
        if (!lifted) return;
        com.badlogic.gdx.graphics.Color.BLACK.set(0f, 0f, 0f, 1f);
        lifted = false;
    }

    /** Black put back with nothing held against the game: it has left play, and other screens draw as they like. */
    static void lightBack() {
        dropLight();
    }

    /** Any later chance to put black back. If it was still lifted, the closing update did not come. */
    static void lightLate() {
        if (!lifted) return;
        dropLight();
        lightBroken = true;
        System.out.println("[Delver Diorama] the game did not draw in the order expected: no base light from now on");
    }

    /** Run at the update the world is drawn with, and at the next one: the stretch in which the game picks what to draw. */
    Runnable opening, closing;
    /** Run at the update after those: the world is drawn, and the game's shadows on it are next. */
    Runnable shadows;

    private static void run(Runnable r) {
        if (r == null) return;
        try {
            r.run();
        } catch (Throwable error) {
            System.out.println("[Delver Diorama] camera: " + error);
        }
    }

    boolean active;
    /** About how many tiles fit between the top of the screen and the bottom. */
    float tilesHigh = 11f;
    /** What the camera looks at: level x, level y, and height. */
    float fx, fy, fh;
    /** How far from the player that is, towards the cursor; and how far a blow has thrown the picture. In the level's x and y: set from outside, each frame. */
    float leadX, leadY, joltX, joltY;
    /** The throw the picture was last drawn with. */
    private float joltedX, joltedY;
    /** The view as the world was drawn with it this frame. */
    final Matrix4 world = new Matrix4();
    /** True from the frame's world update until the after-world drawing has been done. */
    boolean frameOpen;
    /** Where the last {@link #pick} landed in the level. */
    float pickX, pickY;

    private final Vector3 eye = new Vector3(), target = new Vector3(), over = new Vector3(0f, 1f, 0f);
    private final Vector3 a = new Vector3(), b = new Vector3();
    private int sinceMain = 99;
    private boolean fogTaken;

    TopCamera(PerspectiveCamera from) {
        super(from.fieldOfView, from.viewportWidth, from.viewportHeight);
        near = from.near;
        far = from.far;
        position.set(from.position);
        direction.set(from.direction);
        up.set(from.up);
        super.update(true);
    }

    @Override
    public void update() {
        update(true);
    }

    @Override
    public void update(boolean updateFrustum) {
        untell();
        if (!active) {
            if (toldNear) {
                near = gameNear;
                toldNear = false;
            }
            if (up.len2() < 0.25f) up.set(0f, 1f, 0f);
            sinceMain = 99;
            frameOpen = false;
            dropLight();
            run(closing);
            super.update(updateFrustum);
            return;
        }
        // The game sets "up" before its world update; it is left at zero here, so a set one marks that update.
        boolean main = up.len2() > 0.25f;
        sinceMain = main ? 0 : sinceMain + 1;
        if (sinceMain == 1) {
            // The pass that draws the weapon in the hand: nothing is to be seen through this. The world and
            // all that stands in it have been drawn by now.
            dropLight();
            run(closing);
            float[] v = combined.val;
            for (int i = 0; i < 16; i++) v[i] = 0f;
            v[Matrix4.M23] = 2f;
            v[Matrix4.M33] = 1f;
            return;
        }
        build();
        if (sinceMain == 2) run(shadows);
        if (main) {
            // The lens the world is drawn with, for whoever puts its depth right afterwards.
            float[] m = projection.val;
            seen[0] = m[Matrix4.M00];
            seen[1] = m[Matrix4.M11];
            seen[2] = m[Matrix4.M20];
            seen[3] = m[Matrix4.M21];
            seen[4] = m[Matrix4.M22];
            seen[5] = m[Matrix4.M23];
            seenNear = 1f;
            seenFar = eye.dst(target) + 60f;
            frameOpen = true;
            liftLight();
            run(opening);
        }
    }

    /** Where the player is, as the picture was last drawn. */
    private float hereX, hereY;

    private void build() {
        Game game = Game.instance;
        Player p = game == null ? null : game.player;
        if (p != null) {
            hereX = p.x;
            hereY = p.y;
            joltedX = joltX;
            joltedY = joltY;
            fx = hereX + leadX + joltX;
            fy = hereY + leadY + joltY;
            // The height followed is that of the ground the player last stood on, and softly: a jump does not
            // move the picture at all, and steps and stairs do not shake it.
            // On a ladder they stand on its rungs: the picture goes up and down it with them.
            if (p.isOnFloor || climbing || Float.isNaN(standing) || Math.abs(p.z - standing) > 2.5f) standing = p.z;
            float dt = Math.min(0.1f, com.badlogic.gdx.Gdx.graphics.getDeltaTime());
            // The world keeps still when the player goes down or up: it is the player who moves on the screen.
            // Only past a few steps' height does the picture follow, and it drifts back level with them slowly.
            if (Float.isNaN(head) || Math.abs(standing - fh) > 9f) {
                fh = standing;
                head = standing;
            }
            float ease = 1f - (float) Math.exp(-dt * 6f);
            if (standing > fh + BAND) fh += (standing - BAND - fh) * ease;
            else if (standing < fh - BAND) fh += (standing + BAND - fh) * ease;
            float drift = DRIFT * dt;
            if (p.isOnFloor) fh = Math.abs(standing - fh) <= drift ? standing : fh + Math.signum(standing - fh) * drift;
            head += (standing - head) * (1f - (float) Math.exp(-dt * 7f));
            // The cut does not go up and down with every step and terrace: every wall in the picture would. It
            // stays where it is until the player has gone up so far that it would come too close over their
            // head, or down so far that the walls before them stand too tall to see them by; or into a place
            // whose ceiling is so far under it that the place would be taken for a storey under rock.
            boolean move = Float.isNaN(held) || climbing || standing > held + RISE || standing < held - FALL;
            if (!move && standing < held && game.level != null) {
                com.interrupt.dungeoneer.tiles.Tile over = game.level.getTileOrNull((int) Math.floor(p.x), (int) Math.floor(p.y));
                move = over != null && held + CUT > over.ceilHeight + ROOF;
            }
            if (move) held = standing;
            if (Float.isNaN(level) || Math.abs(held - level) > 9f) level = held;
            level += (held - level) * (1f - (float) Math.exp(-dt * (climbing ? 7f : 4f)));
            if (Math.abs(held - level) < 0.003f) level = held;
        }
        float aspect = viewportHeight == 0f ? 1.6f : viewportWidth / viewportHeight;
        double yaw = Math.toRadians(yawDegrees), pitch = Math.toRadians(pitchDegrees), lean = Math.toRadians(leanDegrees);
        float FOV = fieldDegrees;
        upX = (float) -Math.sin(yaw);
        upY = (float) -Math.cos(yaw);
        rightX = (float) Math.cos(yaw);
        rightY = (float) -Math.sin(yaw);
        sin = (float) Math.sin(pitch);
        cos = (float) Math.cos(pitch);
        leanUp = (float) Math.cos(lean);
        leanBack = (float) Math.sin(lean);
        float tan = (float) Math.tan(Math.toRadians(FOV * 0.5f));
        float distance = tilesHigh * 0.5f / tan;
        projection.setToProjection(1f, distance + 60f, FOV, aspect);
        eye.set(fx - upX * distance * cos, fh + distance * sin, fy - upY * distance * cos);
        target.set(fx, fh, fy);
        eyeX = eye.x;
        eyeY = eye.z;
        view.setToLookAt(eye, target, over);
        // What is in view, and what is under the cursor, are worked out from the plain view: the cut one below
        // has a far side that leans so far over that its corners are no use for either.
        combined.set(projection);
        Matrix4.mul(combined.val, view.val);
        invProjectionView.set(combined);
        Matrix4.inv(invProjectionView.val);
        frustum.update(invProjectionView);
        plain.set(combined);
        // The world is cut off a little over the player's head, wherever the picture is looking.
        // Under a bridge it is cut off lower: under the bridge, so that it is the bridge that goes.
        float full = (Float.isNaN(level) ? fh : level) + CUT;
        fullCut = full;
        float want = Float.isNaN(lid) || Float.isNaN(standing) ? 0f : Math.max(0f, full - Math.max(lid - 0.04f, standing + 0.55f));
        sink += (want - sink) * (1f - (float) Math.exp(-Math.min(0.1f, com.badlogic.gdx.Gdx.graphics.getDeltaTime()) * 9f));
        if (Math.abs(want - sink) < 0.003f) sink = want;
        cutHeight = full - sink;
        if (cutOn) cutAway();
        combined.set(projection);
        Matrix4.mul(combined.val, view.val);
        // The whole matrix scaled: that changes nothing on screen (w is scaled too), but the game's shaders
        // measure light and fog in these numbers, and expect the first-person game's.
        float s = LIGHT_SCALE * tan;
        for (int i = 0; i < 16; i++) combined.val[i] *= s;
        world.set(combined);

        position.set(hereX, fh + 0.3f, hereY);
        direction.set(upX * leanUp, -leanBack * 10f, upY * leanUp).nor();
        up.setZero();

        // Fog is by the shaders' own depth number: clear round the player, fading far up the screen.
        GlRenderer.fogStart = depthNumber(hereX + upX * 10f, fh - 0.5f, hereY + upY * 10f);
        GlRenderer.fogEnd = depthNumber(hereX + upX * 22f, fh - 0.5f, hereY + upY * 22f);
        fogTaken = true;
    }

    /**
     * The camera's own fields say what the game needs of them while it draws the world: the player's place,
     * a direction that leans the sprites, no "up" (see the top of this class), and the first-person game's
     * near, far and angle of view, which the picture is not drawn with. Anything that works on the finished
     * picture and its depth afterwards, as another mod's filter may, reads those fields to find where in the
     * world a pixel is, and would get it all wrong. So once the world is drawn they are made to say what the
     * picture was really drawn with: the eye, far overhead, the way it looks, its near and far and its angle.
     *
     * The place, the direction and "up" go back ({@link #untell}) before the game runs again: sounds are
     * heard and sparks are made by how far the camera's place is. Not as the next frame starts, though, but
     * after everything else that is run then: a mod that reads the camera for its filter there as well is to
     * find the same camera both times, or it takes the view to have leapt between the two.
     */
    void tell() {
        if (!tellOn || told) return;
        told = true;
        heldAt.set(position);
        heldWay.set(direction);
        if (!toldNear) gameNear = near;
        toldNear = true;
        position.set(eye);
        direction.set(target).sub(eye).nor();
        // Short of the length the game gives it, so the next update is not taken for the game's world one.
        up.set(0f, 0.4f, 0f);
        near = seenNear;
        far = seenFar;
        fieldOfView = fieldDegrees;
        // Fog in distances from the eye, as in the first-person game: none in the picture, it is all near.
        GlRenderer.fogEnd = far;
        keepEyes();
        // Asked for now, while the frame is drawn, this is run after what the game and its mods ask for each
        // frame as that frame starts.
        com.badlogic.gdx.Gdx.app.postRunnable(back);
    }

    private final Runnable back = new Runnable() {
        @Override
        public void run() {
            untell();
        }
    };

    /**
     * The game's eyes get used to the light where the camera is, little by little each frame, when it puts
     * its finish on the picture: which is now, with the camera's place the eye's, far overhead. What they get
     * used to is to be the light where the player stands, as ever: so what they have got used to so far is
     * set a little off, by as much as this frame's step will be wrong.
     */
    private void keepEyes() {
        try {
            Game game = Game.instance;
            float step = 1.66f * com.badlogic.gdx.Gdx.graphics.getDeltaTime();
            if (game == null || game.level == null || !(step > 0f) || step > 0.9f) return;
            game.level.getLightColorAt(heldAt.x, heldAt.z, heldAt.y, null, light);
            float here = (light.r + light.g + light.b) / 2.75f;
            game.level.getLightColorAt(position.x, position.z, position.y, null, light);
            float there = (light.r + light.g + light.b) / 2.75f;
            GlRenderer.eyeAdaptationAmount += (here - there) * step / (1f - step);
        } catch (Throwable unable) {
            // The eyes get used to the light overhead, then.
        }
    }

    private final com.badlogic.gdx.graphics.Color light = new com.badlogic.gdx.graphics.Color();

    /** The camera's place, direction and "up" as the game is to find them: see {@link #tell}. */
    void untell() {
        if (!told) return;
        told = false;
        position.set(heldAt);
        direction.set(heldWay);
        up.setZero();
    }

    /**
     * Of the lens the world was drawn with this frame: its numbers across and up, and the four of its third
     * row, which is where the cut is ({@link #cutAway}); and the near and far side it has without the cut.
     */
    final float[] seen = new float[6];
    float seenNear = 1f, seenFar = 100f;
    private boolean told, toldNear;
    private float gameNear = 0.05f;
    private final Vector3 heldAt = new Vector3(), heldWay = new Vector3();
    /** For the dev tools. */
    static boolean tellOn = true;

    /** For the dev tools. */
    static boolean cutOn = true;

    /** For the dev tools: put together only when asked for, not each time the camera is set, many times a frame. */
    String debug() {
        return "fog " + GlRenderer.fogStart + ".." + GlRenderer.fogEnd + " here " + depthNumber(fx, fh - 0.5f, fy)
                + " w " + (combined.val[Matrix4.M30] * fx + combined.val[Matrix4.M31] * (fh - 0.5f) + combined.val[Matrix4.M32] * fy + combined.val[Matrix4.M33]);
    }

    private float depthNumber(float x, float height, float y) {
        float[] m = combined.val;
        return m[Matrix4.M20] * x + m[Matrix4.M21] * height + m[Matrix4.M22] * y + m[Matrix4.M23];
    }

    /**
     * Cuts the world off level, a little over the player's head: everything higher is not drawn, so roofs of
     * rock, tall walls and treetops between the eye and the player do not hide them. Done by leaning the near
     * side of the view volume over until it lies flat at that height (Lengyel's oblique near plane).
     */
    private void cutAway() {
        // The level plane "height = cutHeight", seen from the eye: everything under it is kept.
        plane.set(view).inv().tra();
        float[] t = plane.val;
        float px = 0f, py = -1f, pz = 0f, pw = cutHeight;
        float cx = t[Matrix4.M00] * px + t[Matrix4.M01] * py + t[Matrix4.M02] * pz + t[Matrix4.M03] * pw;
        float cy = t[Matrix4.M10] * px + t[Matrix4.M11] * py + t[Matrix4.M12] * pz + t[Matrix4.M13] * pw;
        float cz = t[Matrix4.M20] * px + t[Matrix4.M21] * py + t[Matrix4.M22] * pz + t[Matrix4.M23] * pw;
        float cw = t[Matrix4.M30] * px + t[Matrix4.M31] * py + t[Matrix4.M32] * pz + t[Matrix4.M33] * pw;
        if (cw >= 0f) return; // the eye is not above the cut: nothing to do
        float[] m = projection.val;
        float qx = (Math.signum(cx) + m[8]) / m[0];
        float qy = (Math.signum(cy) + m[9]) / m[5];
        float qz = -1f;
        float qw = (1f + m[10]) / m[14];
        float scale = 2f / (cx * qx + cy * qy + cz * qz + cw * qw);
        m[2] = cx * scale;
        m[6] = cy * scale;
        m[10] = cz * scale + 1f;
        m[14] = cw * scale;
    }

    private final Matrix4 plane = new Matrix4();
    /** Where the eye is over the level. */
    float eyeX, eyeY;
    /** The world is not drawn above this height. */
    float cutHeight;
    /** The underside of a deck the player is under, or NaN: set from outside, each frame. */
    float lid = Float.NaN;
    /** How far the cut has come down for that. */
    private float sink;
    /** How far over the player's middle the world is cut off. */
    static final float CUT = 1.45f;

    /** Gives the level its own fog back, after this view is switched off. */
    void giveFogBack(Level level) {
        if (!fogTaken) return;
        fogTaken = false;
        if (level == null) return;
        GlRenderer.fogStart = level.fogStart;
        GlRenderer.fogEnd = level.fogEnd;
    }

    /** Finds the place in the level, at a height, under a point of the screen (pixels from the top left). */
    void pick(float screenX, float screenY, float screenWidth, float screenHeight, float height) {
        float nx = screenX / screenWidth * 2f - 1f, ny = 1f - screenY / screenHeight * 2f;
        a.set(nx, ny, -1f).prj(invProjectionView);
        b.set(nx, ny, 1f).prj(invProjectionView);
        float fall = a.y - b.y;
        float t = Math.abs(fall) < 0.0001f ? 0f : (a.y - height) / fall;
        t = Math.max(0f, Math.min(1f, t));
        // Where the point would be with the picture still: a blow does not throw the player's aim.
        pickX = a.x + (b.x - a.x) * t - joltedX;
        pickY = a.z + (b.z - a.z) * t - joltedY;
    }

    /** Where a place in the level is on the screen: x and y in pixels from the top left, into out. */
    void screen(float x, float height, float y, float screenWidth, float screenHeight, Vector3 out) {
        out.set(x, height, y).prj(world);
        out.x = (out.x + 1f) * 0.5f * screenWidth;
        out.y = (1f - out.y) * 0.5f * screenHeight;
    }
}
