package com.limelight.binding.input.virtual_controller;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * A named on-screen-controller layout. Element positions are stored as fractions of the
 * screen so the same layout works across different display sizes.
 */
public class VirtualControllerLayout {
    public String id;
    public String name;
    public JSONArray elements;

    public VirtualControllerLayout(String id, String name, JSONArray elements) {
        this.id = id;
        this.name = name;
        this.elements = elements == null ? new JSONArray() : elements;
    }

    public static VirtualControllerLayout fromJson(JSONObject json) {
        if (json == null) {
            return null;
        }
        JSONArray elements = json.optJSONArray("elements");
        if (elements == null) {
            elements = new JSONArray();
        }
        return new VirtualControllerLayout(
                json.optString("id", ""),
                json.optString("name", "布局"),
                elements);
    }

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("id", id);
            json.put("name", name);
            json.put("elements", elements);
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return json;
    }

    public VirtualControllerLayout copy(String newId, String newName) {
        try {
            return new VirtualControllerLayout(newId, newName, new JSONArray(elements.toString()));
        } catch (JSONException e) {
            return new VirtualControllerLayout(newId, newName, new JSONArray());
        }
    }

    public JSONObject findElement(int elementId) {
        for (int i = 0; i < elements.length(); i++) {
            JSONObject element = elements.optJSONObject(i);
            if (element != null && element.optInt("id", -1) == elementId) {
                return element;
            }
        }
        return null;
    }

    public int nextElementId() {
        int max = 20;
        for (int i = 0; i < elements.length(); i++) {
            JSONObject element = elements.optJSONObject(i);
            if (element != null) {
                max = Math.max(max, element.optInt("id", 0));
            }
        }
        return max + 1;
    }
}
