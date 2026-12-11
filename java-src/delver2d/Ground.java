package delver2d;

/**
 * Which tiles of the level stand, which are on their way in or out, and where each of those is on its way.
 *
 * Ground comes to the player and goes from them: a tile drops into place when it is first seen, in a wave out
 * from the player, and once they have left it behind and cannot see it any more it shakes loose and falls away,
 * the farthest first. Come back, and it comes back, from wherever it has got to. This is the timing of that, and
 * nothing else: the game's level, its rules and the player's memory of the place are as they always were, and
 * {@link World} does the drawing.
 */
final class Ground {
    private static final byte NONE = 0, COMING = 1, STANDING = 2, GOING = 3, GONE = 4;
    /** How long a tile takes to drop in and to fall away, in seconds. */
    private static final float IN = 0.46f, OUT = 0.95f;
    /** How much later the wave reaches each tile further out, coming and going. */
    private static final float WAVE_IN = 0.04f, WAVE_OUT = 0.05f;
    /** How long ground stays after the player has lost sight of it, at the least: a glance round a corner costs nothing. */
    private static final float LINGER = 0.6f;
    /** How high over its place a floor starts, and how far under it a tile has fallen when it is gone from sight. */
    private static final float HIGH = 2.4f, DEEP = 6f;
    /** What part of the way in is the fall; the rest is the bounce, and how high that goes. */
    private static final float LANDS = 0.68f, BOUNCE = 0.09f;
    /** What part of the way out a tile only shakes. */
    private static final float SHAKES = 0.2f;
    /** How long the floor is the lighter for having landed. */
    private static final float FLASH = 0.4f;
    /** This near the ground always stands; beyond this it need not be seen to go. */
    private static final float ALWAYS = 1.6f, OFF_SCREEN = 18f;

    /** For the dev tools: how fast this clock runs. */
    static float pace = 1f;

    private byte[] state = new byte[0];
    /** When each tile's way in or out starts, or when it landed; and where its way in starts from (under its place), or 0. */
    private float[] since = new float[0], from = new float[0];
    private float clock = 20f;

    /** Where the tile asked about last is: so much over its place, tilted so much along x and y, and how light it is. */
    float lift, tiltX, tiltY, tone;

    void reset(int tiles) {
        state = new byte[tiles];
        since = new float[tiles];
        from = new float[tiles];
    }

    void tick(float dt) {
        clock += dt * pace;
    }

    boolean stands(int id) {
        return state[id] == STANDING;
    }

    /** In one piece with the rest of the picture: standing, or about to go and not yet moving. */
    boolean still(int id) {
        return state[id] == NONE || state[id] == STANDING || (state[id] == GOING && clock < since[id]);
    }

    /**
     * Once a frame for each tile the player knows.
     *
     * @param wanted whether it is ground that should be there
     * @param far how many tiles off it is
     * @param moves whether tiles move at all; if not they are simply there
     */
    void settle(int id, boolean wanted, float far, boolean moves) {
        if (!moves || (wanted && far < ALWAYS)) {
            if (state[id] != STANDING) {
                state[id] = STANDING;
                since[id] = clock - FLASH;
            }
            return;
        }
        switch (state[id]) {
            case NONE:
            case GONE:
                if (wanted) come(id, clock + (far - ALWAYS) * WAVE_IN + chance(id, 0) * 0.07f, 0f);
                else state[id] = GONE;
                break;
            case COMING:
                if (clock >= since[id] + IN) {
                    state[id] = STANDING;
                    since[id] += IN;
                } else if (!wanted && clock < since[id]) {
                    state[id] = GONE;
                }
                break;
            case STANDING:
                if (wanted) break;
                state[id] = far > OFF_SCREEN ? GONE : GOING;
                since[id] = clock + LINGER + Math.max(0f, 14f - far) * WAVE_OUT + chance(id, 1) * 0.35f;
                break;
            default:
                if (clock >= since[id] + OUT) {
                    state[id] = GONE;
                } else if (wanted) {
                    if (clock < since[id]) {
                        state[id] = STANDING;
                        since[id] = clock - FLASH;
                    } else {
                        where(id, false);
                        come(id, clock, Math.min(-0.01f, lift));
                    }
                }
        }
    }

    private void come(int id, float at, float below) {
        state[id] = COMING;
        since[id] = at;
        from[id] = below;
    }

    /**
     * Works out where a tile that is not still is.
     *
     * @param rises whether it is rock, which comes up out of the ground where floor comes down on it
     * @return whether there is anything of it to see
     */
    boolean where(int id, boolean rises) {
        lift = tiltX = tiltY = 0f;
        tone = 1f;
        if (state[id] == GONE) return false;
        float t = (clock - since[id]) / (state[id] == COMING ? IN : OUT);
        if (t < 0f) return state[id] != COMING;
        if (t >= 1f) return state[id] == COMING;
        if (state[id] == COMING) {
            if (from[id] < 0f || rises) {
                float left = 1f - t;
                left *= left * left;
                lift = (from[id] < 0f ? from[id] : -HIGH) * left;
                tone = 1f - left;
                if (from[id] < 0f) {
                    // Caught as it fell: it rights itself on the way back up.
                    float fell = (float) Math.sqrt(Math.max(0f, (-from[id] - 0.05f) / DEEP));
                    tumble(id, fell * left);
                    tone = 1f - left * (1f - dusk(fell));
                }
            } else if (t < LANDS) {
                // Falling, faster and faster.
                float s = t / LANDS;
                lift = HIGH * (1f - s * s);
                tone = Math.min(1f, s * 2.2f);
            } else {
                float s = (t - LANDS) / (1f - LANDS);
                lift = BOUNCE * 4f * s * (1f - s);
            }
            return true;
        }
        if (t < SHAKES) {
            float s = t / SHAKES;
            lift = -0.05f * s;
            tiltX = 0.05f * s * (float) Math.sin(s * 19f + chance(id, 2) * 6f);
            tiltY = 0.05f * s * (float) Math.cos(s * 17f + chance(id, 3) * 6f);
            return true;
        }
        float s = (t - SHAKES) / (1f - SHAKES);
        lift = -0.05f - DEEP * s * s;
        tumble(id, s);
        tone = dusk(s);
        return true;
    }

    private void tumble(int id, float s) {
        tiltX = (chance(id, 2) - 0.5f) * 1.5f * s;
        tiltY = (chance(id, 3) - 0.5f) * 1.5f * s;
    }

    /** How light a tile still is that has fallen for that part of its time. */
    private static float dusk(float s) {
        return 1f - s * s;
    }

    /** Whether it comes from over its place, and so lies over whatever is there. */
    boolean above(int id, boolean rises) {
        return state[id] == COMING && from[id] >= 0f && !rises;
    }

    /** How much of the light of landing is still on a tile, 1 down to 0. */
    float flash(int id) {
        if (state[id] != STANDING) return 0f;
        float left = 1f - (clock - since[id]) / FLASH;
        return left <= 0f ? 0f : Math.min(1f, left) * Math.min(1f, left);
    }

    /** How far a tile has broken loose, 0 to 1: one that goes is seen to go, however dim the place it goes from. */
    float loose(int id) {
        if (state[id] == GOING) return Math.max(0f, Math.min(1f, (clock - since[id]) / (OUT * SHAKES)));
        return state[id] == COMING && from[id] < 0f ? Math.max(0f, 1f - (clock - since[id]) / IN) : 0f;
    }

    /** A number from 0 to 1 that is the tile's own, always the same: no two tiles go quite alike. */
    private static float chance(int id, int which) {
        int h = (id + 1) * 0x9E3779B1 + which * 0x85EBCA6B;
        h ^= h >>> 15;
        h *= 0xC2B2AE35;
        h ^= h >>> 13;
        return (h & 0xffff) / 65535f;
    }
}
