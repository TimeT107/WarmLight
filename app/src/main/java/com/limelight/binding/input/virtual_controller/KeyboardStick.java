package com.limelight.binding.input.virtual_controller;

import android.content.Context;
import android.view.KeyEvent;

/**
 * An analog stick that emits keyboard direction keys (WASD or arrow keys) instead of
 * gamepad axis data.
 */
public class KeyboardStick extends AnalogStick {
    private static final float PRESS_THRESHOLD = 0.35f;
    private static final float RELEASE_THRESHOLD = 0.25f;

    private final VirtualController controller;
    private final int upKey;
    private final int downKey;
    private final int leftKey;
    private final int rightKey;

    private boolean upPressed;
    private boolean downPressed;
    private boolean leftPressed;
    private boolean rightPressed;

    public KeyboardStick(VirtualController controller, Context context, int elementId, boolean arrows) {
        super(controller, context, elementId);
        this.controller = controller;

        if (arrows) {
            upKey = KeyEvent.KEYCODE_DPAD_UP;
            downKey = KeyEvent.KEYCODE_DPAD_DOWN;
            leftKey = KeyEvent.KEYCODE_DPAD_LEFT;
            rightKey = KeyEvent.KEYCODE_DPAD_RIGHT;
        }
        else {
            upKey = KeyEvent.KEYCODE_W;
            downKey = KeyEvent.KEYCODE_S;
            leftKey = KeyEvent.KEYCODE_A;
            rightKey = KeyEvent.KEYCODE_D;
        }

        addAnalogStickListener(new AnalogStickListener() {
            @Override
            public void onMovement(float x, float y) {
                updateDirection(
                        y < (upPressed ? -RELEASE_THRESHOLD : -PRESS_THRESHOLD),
                        y > (downPressed ? RELEASE_THRESHOLD : PRESS_THRESHOLD),
                        x < (leftPressed ? -RELEASE_THRESHOLD : -PRESS_THRESHOLD),
                        x > (rightPressed ? RELEASE_THRESHOLD : PRESS_THRESHOLD));
            }

            @Override
            public void onClick() {
            }

            @Override
            public void onDoubleClick() {
            }

            @Override
            public void onRevoke() {
                releaseAll();
            }
        });
    }

    private void updateDirection(boolean nextUp, boolean nextDown,
                                 boolean nextLeft, boolean nextRight) {
        if (nextUp != upPressed) {
            upPressed = nextUp;
            toggleKey(upKey, upPressed);
        }
        if (nextDown != downPressed) {
            downPressed = nextDown;
            toggleKey(downKey, downPressed);
        }
        if (nextLeft != leftPressed) {
            leftPressed = nextLeft;
            toggleKey(leftKey, leftPressed);
        }
        if (nextRight != rightPressed) {
            rightPressed = nextRight;
            toggleKey(rightKey, rightPressed);
        }
    }

    private void toggleKey(int keyCode, boolean pressed) {
        if (pressed) {
            controller.pressKey(keyCode);
        }
        else {
            controller.releaseKey(keyCode);
        }
    }

    private void releaseAll() {
        if (upPressed) { upPressed = false; controller.releaseKey(upKey); }
        if (downPressed) { downPressed = false; controller.releaseKey(downKey); }
        if (leftPressed) { leftPressed = false; controller.releaseKey(leftKey); }
        if (rightPressed) { rightPressed = false; controller.releaseKey(rightKey); }
    }
}
