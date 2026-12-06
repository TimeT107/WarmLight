/**
 * Created by Karim Mreisi.
 */

package com.limelight.binding.input.virtual_controller;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.binding.input.ControllerHandler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class VirtualController {
    public interface KeyboardListener {
        void onKeyDown(int keyCode);
        void onKeyUp(int keyCode);
    }

    public static class ControllerInputContext {
        public short inputMap = 0x0000;
        public byte leftTrigger = 0x00;
        public byte rightTrigger = 0x00;
        public short rightStickX = 0x0000;
        public short rightStickY = 0x0000;
        public short leftStickX = 0x0000;
        public short leftStickY = 0x0000;
    }

    public enum ControllerMode {
        Active,
        MoveButtons,
        ResizeButtons
    }

    private static final boolean _PRINT_DEBUG_INFORMATION = false;

    private final ControllerHandler controllerHandler;
    private final Context context;
    private final Handler handler;

    private final Runnable delayedRetransmitRunnable = new Runnable() {
        @Override
        public void run() {
            sendControllerInputContextInternal();
        }
    };

    private FrameLayout frame_layout = null;

    ControllerMode currentMode = ControllerMode.Active;
    ControllerInputContext inputContext = new ControllerInputContext();

    private Button buttonConfigure = null;

    private List<VirtualControllerElement> elements = new ArrayList<>();

    private final Map<Integer, Integer> flagPressCounts = new HashMap<>();
    private final Map<Integer, Integer> keyPressCounts = new HashMap<>();

    private KeyboardListener keyboardListener;
    private int globalOpacity = 100;

    public VirtualController(final ControllerHandler controllerHandler, FrameLayout layout, final Context context) {
        this.controllerHandler = controllerHandler;
        this.frame_layout = layout;
        this.context = context;
        this.handler = new Handler(Looper.getMainLooper());

        buttonConfigure = new Button(context);
        buttonConfigure.setAlpha(0.25f);
        buttonConfigure.setFocusable(false);
        buttonConfigure.setBackgroundResource(R.drawable.ic_settings);
        buttonConfigure.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String message;

                if (currentMode == ControllerMode.Active){
                    currentMode = ControllerMode.MoveButtons;
                    message = "Entering configuration mode (Move buttons)";
                } else if (currentMode == ControllerMode.MoveButtons) {
                    currentMode = ControllerMode.ResizeButtons;
                    message = "Entering configuration mode (Resize buttons)";
                } else {
                    currentMode = ControllerMode.Active;
                    VirtualControllerConfigurationLoader.saveProfile(VirtualController.this, context);
                    message = "Exiting configuration mode";
                }

                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();

                buttonConfigure.invalidate();

                for (VirtualControllerElement element : elements) {
                    element.invalidate();
                }
            }
        });

    }

    Handler getHandler() {
        return handler;
    }

    public void hide() {
        for (VirtualControllerElement element : elements) {
            element.setVisibility(View.INVISIBLE);
        }

        buttonConfigure.setVisibility(View.INVISIBLE);
    }

    public void show() {
        for (VirtualControllerElement element : elements) {
            element.setVisibility(View.VISIBLE);
        }

        buttonConfigure.setVisibility(View.VISIBLE);
    }

    public void removeElements() {
        for (VirtualControllerElement element : elements) {
            frame_layout.removeView(element);
        }
        elements.clear();

        frame_layout.removeView(buttonConfigure);
    }

    public void setOpacity(int opacity) {
        globalOpacity = opacity;
        for (VirtualControllerElement element : elements) {
            element.setOpacity(opacity);
        }
    }

    public int getGlobalOpacity() {
        return globalOpacity;
    }

    public void setKeyboardListener(KeyboardListener listener) {
        keyboardListener = listener;
    }

    /**
     * Presses a gamepad flag. Multiple on-screen buttons may map to the same flag,
     * so the flag stays set until every button mapping to it has been released.
     */
    public void pressFlag(int flag) {
        if (flag == 0) {
            return;
        }
        Integer count = flagPressCounts.get(flag);
        int newCount = count == null ? 1 : count + 1;
        flagPressCounts.put(flag, newCount);
        if (newCount == 1) {
            inputContext.inputMap |= flag;
            sendControllerInputContext();
        }
    }

    public void releaseFlag(int flag) {
        if (flag == 0) {
            return;
        }
        Integer count = flagPressCounts.get(flag);
        if (count == null || count <= 0) {
            return;
        }
        int newCount = count - 1;
        if (newCount <= 0) {
            flagPressCounts.remove(flag);
            inputContext.inputMap &= ~flag;
            sendControllerInputContext();
        }
        else {
            flagPressCounts.put(flag, newCount);
        }
    }

    public void pressKey(int keyCode) {
        Integer count = keyPressCounts.get(keyCode);
        int newCount = count == null ? 1 : count + 1;
        keyPressCounts.put(keyCode, newCount);
        if (newCount == 1 && keyboardListener != null) {
            keyboardListener.onKeyDown(keyCode);
        }
    }

    public void releaseKey(int keyCode) {
        Integer count = keyPressCounts.get(keyCode);
        if (count == null || count <= 0) {
            return;
        }
        int newCount = count - 1;
        if (newCount <= 0) {
            keyPressCounts.remove(keyCode);
            if (keyboardListener != null) {
                keyboardListener.onKeyUp(keyCode);
            }
        }
        else {
            keyPressCounts.put(keyCode, newCount);
        }
    }

    public void releaseAllInputs() {
        flagPressCounts.clear();
        inputContext.inputMap = 0;
        inputContext.leftTrigger = 0;
        inputContext.rightTrigger = 0;
        inputContext.leftStickX = 0;
        inputContext.leftStickY = 0;
        inputContext.rightStickX = 0;
        inputContext.rightStickY = 0;

        for (Integer keyCode : new ArrayList<>(keyPressCounts.keySet())) {
            if (keyboardListener != null) {
                keyboardListener.onKeyUp(keyCode);
            }
        }
        keyPressCounts.clear();

        sendControllerInputContext();
    }


    public void addElement(VirtualControllerElement element, int x, int y, int width, int height) {
        elements.add(element);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(width, height);
        layoutParams.setMargins(x, y, 0, 0);

        frame_layout.addView(element, layoutParams);
    }

    public List<VirtualControllerElement> getElements() {
        return elements;
    }

    private static final void _DBG(String text) {
        if (_PRINT_DEBUG_INFORMATION) {
            LimeLog.info("VirtualController: " + text);
        }
    }

    public void refreshLayout() {
        removeElements();

        DisplayMetrics screen = context.getResources().getDisplayMetrics();

        int buttonSize = (int)(screen.heightPixels*0.06f);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(buttonSize, buttonSize);
        params.leftMargin = 15;
        params.topMargin = 15;
        frame_layout.addView(buttonConfigure, params);

        VirtualControllerConfigurationLoader.renderActiveLayout(this, context);
    }

    public ControllerMode getControllerMode() {
        return currentMode;
    }

    public void setControllerMode(ControllerMode mode) {
        if (currentMode != ControllerMode.Active && mode == ControllerMode.Active) {
            VirtualControllerConfigurationLoader.saveProfile(this, context);
        }
        currentMode = mode;
        for (VirtualControllerElement element : elements) {
            element.invalidate();
        }
    }

    public List<DigitalButton> getDigitalButtons() {
        List<DigitalButton> buttons = new ArrayList<>();
        for (VirtualControllerElement element : elements) {
            if (element instanceof DigitalButton) {
                buttons.add((DigitalButton) element);
            }
        }
        return buttons;
    }

    public void setButtonShortKey(int elementId, int keyFlag) {
        for (DigitalButton button : getDigitalButtons()) {
            if (button.elementId == elementId) {
                button.setKeys(keyFlag, button.getLongKey());
                button.invalidate();
                VirtualControllerConfigurationLoader.saveProfile(this, context);
                return;
            }
        }
    }

    public ControllerInputContext getControllerInputContext() {
        return inputContext;
    }

    private void sendControllerInputContextInternal() {
        _DBG("INPUT_MAP + " + inputContext.inputMap);
        _DBG("LEFT_TRIGGER " + inputContext.leftTrigger);
        _DBG("RIGHT_TRIGGER " + inputContext.rightTrigger);
        _DBG("LEFT STICK X: " + inputContext.leftStickX + " Y: " + inputContext.leftStickY);
        _DBG("RIGHT STICK X: " + inputContext.rightStickX + " Y: " + inputContext.rightStickY);

        if (controllerHandler != null) {
            controllerHandler.reportOscState(
                    inputContext.inputMap,
                    inputContext.leftStickX,
                    inputContext.leftStickY,
                    inputContext.rightStickX,
                    inputContext.rightStickY,
                    inputContext.leftTrigger,
                    inputContext.rightTrigger
            );
        }
    }

    void sendControllerInputContext() {
        // Cancel retransmissions of prior gamepad inputs
        handler.removeCallbacks(delayedRetransmitRunnable);

        sendControllerInputContextInternal();

        // HACK: GFE sometimes discards gamepad packets when they are received
        // very shortly after another. This can be critical if an axis zeroing packet
        // is lost and causes an analog stick to get stuck. To avoid this, we retransmit
        // the gamepad state a few times unless another input event happens before then.
        handler.postDelayed(delayedRetransmitRunnable, 25);
        handler.postDelayed(delayedRetransmitRunnable, 50);
        handler.postDelayed(delayedRetransmitRunnable, 75);
    }
}
