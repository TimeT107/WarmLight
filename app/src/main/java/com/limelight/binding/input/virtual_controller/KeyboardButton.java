package com.limelight.binding.input.virtual_controller;

import android.content.Context;

/**
 * A single keyboard key rendered on screen. The key stays pressed while the user
 * holds the button and is released when the touch is lifted.
 */
public class KeyboardButton extends DigitalButton {
    private int keyCode;

    public KeyboardButton(final VirtualController controller, int elementId, Context context) {
        super(controller, elementId, 1, context);

        addDigitalButtonListener(new DigitalButtonListener() {
            @Override
            public void onClick() {
                controller.pressKey(keyCode);
            }

            @Override
            public void onLongClick() {
            }

            @Override
            public void onRelease() {
                controller.releaseKey(keyCode);
            }
        });
    }

    public int getKeyCode() {
        return keyCode;
    }

    public void setKeyCode(int keyCode) {
        this.keyCode = keyCode;
    }
}
