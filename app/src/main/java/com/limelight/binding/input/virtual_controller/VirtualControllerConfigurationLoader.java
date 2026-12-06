/**
 * Created by Karim Mreisi.
 */

package com.limelight.binding.input.virtual_controller;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.DisplayMetrics;

import com.limelight.nvstream.input.ControllerPacket;
import com.limelight.preferences.PreferenceConfiguration;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class VirtualControllerConfigurationLoader {
    public static final String OSC_PREFERENCE = "OSC";

    private static final String LAYOUTS_KEY = "virtual_layouts_v2";
    private static final String ACTIVE_LAYOUT_KEY = "virtual_active_layout_v2";
    private static final String PROFILE_PREFIX = "PROFILE:";

    public static final String TYPE_DPAD = "dpad";
    public static final String TYPE_LEFT_STICK = "lstick";
    public static final String TYPE_RIGHT_STICK = "rstick";
    public static final String TYPE_LEFT_TRIGGER = "lt";
    public static final String TYPE_RIGHT_TRIGGER = "rt";
    public static final String TYPE_BUTTON = "button";
    public static final String TYPE_KEY = "key";
    public static final String TYPE_KEY_STICK_WASD = "wasd";
    public static final String TYPE_KEY_STICK_ARROWS = "arrows";

    private static final String[] THEME_NAMES = new String[]{
            "经典", "深色", "高对比", "半透明", "霓虹"
    };

    public static String[] getThemeNames() {
        return THEME_NAMES;
    }

    public static class LayoutInfo {
        public final String id;
        public final String name;

        LayoutInfo(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    public static class ElementInfo {
        public int id;
        public String type;
        public String label;
        public int keyFlag;
        public int keyCode;
        public int backgroundColor;
        public int pressedBackgroundColor;
        public int borderColor;
        public int pressedBorderColor;
        public int textColor;
        public int pressedTextColor;
        public int borderWidth;
        public int cornerPercent;
        public int opacity;
    }

    private static int screenScale(int units, int height) {
        return (int) (((float) height / (float) 72) * (float) units);
    }

    private static JSONArray copyElements(JSONArray source) {
        try {
            return new JSONArray(source.toString());
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private static void put(JSONObject object, String key, Object value) {
        try {
            object.put(key, value);
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(OSC_PREFERENCE, Activity.MODE_PRIVATE);
    }

    private static int[] getScreenSize(Context context) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        return new int[]{
                Math.max(metrics.widthPixels, metrics.heightPixels),
                Math.min(metrics.widthPixels, metrics.heightPixels)
        };
    }

    // ------------------------------------------------------------------
    // Layout storage
    // ------------------------------------------------------------------

    private static JSONObject readStore(Context context) {
        String raw = getPrefs(context).getString(LAYOUTS_KEY, null);
        if (raw != null) {
            try {
                return new JSONObject(raw);
            } catch (JSONException e) {
                e.printStackTrace();
            }
        }
        return null;
    }

    private static VirtualControllerLayout findLayout(JSONArray layouts, String id) {
        if (id == null) {
            return null;
        }
        for (int i = 0; i < layouts.length(); i++) {
            JSONObject object = layouts.optJSONObject(i);
            if (object != null && id.equals(object.optString("id", ""))) {
                return VirtualControllerLayout.fromJson(object);
            }
        }
        return null;
    }

    private static void persistStore(Context context, JSONArray layouts, String activeId) {
        JSONObject store = new JSONObject();
        put(store, "layouts", layouts);
        getPrefs(context).edit()
                .putString(LAYOUTS_KEY, store.toString())
                .putString(ACTIVE_LAYOUT_KEY, activeId)
                .apply();
    }

    private static void replaceLayout(Context context, VirtualControllerLayout layout) {
        SharedPreferences pref = getPrefs(context);
        JSONObject store = readStore(context);
        JSONArray layouts = store == null ? new JSONArray() : store.optJSONArray("layouts");
        if (layouts == null) {
            layouts = new JSONArray();
        }
        boolean replaced = false;
        for (int i = 0; i < layouts.length(); i++) {
            JSONObject object = layouts.optJSONObject(i);
            if (object != null && layout.id.equals(object.optString("id", ""))) {
                try {
                    layouts.put(i, layout.toJson());
                } catch (JSONException e) {
                    e.printStackTrace();
                }
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            layouts.put(layout.toJson());
        }
        String activeId = pref.getString(ACTIVE_LAYOUT_KEY, layout.id);
        persistStore(context, layouts, activeId);
    }

    public static VirtualControllerLayout ensureLayouts(Context context) {
        SharedPreferences pref = getPrefs(context);
        JSONObject store = readStore(context);
        JSONArray layouts = store == null ? null : store.optJSONArray("layouts");

        if (layouts == null || layouts.length() == 0) {
            layouts = new JSONArray();

            VirtualControllerLayout defaultLayout = buildDefaultLayout(context);
            applyLegacyOverrides(defaultLayout, pref, context);
            layouts.put(defaultLayout.toJson());

            migrateLegacyProfiles(context, layouts);

            persistStore(context, layouts, defaultLayout.id);
            return defaultLayout;
        }

        String activeId = pref.getString(ACTIVE_LAYOUT_KEY, null);
        VirtualControllerLayout active = findLayout(layouts, activeId);
        if (active == null) {
            active = VirtualControllerLayout.fromJson(layouts.optJSONObject(0));
            if (active != null) {
                pref.edit().putString(ACTIVE_LAYOUT_KEY, active.id).apply();
            }
        }
        return active;
    }

    public static VirtualControllerLayout getActiveLayout(Context context) {
        return ensureLayouts(context);
    }

    public static String getActiveLayoutId(Context context) {
        VirtualControllerLayout layout = ensureLayouts(context);
        return layout == null ? null : layout.id;
    }

    public static List<LayoutInfo> listLayouts(Context context) {
        ensureLayouts(context);
        JSONObject store = readStore(context);
        List<LayoutInfo> result = new ArrayList<>();
        JSONArray layouts = store == null ? null : store.optJSONArray("layouts");
        if (layouts == null) {
            return result;
        }
        for (int i = 0; i < layouts.length(); i++) {
            JSONObject object = layouts.optJSONObject(i);
            if (object != null) {
                result.add(new LayoutInfo(object.optString("id", ""), object.optString("name", "布局")));
            }
        }
        return result;
    }

    public static void setActiveLayout(Context context, String layoutId) {
        getPrefs(context).edit().putString(ACTIVE_LAYOUT_KEY, layoutId).apply();
    }

    public static String createLayout(Context context, String requestedName) {
        ensureLayouts(context);
        JSONObject store = readStore(context);
        JSONArray layouts = store == null ? null : store.optJSONArray("layouts");
        if (layouts == null) {
            return null;
        }

        VirtualControllerLayout copySource = buildDefaultLayout(context);
        String name = uniqueName(context, requestedName);
        VirtualControllerLayout layout = copySource.copy(UUID.randomUUID().toString(), name);
        layouts.put(layout.toJson());
        persistStore(context, layouts, layout.id);
        return layout.id;
    }

    public static String copyActiveLayout(Context context, String requestedName) {
        VirtualControllerLayout active = ensureLayouts(context);
        JSONObject store = readStore(context);
        JSONArray layouts = store == null ? null : store.optJSONArray("layouts");
        if (active == null || layouts == null) {
            return null;
        }

        String baseName = requestedName;
        if (baseName == null || baseName.trim().isEmpty()) {
            baseName = active.name + " 副本";
        }
        String name = uniqueName(context, baseName);
        VirtualControllerLayout layout = active.copy(UUID.randomUUID().toString(), name);
        layouts.put(layout.toJson());
        persistStore(context, layouts, layout.id);
        return layout.id;
    }

    public static String renameLayout(Context context, String layoutId, String requestedName) {
        ensureLayouts(context);
        JSONObject store = readStore(context);
        JSONArray layouts = store == null ? null : store.optJSONArray("layouts");
        if (layouts == null) {
            return null;
        }
        String name = requestedName == null ? "" : requestedName.trim();
        if (name.isEmpty()) {
            return null;
        }
        name = uniqueNameExcept(context, name, layoutId);
        for (int i = 0; i < layouts.length(); i++) {
            JSONObject object = layouts.optJSONObject(i);
            if (object != null && layoutId.equals(object.optString("id", ""))) {
                put(object, "name", name);
                String activeId = getPrefs(context).getString(ACTIVE_LAYOUT_KEY, layoutId);
                persistStore(context, layouts, activeId == null ? layoutId : activeId);
                return name;
            }
        }
        return null;
    }

    public static boolean deleteLayout(Context context, String layoutId) {
        ensureLayouts(context);
        SharedPreferences pref = getPrefs(context);
        JSONObject store = readStore(context);
        JSONArray layouts = store == null ? null : store.optJSONArray("layouts");
        if (layouts == null || layouts.length() <= 1) {
            return false;
        }
        int removeIndex = -1;
        for (int i = 0; i < layouts.length(); i++) {
            JSONObject object = layouts.optJSONObject(i);
            if (object != null && layoutId.equals(object.optString("id", ""))) {
                removeIndex = i;
                break;
            }
        }
        if (removeIndex < 0) {
            return false;
        }
        JSONArray newLayouts = new JSONArray();
        for (int i = 0; i < layouts.length(); i++) {
            if (i != removeIndex) {
                newLayouts.put(layouts.optJSONObject(i));
            }
        }
        String activeId = pref.getString(ACTIVE_LAYOUT_KEY, null);
        if (layoutId.equals(activeId)) {
            activeId = newLayouts.optJSONObject(0).optString("id", "");
        }
        persistStore(context, newLayouts, activeId);
        return true;
    }

    public static String getActiveLayoutName(Context context) {
        VirtualControllerLayout active = ensureLayouts(context);
        return active == null ? "布局" : active.name;
    }

    private static String uniqueName(Context context, String requestedName) {
        String base = requestedName == null ? "" : requestedName.trim();
        if (base.isEmpty()) {
            base = "布局 " + (listLayouts(context).size() + 1);
        }
        return uniqueNameExcept(context, base, null);
    }

    private static String uniqueNameExcept(Context context, String base, String exceptId) {
        boolean duplicate = true;
        String candidate = base;
        int suffix = 2;
        while (duplicate) {
            duplicate = false;
            for (LayoutInfo info : listLayouts(context)) {
                if (!info.id.equals(exceptId) && info.name.equals(candidate)) {
                    duplicate = true;
                    candidate = base + " (" + suffix + ")";
                    suffix++;
                    break;
                }
            }
        }
        return candidate;
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    public static void renderActiveLayout(VirtualController controller, Context context) {
        VirtualControllerLayout layout = ensureLayouts(context);
        if (layout == null) {
            return;
        }

        int[] size = getScreenSize(context);
        int width = size[0];
        int height = size[1];

        for (int i = 0; i < layout.elements.length(); i++) {
            JSONObject spec = layout.elements.optJSONObject(i);
            if (spec == null) {
                continue;
            }

            VirtualControllerElement element = createElement(controller, context, spec);
            if (element == null) {
                continue;
            }
            applyElementProperties(element, spec);

            int w = Math.max(20, Math.round((float) spec.optDouble("w", 0.1) * height));
            int h = Math.max(20, Math.round((float) spec.optDouble("h", 0.1) * height));
            int y = Math.round((float) spec.optDouble("y", 0.5) * height);
            boolean anchorRight = spec.optInt("ar", 0) == 1;
            int x;
            if (anchorRight) {
                x = width - Math.round((float) spec.optDouble("x", 0.1) * width) - w;
            } else {
                x = Math.round((float) spec.optDouble("x", 0.5) * width);
            }

            if (x < 0) {
                x = 0;
            }
            if (y < 0) {
                y = 0;
            }

            controller.addElement(element, x, y, w, h);
        }

        PreferenceConfiguration config = PreferenceConfiguration.readPreferences(context);
        controller.setOpacity(config.oscOpacity);
    }

    private static VirtualControllerElement createElement(final VirtualController controller,
                                                          Context context,
                                                          JSONObject spec) {
        String type = spec.optString("t", TYPE_BUTTON);
        int id = spec.optInt("id", 0);

        switch (type) {
            case TYPE_DPAD:
                return createDigitalPad(controller, context);
            case TYPE_LEFT_STICK:
                return new LeftAnalogStick(controller, context, id);
            case TYPE_RIGHT_STICK:
                return new RightAnalogStick(controller, context, id);
            case TYPE_LEFT_TRIGGER:
                return createLeftTrigger(1, "LT", -1, controller, context);
            case TYPE_RIGHT_TRIGGER:
                return createRightTrigger(1, "RT", -1, controller, context);
            case TYPE_KEY: {
                KeyboardButton button = new KeyboardButton(controller, id, context);
                button.setKeyCode(spec.optInt("key", 0));
                return button;
            }
            case TYPE_KEY_STICK_WASD:
                return new KeyboardStick(controller, context, id, false);
            case TYPE_KEY_STICK_ARROWS:
                return new KeyboardStick(controller, context, id, true);
            case TYPE_BUTTON:
            default: {
                DigitalButton button = new DigitalButton(controller, id, 1, context);
                button.addDigitalButtonListener(new DigitalButton.DigitalButtonListener() {
                    @Override
                    public void onClick() {
                        controller.pressFlag(button.getShortKey());
                    }

                    @Override
                    public void onLongClick() {
                        controller.pressFlag(button.getLongKey());
                    }

                    @Override
                    public void onRelease() {
                        controller.releaseFlag(button.getShortKey());
                        controller.releaseFlag(button.getLongKey());
                    }
                });
                return button;
            }
        }
    }

    private static void applyElementProperties(VirtualControllerElement element, JSONObject spec) {
        JSONObject style = spec.optJSONObject("s");
        if (style == null && TYPE_KEY.equals(spec.optString("t", TYPE_BUTTON))) {
            style = defaultKeyboardStyle();
        }
        if (style != null) {
            element.applyStyle(style);
        }

        if (element instanceof KeyboardButton) {
            KeyboardButton button = (KeyboardButton) element;
            button.setText(spec.optString("name", "KEY"));
            button.setKeyCode(spec.optInt("key", 0));
        } else if (element instanceof DigitalButton) {
            DigitalButton button = (DigitalButton) element;
            button.setText(spec.optString("name", ""));
            int shortKey = spec.optInt("short", 0);
            int longKey = spec.optInt("long", 0);
            button.setKeys(shortKey, longKey);
        }
    }

    private static DigitalPad createDigitalPad(final VirtualController controller,
                                               final Context context) {
        DigitalPad digitalPad = new DigitalPad(controller, context);
        digitalPad.addDigitalPadListener(new DigitalPad.DigitalPadListener() {
            @Override
            public void onDirectionChange(int direction) {
                applyDirection(controller, ControllerPacket.LEFT_FLAG,
                        (direction & DigitalPad.DIGITAL_PAD_DIRECTION_LEFT) != 0);
                applyDirection(controller, ControllerPacket.RIGHT_FLAG,
                        (direction & DigitalPad.DIGITAL_PAD_DIRECTION_RIGHT) != 0);
                applyDirection(controller, ControllerPacket.UP_FLAG,
                        (direction & DigitalPad.DIGITAL_PAD_DIRECTION_UP) != 0);
                applyDirection(controller, ControllerPacket.DOWN_FLAG,
                        (direction & DigitalPad.DIGITAL_PAD_DIRECTION_DOWN) != 0);
            }
        });
        return digitalPad;
    }

    private static void applyDirection(final VirtualController controller, int flag, boolean pressed) {
        if (pressed) {
            controller.pressFlag(flag);
        } else {
            controller.releaseFlag(flag);
        }
    }

    private static DigitalButton createLeftTrigger(final int layer,
                                                   final String text,
                                                   final int icon,
                                                   final VirtualController controller,
                                                   final Context context) {
        LeftTrigger button = new LeftTrigger(controller, layer, context);
        button.setText(text);
        button.setIcon(icon);
        return button;
    }

    private static DigitalButton createRightTrigger(final int layer,
                                                    final String text,
                                                    final int icon,
                                                    final VirtualController controller,
                                                    final Context context) {
        RightTrigger button = new RightTrigger(controller, layer, context);
        button.setText(text);
        button.setIcon(icon);
        return button;
    }

    // Geometry constants copied from the original fixed default layout (128x72 grid at 16:9).
    private static final int TRIGGER_L_BASE_X = 1;
    private static final int TRIGGER_R_BASE_X = 92;
    private static final int TRIGGER_DISTANCE = 23;
    private static final int TRIGGER_BASE_Y = 31;
    private static final int TRIGGER_WIDTH = 12;
    private static final int TRIGGER_HEIGHT = 9;

    private static final int BUTTON_BASE_X = 106;
    private static final int BUTTON_BASE_Y = 1;
    private static final int BUTTON_SIZE = 10;

    private static final int DPAD_BASE_X = 4;
    private static final int DPAD_BASE_Y = 41;
    private static final int DPAD_SIZE = 30;

    private static final int ANALOG_L_BASE_X = 6;
    private static final int ANALOG_L_BASE_Y = 4;
    private static final int ANALOG_R_BASE_X = 98;
    private static final int ANALOG_R_BASE_Y = 42;
    private static final int ANALOG_SIZE = 26;

    private static final int L3_R3_BASE_Y = 60;

    private static final int START_X = 83;
    private static final int BACK_X = 34;
    private static final int START_BACK_Y = 64;
    private static final int START_BACK_WIDTH = 12;
    private static final int START_BACK_HEIGHT = 7;

    private static final int GUIDE_X = START_X - BACK_X;
    private static final int GUIDE_Y = START_BACK_Y;

    private static VirtualControllerLayout buildDefaultLayout(Context context) {
        int[] size = getScreenSize(context);
        int width = size[0];
        int height = size[1];

        PreferenceConfiguration config = PreferenceConfiguration.readPreferences(context);

        // Displace controls on the right by this amount of pixels to account for different aspect ratios
        int rightDisplacement = width - height * 16 / 9;

        JSONArray elements = new JSONArray();

        if (!config.onlyL3R3) {
            elements.put(elementSpec(TYPE_DPAD, VirtualControllerElement.EID_DPAD,
                    screenScale(DPAD_BASE_X, height),
                    screenScale(DPAD_BASE_Y, height),
                    screenScale(DPAD_SIZE, height),
                    screenScale(DPAD_SIZE, height),
                    width, height, false, null));

            elements.put(buttonSpec(VirtualControllerElement.EID_A,
                    !config.flipFaceButtons ? ControllerPacket.A_FLAG : ControllerPacket.B_FLAG,
                    !config.flipFaceButtons ? "A" : "B",
                    screenScale(BUTTON_BASE_X, height) + rightDisplacement,
                    screenScale(BUTTON_BASE_Y + 2 * BUTTON_SIZE, height),
                    screenScale(BUTTON_SIZE, height),
                    width, height, true));

            elements.put(buttonSpec(VirtualControllerElement.EID_B,
                    config.flipFaceButtons ? ControllerPacket.A_FLAG : ControllerPacket.B_FLAG,
                    config.flipFaceButtons ? "A" : "B",
                    screenScale(BUTTON_BASE_X + BUTTON_SIZE, height) + rightDisplacement,
                    screenScale(BUTTON_BASE_Y + BUTTON_SIZE, height),
                    screenScale(BUTTON_SIZE, height),
                    width, height, true));

            elements.put(buttonSpec(VirtualControllerElement.EID_X,
                    !config.flipFaceButtons ? ControllerPacket.X_FLAG : ControllerPacket.Y_FLAG,
                    !config.flipFaceButtons ? "X" : "Y",
                    screenScale(BUTTON_BASE_X - BUTTON_SIZE, height) + rightDisplacement,
                    screenScale(BUTTON_BASE_Y + BUTTON_SIZE, height),
                    screenScale(BUTTON_SIZE, height),
                    width, height, true));

            elements.put(buttonSpec(VirtualControllerElement.EID_Y,
                    config.flipFaceButtons ? ControllerPacket.X_FLAG : ControllerPacket.Y_FLAG,
                    config.flipFaceButtons ? "X" : "Y",
                    screenScale(BUTTON_BASE_X, height) + rightDisplacement,
                    screenScale(BUTTON_BASE_Y, height),
                    screenScale(BUTTON_SIZE, height),
                    width, height, true));

            elements.put(elementSpec(TYPE_LEFT_TRIGGER, VirtualControllerElement.EID_LT,
                    screenScale(TRIGGER_L_BASE_X, height),
                    screenScale(TRIGGER_BASE_Y, height),
                    screenScale(TRIGGER_WIDTH, height),
                    screenScale(TRIGGER_HEIGHT, height),
                    width, height, false, triggerName("LT")));

            elements.put(elementSpec(TYPE_RIGHT_TRIGGER, VirtualControllerElement.EID_RT,
                    screenScale(TRIGGER_R_BASE_X + TRIGGER_DISTANCE, height) + rightDisplacement,
                    screenScale(TRIGGER_BASE_Y, height),
                    screenScale(TRIGGER_WIDTH, height),
                    screenScale(TRIGGER_HEIGHT, height),
                    width, height, true, triggerName("RT")));

            elements.put(buttonSpec(VirtualControllerElement.EID_LB,
                    ControllerPacket.LB_FLAG, "LB",
                    screenScale(TRIGGER_L_BASE_X + TRIGGER_DISTANCE, height),
                    screenScale(TRIGGER_BASE_Y, height),
                    screenScale(TRIGGER_WIDTH, height),
                    width, height, false));

            elements.put(buttonSpec(VirtualControllerElement.EID_RB,
                    ControllerPacket.RB_FLAG, "RB",
                    screenScale(TRIGGER_R_BASE_X, height) + rightDisplacement,
                    screenScale(TRIGGER_BASE_Y, height),
                    screenScale(TRIGGER_WIDTH, height),
                    width, height, true));

            elements.put(elementSpec(TYPE_LEFT_STICK, VirtualControllerElement.EID_LS,
                    screenScale(ANALOG_L_BASE_X, height),
                    screenScale(ANALOG_L_BASE_Y, height),
                    screenScale(ANALOG_SIZE, height),
                    screenScale(ANALOG_SIZE, height),
                    width, height, false, null));

            elements.put(elementSpec(TYPE_RIGHT_STICK, VirtualControllerElement.EID_RS,
                    screenScale(ANALOG_R_BASE_X, height) + rightDisplacement,
                    screenScale(ANALOG_R_BASE_Y, height),
                    screenScale(ANALOG_SIZE, height),
                    screenScale(ANALOG_SIZE, height),
                    width, height, true, null));

            elements.put(buttonSpec(VirtualControllerElement.EID_BACK,
                    ControllerPacket.BACK_FLAG, "BACK",
                    screenScale(BACK_X, height),
                    screenScale(START_BACK_Y, height),
                    screenScale(START_BACK_WIDTH, height),
                    width, height, false));

            elements.put(buttonSpec(VirtualControllerElement.EID_START,
                    ControllerPacket.PLAY_FLAG, "START",
                    screenScale(START_X, height) + rightDisplacement,
                    screenScale(START_BACK_Y, height),
                    screenScale(START_BACK_WIDTH, height),
                    width, height, true));
        } else {
            elements.put(buttonSpec(VirtualControllerElement.EID_LSB,
                    ControllerPacket.LS_CLK_FLAG, "L3",
                    screenScale(TRIGGER_L_BASE_X, height),
                    screenScale(L3_R3_BASE_Y, height),
                    screenScale(TRIGGER_WIDTH, height),
                    width, height, false));

            elements.put(buttonSpec(VirtualControllerElement.EID_RSB,
                    ControllerPacket.RS_CLK_FLAG, "R3",
                    screenScale(TRIGGER_R_BASE_X + TRIGGER_DISTANCE, height) + rightDisplacement,
                    screenScale(L3_R3_BASE_Y, height),
                    screenScale(TRIGGER_WIDTH, height),
                    width, height, true));
        }

        if (config.showGuideButton) {
            elements.put(buttonSpec(VirtualControllerElement.EID_GDB,
                    ControllerPacket.SPECIAL_BUTTON_FLAG, "GUIDE",
                    screenScale(GUIDE_X, height) + rightDisplacement,
                    screenScale(GUIDE_Y, height),
                    screenScale(START_BACK_WIDTH, height),
                    width, height, true));
        }

        return new VirtualControllerLayout(UUID.randomUUID().toString(), "布局 1", elements);
    }

    private static JSONObject triggerName(String name) {
        JSONObject extra = new JSONObject();
        put(extra, "name", name);
        return extra;
    }

    private static JSONObject buttonSpec(int id, int keyFlag, String name,
                                         int xPx, int yPx, int sizePx,
                                         int width, int height, boolean anchorRight) {
        JSONObject extra = new JSONObject();
        put(extra, "name", name);
        put(extra, "short", keyFlag);
        put(extra, "long", 0);
        return elementSpec(TYPE_BUTTON, id, xPx, yPx, sizePx, sizePx,
                width, height, anchorRight, extra);
    }

    private static JSONObject elementSpec(String type, int id,
                                          int xPx, int yPx, int wPx, int hPx,
                                          int width, int height, boolean anchorRight,
                                          JSONObject extra) {
        JSONObject spec = new JSONObject();
        put(spec, "t", type);
        put(spec, "id", id);
        put(spec, "ar", anchorRight ? 1 : 0);
        if (anchorRight) {
            put(spec, "x", (width - xPx - wPx) / (double) width);
        } else {
            put(spec, "x", xPx / (double) width);
        }
        put(spec, "y", yPx / (double) height);
        put(spec, "w", wPx / (double) height);
        put(spec, "h", hPx / (double) height);
        if (extra != null) {
            try {
                java.util.Iterator<String> keys = extra.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    spec.put(key, extra.get(key));
                }
            } catch (JSONException e) {
                e.printStackTrace();
            }
        }
        return spec;
    }

    // ------------------------------------------------------------------
    // Saving / capturing
    // ------------------------------------------------------------------

    public static void saveProfile(final VirtualController controller, final Context context) {
        VirtualControllerLayout layout = ensureLayouts(context);
        if (layout == null) {
            return;
        }
        captureLayout(context, layout, controller.getElements());
        replaceLayout(context, layout);
    }

    private static void captureLayout(Context context,
                                      VirtualControllerLayout layout,
                                      List<VirtualControllerElement> elements) {
        int[] size = getScreenSize(context);
        int width = size[0];
        int height = size[1];

        for (VirtualControllerElement element : elements) {
            JSONObject spec = layout.findElement(element.getElementId());
            if (spec == null) {
                continue;
            }
            android.widget.FrameLayout.LayoutParams params =
                    (android.widget.FrameLayout.LayoutParams) element.getLayoutParams();
            if (params == null) {
                continue;
            }

            boolean anchorRight = spec.optInt("ar", 0) == 1;
            if (anchorRight) {
                put(spec, "x", (width - params.leftMargin - params.width) / (double) width);
            } else {
                put(spec, "x", params.leftMargin / (double) width);
            }
            put(spec, "y", params.topMargin / (double) height);
            put(spec, "w", params.width / (double) height);
            put(spec, "h", params.height / (double) height);
            put(spec, "s", element.getStyle());

            if (element instanceof KeyboardButton) {
                KeyboardButton button = (KeyboardButton) element;
                put(spec, "key", button.getKeyCode());
                put(spec, "name", button.getText());
            } else if (element instanceof DigitalButton) {
                DigitalButton button = (DigitalButton) element;
                put(spec, "short", button.getShortKey());
                put(spec, "long", button.getLongKey());
                put(spec, "name", button.getText());
            }
        }
    }

    public static void resetProfile(final VirtualController controller, final Context context) {
        VirtualControllerLayout active = ensureLayouts(context);
        if (active == null) {
            return;
        }
        VirtualControllerLayout defaultLayout = buildDefaultLayout(context);
        active.elements = copyElements(defaultLayout.elements);
        replaceLayout(context, active);
        if (controller != null) {
            controller.refreshLayout();
        }
    }

    // ------------------------------------------------------------------
    // Editing elements
    // ------------------------------------------------------------------

    public static void addGamepadButton(Context context, int keyFlag, String label) {
        VirtualControllerLayout layout = ensureLayouts(context);
        if (layout == null) {
            return;
        }
        int count = layout.elements.length();
        JSONObject spec = new JSONObject();
        put(spec, "t", TYPE_BUTTON);
        put(spec, "id", layout.nextElementId());
        put(spec, "name", label);
        put(spec, "short", keyFlag);
        put(spec, "long", 0);
        put(spec, "ar", 0);
        put(spec, "x", 0.46 + 0.035 * (count % 4));
        put(spec, "y", 0.68 + 0.05 * (count % 3));
        put(spec, "w", 0.07);
        put(spec, "h", 0.07);
        layout.elements.put(spec);
        replaceLayout(context, layout);
    }

    public static void addKeyboardKey(Context context, int keyCode, String label) {
        VirtualControllerLayout layout = ensureLayouts(context);
        if (layout == null) {
            return;
        }
        int count = layout.elements.length();
        JSONObject spec = new JSONObject();
        put(spec, "t", TYPE_KEY);
        put(spec, "id", layout.nextElementId());
        put(spec, "name", label);
        put(spec, "key", keyCode);
        put(spec, "ar", 0);
        put(spec, "x", 0.42 + 0.045 * (count % 5));
        put(spec, "y", 0.60 + 0.05 * (count % 3));
        put(spec, "w", 0.07);
        put(spec, "h", 0.055);
        put(spec, "s", defaultKeyboardStyle());
        layout.elements.put(spec);
        replaceLayout(context, layout);
    }

    public static void addAnalogStick(Context context, boolean left) {
        VirtualControllerLayout layout = ensureLayouts(context);
        if (layout == null) {
            return;
        }
        JSONObject spec = new JSONObject();
        put(spec, "t", left ? TYPE_LEFT_STICK : TYPE_RIGHT_STICK);
        put(spec, "id", layout.nextElementId());
        put(spec, "name", left ? "左摇杆" : "右摇杆");
        put(spec, "ar", 0);
        put(spec, "x", left ? 0.10 : 0.72);
        put(spec, "y", 0.52);
        put(spec, "w", 0.22);
        put(spec, "h", 0.22);
        layout.elements.put(spec);
        replaceLayout(context, layout);
    }

    public static void addKeyStick(Context context, boolean arrows) {
        VirtualControllerLayout layout = ensureLayouts(context);
        if (layout == null) {
            return;
        }
        int count = layout.elements.length();
        JSONObject spec = new JSONObject();
        put(spec, "t", arrows ? TYPE_KEY_STICK_ARROWS : TYPE_KEY_STICK_WASD);
        put(spec, "id", layout.nextElementId());
        put(spec, "name", arrows ? "方向键" : "WASD");
        put(spec, "ar", 0);
        put(spec, "x", 0.08 + 0.06 * (count % 3));
        put(spec, "y", 0.62 + 0.05 * (count % 3));
        put(spec, "w", 0.22);
        put(spec, "h", 0.22);
        layout.elements.put(spec);
        replaceLayout(context, layout);
    }

    public static void removeElement(Context context, int elementId) {
        VirtualControllerLayout layout = ensureLayouts(context);
        if (layout == null) {
            return;
        }
        JSONArray newElements = new JSONArray();
        for (int i = 0; i < layout.elements.length(); i++) {
            JSONObject spec = layout.elements.optJSONObject(i);
            if (spec != null && spec.optInt("id", -1) != elementId) {
                newElements.put(spec);
            }
        }
        layout.elements = newElements;
        replaceLayout(context, layout);
    }

    public static void rebindElement(Context context, int elementId, int keyFlag) {
        VirtualControllerLayout layout = ensureLayouts(context);
        if (layout == null) {
            return;
        }
        JSONObject spec = layout.findElement(elementId);
        if (spec == null) {
            return;
        }
        put(spec, "short", keyFlag);
        put(spec, "long", 0);
        replaceLayout(context, layout);
    }

    public static void applyThemePreset(Context context, int preset) {
        VirtualControllerLayout layout = ensureLayouts(context);
        if (layout == null) {
            return;
        }
        for (int i = 0; i < layout.elements.length(); i++) {
            JSONObject spec = layout.elements.optJSONObject(i);
            if (spec == null) {
                continue;
            }
            if (preset <= 0) {
                spec.remove("s");
            } else {
                put(spec, "s", themeStyle(preset));
            }
        }
        replaceLayout(context, layout);
    }

    public static void applyElementStyle(Context context, int elementId, JSONObject style) {
        VirtualControllerLayout layout = ensureLayouts(context);
        if (layout == null) {
            return;
        }
        JSONObject spec = layout.findElement(elementId);
        if (spec == null) {
            return;
        }
        put(spec, "s", style);
        replaceLayout(context, layout);
    }

    public static List<ElementInfo> getActiveElementInfos(Context context) {
        VirtualControllerLayout layout = ensureLayouts(context);
        List<ElementInfo> result = new ArrayList<>();
        if (layout == null) {
            return result;
        }

        for (int i = 0; i < layout.elements.length(); i++) {
            JSONObject spec = layout.elements.optJSONObject(i);
            if (spec == null) {
                continue;
            }
            ElementInfo info = new ElementInfo();
            info.id = spec.optInt("id", 0);
            info.type = spec.optString("t", TYPE_BUTTON);
            info.label = spec.optString("name", info.type);
            info.keyFlag = spec.optInt("short", 0);
            info.keyCode = spec.optInt("key", 0);

            JSONObject style = spec.optJSONObject("s");
            if (style == null && TYPE_KEY.equals(info.type)) {
                style = defaultKeyboardStyle();
            }
            info.backgroundColor = style == null ? 0 : style.optInt("bg", 0);
            info.pressedBackgroundColor = style == null ? 0 : style.optInt("pbg", 0);
            info.borderColor = style == null ? 0 : style.optInt("bd", 0);
            info.pressedBorderColor = style == null ? 0 : style.optInt("pbd", 0);
            info.textColor = style == null ? 0 : style.optInt("tx", 0);
            info.pressedTextColor = style == null ? 0 : style.optInt("ptx", 0);
            info.borderWidth = style == null ? -1 : style.optInt("bw", -1);
            info.cornerPercent = style == null ? -1 : style.optInt("cr", -1);
            info.opacity = style == null ? 100 : style.optInt("op", 100);
            result.add(info);
        }
        return result;
    }

    public static String typeLabel(String type) {
        switch (type) {
            case TYPE_DPAD:
                return "方向键";
            case TYPE_LEFT_STICK:
                return "左摇杆";
            case TYPE_RIGHT_STICK:
                return "右摇杆";
            case TYPE_LEFT_TRIGGER:
                return "左扳机";
            case TYPE_RIGHT_TRIGGER:
                return "右扳机";
            case TYPE_KEY:
                return "键盘按键";
            case TYPE_KEY_STICK_WASD:
                return "WASD 摇杆";
            case TYPE_KEY_STICK_ARROWS:
                return "方向键摇杆";
            default:
                return "手柄按键";
        }
    }

    // ------------------------------------------------------------------
    // Styles
    // ------------------------------------------------------------------

    private static JSONObject style(int bg, int pbg, int bd, int pbd,
                                    int tx, int ptx, int bw, int cr) {
        JSONObject style = new JSONObject();
        put(style, "bg", bg);
        put(style, "pbg", pbg);
        put(style, "bd", bd);
        put(style, "pbd", pbd);
        put(style, "tx", tx);
        put(style, "ptx", ptx);
        put(style, "bw", bw);
        put(style, "cr", cr);
        put(style, "op", 100);
        return style;
    }

    private static JSONObject defaultKeyboardStyle() {
        return style(0x66000000, 0xCC1565C0, 0xFF90CAF9, 0xFFFFFFFF,
                0xFFFFFFFF, 0xFFFFFFFF, 2, 22);
    }

    private static JSONObject themeStyle(int preset) {
        switch (preset) {
            case 1:
                return style(0xB3000000, 0xCC1565C0, 0xFFFFFFFF, 0xFFFFFFFF,
                        0xFFFFFFFF, 0xFFFFFFFF, 2, 50);
            case 2:
                return style(0xCC000000, 0xCCFFEB3B, 0xFFFFFF00, 0xFFFFFF00,
                        0xFFFFFFFF, 0xFF000000, 3, 50);
            case 3:
                return style(0x33000000, 0x66FF4081, 0x66FFFFFF, 0xFFFFFFFF,
                        0xFFFFFFFF, 0xFFFFFFFF, 2, 50);
            case 4:
                return style(0x3300E5FF, 0xCCFF00E5, 0xFF00E5FF, 0xFFFF00E5,
                        0xFF00E5FF, 0xFFFFFFFF, 2, 50);
            default:
                return new JSONObject();
        }
    }

    // ------------------------------------------------------------------
    // Legacy migration
    // ------------------------------------------------------------------

    private static void applyLegacyOverrides(VirtualControllerLayout layout,
                                             SharedPreferences pref,
                                             Context context) {
        int[] size = getScreenSize(context);
        int width = size[0];
        int height = size[1];

        for (int i = 0; i < layout.elements.length(); i++) {
            JSONObject spec = layout.elements.optJSONObject(i);
            if (spec == null) {
                continue;
            }
            String raw = pref.getString("" + spec.optInt("id", 0), null);
            if (raw == null) {
                continue;
            }
            try {
                applyLegacyElement(spec, new JSONObject(raw), width, height);
            } catch (JSONException e) {
                e.printStackTrace();
            }
        }
    }

    private static void applyLegacyElement(JSONObject spec, JSONObject configuration,
                                           int width, int height) {
        int left = configuration.optInt("LEFT", Integer.MIN_VALUE);
        int top = configuration.optInt("TOP", Integer.MIN_VALUE);
        int elementWidth = configuration.optInt("WIDTH", Integer.MIN_VALUE);
        int elementHeight = configuration.optInt("HEIGHT", Integer.MIN_VALUE);
        if (left == Integer.MIN_VALUE || top == Integer.MIN_VALUE ||
                elementWidth == Integer.MIN_VALUE || elementHeight == Integer.MIN_VALUE) {
            return;
        }

        if (spec.optInt("ar", 0) == 1) {
            put(spec, "x", (width - left - elementWidth) / (double) width);
        } else {
            put(spec, "x", left / (double) width);
        }
        put(spec, "y", top / (double) height);
        put(spec, "w", elementWidth / (double) height);
        put(spec, "h", elementHeight / (double) height);

        if (configuration.has("SHORT")) {
            put(spec, "short", configuration.optInt("SHORT", 0));
        }
        if (configuration.has("LONG")) {
            put(spec, "long", configuration.optInt("LONG", 0));
        }
    }

    private static void migrateLegacyProfiles(Context context, JSONArray layouts) {
        SharedPreferences pref = getPrefs(context);
        int[] size = getScreenSize(context);
        int width = size[0];
        int height = size[1];

        List<String> names = new ArrayList<>();
        for (String key : pref.getAll().keySet()) {
            if (key.startsWith(PROFILE_PREFIX)) {
                names.add(key.substring(PROFILE_PREFIX.length()));
            }
        }
        Collections.sort(names);

        for (String name : names) {
            String raw = pref.getString(PROFILE_PREFIX + name, null);
            if (raw == null) {
                continue;
            }
            VirtualControllerLayout layout = buildDefaultLayout(context);
            layout.id = UUID.randomUUID().toString();
            layout.name = name;
            try {
                JSONObject profile = new JSONObject(raw);
                for (int i = 0; i < layout.elements.length(); i++) {
                    JSONObject spec = layout.elements.optJSONObject(i);
                    if (spec == null) {
                        continue;
                    }
                    JSONObject configuration = profile.optJSONObject("" + spec.optInt("id", 0));
                    if (configuration != null) {
                        applyLegacyElement(spec, configuration, width, height);
                    }
                }
            } catch (JSONException e) {
                e.printStackTrace();
            }
            layouts.put(layout.toJson());
        }
    }
}
