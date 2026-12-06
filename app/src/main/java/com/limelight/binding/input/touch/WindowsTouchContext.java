package com.limelight.binding.input.touch;

import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.View;

import com.limelight.nvstream.NvConnection;
import com.limelight.nvstream.input.MouseButtonPacket;

/**
 * Touchscreen behavior modelled after Windows touch input:
 * tap = left click at that position, press and move = drag, long press = right click.
 */
public class WindowsTouchContext implements TouchContext {
    private static final int LONG_PRESS_TIME_THRESHOLD = 500;
    private static final int MOVE_DISTANCE_THRESHOLD = 18;

    private final NvConnection conn;
    private final int actionIndex;
    private final View targetView;
    private final Handler handler;

    private int downX;
    private int downY;
    private boolean cancelled;
    private boolean moved;
    private boolean leftButtonDown;
    private boolean longPressDone;

    private final Runnable longPressRunnable = new Runnable() {
        @Override
        public void run() {
            if (cancelled || moved || leftButtonDown) {
                return;
            }
            longPressDone = true;
            try {
                targetView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            } catch (Exception ignored) {
            }
            updatePosition(downX, downY);
            conn.sendMouseButtonDown(MouseButtonPacket.BUTTON_RIGHT);
            handler.postDelayed(rightButtonUpRunnable, 80);
        }
    };

    private final Runnable rightButtonUpRunnable = new Runnable() {
        @Override
        public void run() {
            conn.sendMouseButtonUp(MouseButtonPacket.BUTTON_RIGHT);
        }
    };

    private final Runnable leftButtonUpRunnable = new Runnable() {
        @Override
        public void run() {
            conn.sendMouseButtonUp(MouseButtonPacket.BUTTON_LEFT);
        }
    };

    public WindowsTouchContext(NvConnection conn, int actionIndex, View view) {
        this.conn = conn;
        this.actionIndex = actionIndex;
        this.targetView = view;
        this.handler = new Handler(Looper.getMainLooper());
    }

    @Override
    public int getActionIndex() {
        return actionIndex;
    }

    @Override
    public void setPointerCount(int pointerCount) {
        if (actionIndex == 0 && pointerCount > 1) {
            cancelTouch();
        }
    }

    @Override
    public boolean touchDownEvent(int eventX, int eventY, long eventTime, boolean isNewFinger) {
        if (!isNewFinger) {
            return true;
        }
        if (actionIndex != 0) {
            return true;
        }

        downX = eventX;
        downY = eventY;
        cancelled = false;
        moved = false;
        leftButtonDown = false;
        longPressDone = false;

        updatePosition(eventX, eventY);
        handler.removeCallbacks(longPressRunnable);
        handler.postDelayed(longPressRunnable, LONG_PRESS_TIME_THRESHOLD);
        return true;
    }

    @Override
    public boolean touchMoveEvent(int eventX, int eventY, long eventTime) {
        if (cancelled || actionIndex != 0 || longPressDone) {
            return true;
        }

        if (!moved) {
            int dx = eventX - downX;
            int dy = eventY - downY;
            if (Math.sqrt(dx * dx + dy * dy) > MOVE_DISTANCE_THRESHOLD) {
                moved = true;
                handler.removeCallbacks(longPressRunnable);

                // Start dragging from the original touch position.
                updatePosition(downX, downY);
                conn.sendMouseButtonDown(MouseButtonPacket.BUTTON_LEFT);
                leftButtonDown = true;
            }
        }

        if (leftButtonDown) {
            updatePosition(eventX, eventY);
        }
        return true;
    }

    @Override
    public void touchUpEvent(int eventX, int eventY, long eventTime) {
        if (cancelled) {
            return;
        }

        handler.removeCallbacks(longPressRunnable);
        if (actionIndex != 0) {
            return;
        }

        if (leftButtonDown) {
            updatePosition(eventX, eventY);
            conn.sendMouseButtonUp(MouseButtonPacket.BUTTON_LEFT);
            leftButtonDown = false;
        } else if (!longPressDone) {
            // Simple tap: click at the release position.
            updatePosition(eventX, eventY);
            conn.sendMouseButtonDown(MouseButtonPacket.BUTTON_LEFT);
            handler.removeCallbacks(leftButtonUpRunnable);
            handler.postDelayed(leftButtonUpRunnable, 100);
        }
    }

    @Override
    public void cancelTouch() {
        if (cancelled) {
            return;
        }
        cancelled = true;
        handler.removeCallbacks(longPressRunnable);
        handler.removeCallbacks(rightButtonUpRunnable);
        handler.removeCallbacks(leftButtonUpRunnable);
        if (leftButtonDown) {
            conn.sendMouseButtonUp(MouseButtonPacket.BUTTON_LEFT);
            leftButtonDown = false;
        }
        if (longPressDone) {
            conn.sendMouseButtonUp(MouseButtonPacket.BUTTON_RIGHT);
        }
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    private void updatePosition(int eventX, int eventY) {
        int x = Math.min(Math.max(eventX, 0), targetView.getWidth());
        int y = Math.min(Math.max(eventY, 0), targetView.getHeight());
        conn.sendMousePosition((short) x, (short) y,
                (short) targetView.getWidth(), (short) targetView.getHeight());
    }
}
