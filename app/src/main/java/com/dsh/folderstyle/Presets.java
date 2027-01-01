package com.dsh.folderstyle;

import java.util.ArrayList;
import java.util.List;

/** Built-in presets. Every preset is a full Style recipe; users can edit afterwards. */
public final class Presets {
    public static final class Preset {
        public final String id;
        public final String name;
        public final Style style;

        Preset(String id, String name, Style style) {
            this.id = id;
            this.name = name;
            this.style = style;
        }
    }

    public static final String CUSTOM_ID = "custom";
    public static final String CUSTOM_NAME = "自定义";

    private static final List<Preset> PRESETS = new ArrayList<>();

    static {
        add("system", "跟随系统", system());
        add("pure_white", "纯白", solid(0xFFFFFFFF, 0));
        add("white_translucent", "半透明白", solid(0xB3FFFFFF, 0));
        add("frosted", "磨砂白", solid(0xCCFFFFFF, 1));
        add("dark", "深色半透明", solid(0xB3000000, 0));
        add("transparent", "完全透明", solid(0x00000000, 0));
        add("glass", "玻璃描边", solid(0x66FFFFFF, 1));
        add("pink_gradient", "粉色渐变", gradient(0xFFFFE6F2, 0xFFFFBFD9));
        add("blue_gradient", "蓝色渐变", gradient(0xFFE3F2FF, 0xFFB8D9FF));
        add("mint_gradient", "薄荷渐变", gradient(0xFFE8FFF4, 0xFFB8F0DA));
        add("warm_gradient", "暖橙渐变", gradient(0xFFFFF1E0, 0xFFFFD7B5));
        add("ink", "墨黑描边", solid(0xCC111111, 1));
    }

    private Presets() {
    }

    private static void add(String id, String name, Style style) {
        style.preset = id;
        PRESETS.add(new Preset(id, name, style));
    }

    private static Style system() {
        Style s = new Style();
        s.mode = Style.MODE_SYSTEM;
        s.preset = "system";
        return s;
    }

    private static Style solid(int color, int strokeDp) {
        Style s = new Style();
        s.mode = Style.MODE_COLOR;
        s.color = color;
        s.strokeWidthDp = strokeDp;
        s.strokeColor = 0x66FFFFFF;
        s.opacity = 100;
        s.cornerDp = -1;
        if (color == 0xB3000000) s.strokeColor = 0x33FFFFFF;
        return s;
    }

    private static Style gradient(int c1, int c2) {
        Style s = new Style();
        s.mode = Style.MODE_GRADIENT;
        s.color = c1;
        s.color2 = c2;
        s.angle = 135;
        s.opacity = 100;
        s.cornerDp = -1;
        return s;
    }

    public static List<Preset> all() {
        return PRESETS;
    }

    public static Preset byId(String id) {
        if (id == null) return null;
        for (Preset p : PRESETS) {
            if (p.id.equals(id)) return p;
        }
        return null;
    }
}
