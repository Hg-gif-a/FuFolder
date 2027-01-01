package com.dsh.folderstyle;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;

import org.json.JSONObject;

/** One background recipe. Colors are ARGB ints. */
public final class Style {
    public static final int MODE_SYSTEM = 0;
    public static final int MODE_COLOR = 1;
    public static final int MODE_GRADIENT = 2;
    public static final int MODE_IMAGE = 3;

    public static final int IMAGE_CROP = 0;
    public static final int IMAGE_STRETCH = 1;
    public static final int IMAGE_FIT = 2;

    public int mode = MODE_SYSTEM;
    public int color = 0xFFFFFFFF;
    public int color2 = 0xFFFFC1DE;
    public int angle = 135;
    public int opacity = 100;
    /** -1 means use the launcher's own corner radius. */
    public int cornerDp = -1;
    public int strokeColor = 0xFFFFFFFF;
    public int strokeWidthDp = 0;
    public int insetDp = 0;
    public String image = "";
    public int imageScale = IMAGE_CROP;
    public boolean ninePatch = false;
    public String preset = "system";

    public Style() {
    }

    public Style copy() {
        Style s = new Style();
        s.mode = mode;
        s.color = color;
        s.color2 = color2;
        s.angle = angle;
        s.opacity = opacity;
        s.cornerDp = cornerDp;
        s.strokeColor = strokeColor;
        s.strokeWidthDp = strokeWidthDp;
        s.insetDp = insetDp;
        s.image = image;
        s.imageScale = imageScale;
        s.ninePatch = ninePatch;
        s.preset = preset;
        return s;
    }

    public boolean isSystem() {
        return mode == MODE_SYSTEM;
    }

    public static int parseColor(String value, int fallback) {
        if (value == null) return fallback;
        try {
            String v = value.trim();
            if (v.isEmpty()) return fallback;
            if (!v.startsWith("#")) v = "#" + v;
            if (v.length() == 7) v = "#FF" + v.substring(1);
            if (v.length() != 9) return fallback;
            return (int) Long.parseLong(v.substring(1), 16);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    public static String colorText(int color) {
        return String.format("#%08X", color);
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("mode", mode);
            o.put("color", colorText(color));
            o.put("color2", colorText(color2));
            o.put("angle", angle);
            o.put("opacity", opacity);
            o.put("cornerDp", cornerDp);
            o.put("strokeColor", colorText(strokeColor));
            o.put("strokeWidthDp", strokeWidthDp);
            o.put("insetDp", insetDp);
            o.put("image", image == null ? "" : image);
            o.put("imageScale", imageScale);
            o.put("ninePatch", ninePatch);
            o.put("preset", preset == null ? "custom" : preset);
        } catch (Throwable ignored) {
        }
        return o;
    }

    public static Style fromJson(JSONObject o) {
        Style s = new Style();
        if (o == null) return s;
        s.mode = clamp(o.optInt("mode", MODE_SYSTEM), 0, 3);
        s.color = parseColor(o.optString("color", "#FFFFFFFF"), 0xFFFFFFFF);
        s.color2 = parseColor(o.optString("color2", "#FFFFC1DE"), 0xFFFFC1DE);
        s.angle = o.optInt("angle", 135);
        s.opacity = clamp(o.optInt("opacity", 100), 0, 100);
        s.cornerDp = o.optInt("cornerDp", -1);
        s.strokeColor = parseColor(o.optString("strokeColor", "#FFFFFFFF"), 0xFFFFFFFF);
        s.strokeWidthDp = clamp(o.optInt("strokeWidthDp", 0), 0, 12);
        s.insetDp = clamp(o.optInt("insetDp", 0), 0, 24);
        s.image = o.optString("image", "");
        if (s.image == null) s.image = "";
        s.imageScale = clamp(o.optInt("imageScale", IMAGE_CROP), 0, 2);
        s.ninePatch = o.optBoolean("ninePatch", false);
        s.preset = o.optString("preset", "custom");
        return s;
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
