package com.dsh.folderstyle;

import org.json.JSONObject;

/** All configurable targets. */
public final class Config {
    public static final int CAT_SMALL = 0;
    public static final int CAT_BIG_NINE = 1;
    public static final int CAT_BIG_FOUR = 2;
    public static final int CAT_BIG_HIGHLIGHT = 3;
    public static final int CAT_BIG_DEFAULT = 4;
    public static final int CAT_CARD = 5;
    public static final int CAT_WIDGET = 6;
    public static final int CAT_BIG_3X1 = 7;
    public static final int CAT_BIG_1X3 = 8;
    public static final int CAT_DOCK = 9;
    public static final int CAT_COUNT = 10;

    public Style[] styles = new Style[CAT_COUNT];

    public Config() {
        for (int i = 0; i < CAT_COUNT; i++) styles[i] = new Style();
    }

    public static Config defaultConfig() {
        return new Config();
    }

    public Style get(int category) {
        if (category < 0 || category >= CAT_COUNT) return new Style();
        return styles[category];
    }

    public void set(int category, Style style) {
        if (category < 0 || category >= CAT_COUNT) return;
        styles[category] = style == null ? new Style() : style;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("version", 2);
            o.put("small", styles[CAT_SMALL].toJson());
            o.put("bigNine", styles[CAT_BIG_NINE].toJson());
            o.put("bigFour", styles[CAT_BIG_FOUR].toJson());
            o.put("bigHighlight", styles[CAT_BIG_HIGHLIGHT].toJson());
            o.put("bigDefault", styles[CAT_BIG_DEFAULT].toJson());
            o.put("card", styles[CAT_CARD].toJson());
            o.put("widget", styles[CAT_WIDGET].toJson());
            o.put("big3x1", styles[CAT_BIG_3X1].toJson());
            o.put("big1x3", styles[CAT_BIG_1X3].toJson());
            o.put("dock", styles[CAT_DOCK].toJson());
        } catch (Throwable ignored) {
        }
        return o;
    }

    public static Config fromJson(String json) {
        Config c = defaultConfig();
        if (json == null || json.trim().isEmpty()) return c;
        try {
            JSONObject o = new JSONObject(json);
            c.styles[CAT_SMALL] = Style.fromJson(o.optJSONObject("small"));
            c.styles[CAT_BIG_NINE] = Style.fromJson(o.optJSONObject("bigNine"));
            c.styles[CAT_BIG_FOUR] = Style.fromJson(o.optJSONObject("bigFour"));
            c.styles[CAT_BIG_HIGHLIGHT] = Style.fromJson(o.optJSONObject("bigHighlight"));
            c.styles[CAT_BIG_DEFAULT] = Style.fromJson(o.optJSONObject("bigDefault"));
            c.styles[CAT_CARD] = Style.fromJson(o.optJSONObject("card"));
            c.styles[CAT_WIDGET] = Style.fromJson(o.optJSONObject("widget"));
            c.styles[CAT_BIG_3X1] = Style.fromJson(o.optJSONObject("big3x1"));
            c.styles[CAT_BIG_1X3] = Style.fromJson(o.optJSONObject("big1x3"));
            c.styles[CAT_DOCK] = Style.fromJson(o.optJSONObject("dock"));
        } catch (Throwable ignored) {
        }
        return c;
    }
}
