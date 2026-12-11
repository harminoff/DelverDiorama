package delver2d;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.interrupt.dungeoneer.Art;
import com.interrupt.dungeoneer.gfx.TextureAtlas;

/**
 * The player seen from behind.
 *
 * The game was made to be looked at from the eyes of the one person it never shows, and draws everybody else
 * from the front only: there is no picture of anybody's back. So the backs are made here, out of the fronts. Seen
 * from behind a figure has the same outline, so arms, legs and blade stay as they are in each picture, and
 * only the head, the waistcoat and the belt are painted over, in colours taken from the front picture itself.
 * A pack that colours or enlarges the game's people so gets backs to match. Where the sheet has somebody else
 * altogether in that place there is nothing here that would fit them, and they are drawn from the front.
 */
final class Backs {
    /** The first picture that has a back, and how many there are from it on: standing, striking, being hurt. */
    private static final int FIRST = 48, COUNT = 12;
    /** How many dots wide and high the game's own pictures are. */
    private static final int SIZE = 32;
    /** Where on a picture the painting over starts. */
    private static final int LEFT = 7, TOP = 7;

    // What is painted over. A letter is a colour (see INKS), a dot is nothing there, a line is left as it was.
    private static final String[] HEAD = {
            ".....##.#....",
            "....####v#.#.",
            "...####v##v#.",
            "..vh##v##v#v.",
            ".vhh###v##shv",
            ".vhhm##v#mssv",
            ".vhhh####sssv",
            "##hhh#v##sss#",
            "#Rhhhh##hssRS",
            "#Rhhhh#vhssRS",
            "#Shhhm##hssS#",
            ".#hhhh##hshh#",
    };
    private static final String[] STAND = {
            "___vv#hhh#vv#",
            "___vvmmmmmmv#",
            "___vmmmrmmmv_",
            "___vmmmrmmmv_",
            "___vrmmrmmrv_",
            "___vrrrrrrrv_",
            "______######_",
            "______rrrrrr_",
            "______######_",
    };
    private static final String[] LUNGE = {
            "__vvv#hhh#vv_",
            "___vmmmmmmmv_",
            "___vmmmrmmmv_",
            "___mmmmrmmv__",
            "___mmmmrmrv__",
            "____mmmr_____",
            "_____####____",
            "_____rrrr____",
            "_____####____",
    };
    private static final String[] HURT = {
            "___vv#hhh#vv#",
            "___vvmmmmmmv#",
            "___vmmmrmmmv_",
            "___vmmmrmmmv_",
            "___rmmmrmmrv_",
            "___rrrrrrr#__",
            "_______##rr__",
            "_______rr##__",
            "_______#_____",
    };

    /** For each picture, what is painted under the head, and how much lower than in the first it all is. */
    private static final String[][] BODY = {STAND, STAND, STAND, STAND, STAND, STAND, LUNGE, LUNGE, HURT, HURT, HURT, HURT};
    private static final int[] LOWER = {0, -1, 0, -1, 0, 0, 1, 1, 0, 0, 0, 0};

    /** The colours, and a dot of the first picture (across, down) that has each. */
    private static final String INKS = "#vhmsRSr";
    private static final int[] INK_X = {12, 9, 10, 12, 12, 8, 8, 12}, INK_Y = {7, 10, 10, 10, 12, 15, 17, 23};

    /** The outline of the first picture, a row to a number: how the person these backs are for is known. */
    private static final int[] SHAPE = {
            0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x00000000, 0x000d0000,
            0x001fa000, 0x003ff000, 0x007ff300, 0x00fff380, 0x00fff3c0, 0x00fff3e0, 0x01fff3e0, 0x01fff3e0,
            0x01fff7f0, 0x01fff7f0, 0x00fffff0, 0x01ffffe0, 0x03ffffe0, 0x07ffffe0, 0x07ffffe0, 0x0fffffc0,
            0x0ffff000, 0x0ffff800, 0x0ffff800, 0x0ffff800, 0x07fff000, 0x03fff000, 0x00f0e000, 0x0000f000};
    /** How many dots of it may differ, for a pack that has smoothed its edges. */
    private static final int STRAY = 40;

    private Texture madeFrom, made;
    private final TextureRegion[] backs = new TextureRegion[COUNT];

    /** The back that goes with a picture of the sheet, or null where there is none. */
    TextureRegion of(TextureAtlas sheet, int picture) {
        if (picture < FIRST || picture >= FIRST + COUNT || sheet.texture == null) return null;
        // Made once, and again if the game loads its pictures anew (as when mods are switched on or off).
        if (sheet.texture != madeFrom) {
            dispose();
            madeFrom = sheet.texture;
            try {
                make(sheet);
            } catch (RuntimeException unreadable) {
                System.out.println("[Delver Diorama] the player has no back: " + unreadable);
                dispose();
                madeFrom = sheet.texture;
            }
        }
        return backs[picture - FIRST];
    }

    private void make(TextureAtlas sheet) {
        Pixmap fronts = Art.loadPixmap(sheet.filename);
        if (fronts == null) return;
        Pixmap into = null;
        try {
            int cell = sheet.columns > 0 ? fronts.getWidth() / sheet.columns : 0, dot = cell / SIZE;
            if (dot < 1 || cell % SIZE != 0 || fronts.getHeight() < ((FIRST + COUNT - 1) / sheet.columns + 1) * cell) return;
            if (!known(fronts, sheet.columns, cell, dot)) return;

            int[] inks = new int[INKS.length()];
            int firstX = FIRST % sheet.columns * cell, firstY = FIRST / sheet.columns * cell;
            for (int i = 0; i < inks.length; i++) {
                inks[i] = fronts.getPixel(firstX + INK_X[i] * dot + dot / 2, firstY + INK_Y[i] * dot + dot / 2);
            }
            // Sixteen to the row, as on the sheet: a size any graphics card takes.
            into = new Pixmap(cell * 16, cell, Pixmap.Format.RGBA8888);
            for (int n = 0; n < COUNT; n++) {
                int fromX = (FIRST + n) % sheet.columns * cell, fromY = (FIRST + n) / sheet.columns * cell;
                for (int y = 0; y < cell; y++) {
                    for (int x = 0; x < cell; x++) {
                        char c = over(n, x / dot, y / dot);
                        if (c == '.') continue;
                        int color = c == '_' ? fronts.getPixel(fromX + x, fromY + y) : inks[INKS.indexOf(c)];
                        if ((color & 0xff) != 0) into.drawPixel(n * cell + x, y, color);
                    }
                }
            }
            made = new Texture(into);
            made.setFilter(sheet.texture.getMinFilter(), sheet.texture.getMagFilter());
            for (int n = 0; n < COUNT; n++) backs[n] = new TextureRegion(made, n * cell, 0, cell, cell);
        } finally {
            fronts.dispose();
            if (into != null) into.dispose();
        }
    }

    /** What is painted over a dot of a picture. */
    private static char over(int n, int x, int y) {
        int column = x - LEFT, row = y - TOP - LOWER[n];
        if (column < 0 || row < 0 || column >= HEAD[0].length()) return '_';
        if (row < HEAD.length) return HEAD[row].charAt(column);
        row -= HEAD.length;
        return row < BODY[n].length ? BODY[n][row].charAt(column) : '_';
    }

    private static boolean known(Pixmap fronts, int columns, int cell, int dot) {
        int fromX = FIRST % columns * cell, fromY = FIRST / columns * cell, stray = 0;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                boolean there = (fronts.getPixel(fromX + x * dot + dot / 2, fromY + y * dot + dot / 2) & 0xff) > 127;
                if (there != (SHAPE[y] << x < 0)) stray++;
            }
        }
        return stray <= STRAY;
    }

    void dispose() {
        if (made != null) made.dispose();
        made = madeFrom = null;
        java.util.Arrays.fill(backs, null);
    }
}
