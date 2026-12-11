package delver2d;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Array;
import com.interrupt.dungeoneer.game.Game;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * What this mod has to do with Doom Delver: whether its automap covers the view, and its saving, loading and menu
 * for a controller.
 *
 * All of it is known by name: that mod may not be there, and nothing here needs it. What cannot be read or
 * called is taken as not there.
 */
final class Doom {
    private static final String MAP = "doomdelver.automap.Automap";
    private static Field open;
    private static Method zoom;
    private static boolean unreadable;

    private Doom() {
    }

    /** Doom Delver's saving code says so when it starts. */
    static boolean here() {
        return System.getProperty("doomdelver.lives.started") != null;
    }

    /** "save" or "load", as its own keys do. */
    static void ask(String what) {
        call("doomdelver.lives.Main", "ask", what);
    }

    /** Its map menu. */
    static void menu() {
        call("doomdelver.menu.Menu", "open", null);
    }

    private static void call(String owner, String method, String with) {
        try {
            Class<?> type = Class.forName(owner);
            if (with == null) type.getMethod(method).invoke(null);
            else type.getMethod(method, String.class).invoke(null, with);
        } catch (Exception absent) {
            System.out.println("[Delver Diorama] Doom Delver does not answer: " + absent);
        }
    }

    /** The map is one of the things in the game's interface. The game goes on under it, so nothing of the game's own tells. */
    private static Actor map() {
        if (unreadable || Game.ui == null) return null;
        Array<Actor> all = Game.ui.getRoot().getChildren();
        for (int i = 0; i < all.size; i++) if (all.get(i).getClass().getName().equals(MAP)) return all.get(i);
        return null;
    }

    static boolean mapOpen() {
        Actor map = map();
        if (map == null) return false;
        try {
            if (open == null) {
                open = map.getClass().getDeclaredField("open");
                open.setAccessible(true);
            }
            return open.getBoolean(map);
        } catch (Exception changed) {
            unreadable = true;
            return false;
        }
    }

    /** Less than 1 to show less of the map, more to show more. */
    static void zoomMap(float by) {
        Actor map = map();
        if (map == null) return;
        try {
            if (zoom == null) {
                zoom = map.getClass().getDeclaredMethod("zoom", float.class);
                zoom.setAccessible(true);
            }
            zoom.invoke(map, by);
        } catch (Exception changed) {
            unreadable = true;
        }
    }
}
