package delver2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

/**
 * The camera the game's rules look through.
 *
 * Swinging a sword, loosing an arrow, casting a wand, using a door and picking a thing up all ask the static
 * Game.camera which way the player is looking and what is in the middle of the screen. That field is not the
 * one the world is drawn with, so it is given this camera: still at the player's eye, pointed at whatever the
 * cursor is on. The rules then work exactly as they do in first person, while the picture is from above.
 *
 * The game also asks this camera whether lights and particle emitters are in view, to skip the ones behind
 * the player. From above there is no "behind", so its view volume is a big box round the player.
 */
final class LogicCamera extends PerspectiveCamera {
    private static final float BOX = 40f;
    private final Matrix4 box = new Matrix4(), move = new Matrix4();

    LogicCamera() {
        super(60f, 16f, 9f);
        near = 0.05f;
        far = 30f;
    }

    void look(float x, float height, float y, Vector3 towards) {
        viewportWidth = Math.max(1, Gdx.graphics.getWidth());
        viewportHeight = Math.max(1, Gdx.graphics.getHeight());
        position.set(x, height, y);
        direction.set(towards).nor();
        up.set(0f, 1f, 0f);
        update(true);
        box.setToOrtho(-BOX, BOX, -BOX, BOX, -BOX, BOX);
        move.setToTranslation(-x, -height, -y);
        Matrix4.mul(box.val, move.val);
        Matrix4.inv(box.val);
        frustum.update(box);
    }
}
