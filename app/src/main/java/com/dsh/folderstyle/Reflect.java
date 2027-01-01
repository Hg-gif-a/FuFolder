package com.dsh.folderstyle;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import de.robv.android.xposed.XposedHelpers;

/** Small reflection helper that walks the class hierarchy instead of assuming fields are local. */
public final class Reflect {
    private Reflect() {
    }

    public static Field field(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    public static Object get(Object obj, String name) {
        if (obj == null) return null;
        Field f = field(obj.getClass(), name);
        if (f == null) return null;
        try {
            return f.get(obj);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean has(Object obj, String name) {
        return obj != null && field(obj.getClass(), name) != null;
    }

    public static int getInt(Object obj, String name, int fallback) {
        Object v = get(obj, name);
        return v instanceof Number ? ((Number) v).intValue() : fallback;
    }

    public static float getFloat(Object obj, String name, float fallback) {
        Object v = get(obj, name);
        return v instanceof Number ? ((Number) v).floatValue() : fallback;
    }

    public static boolean getBoolean(Object obj, String name, boolean fallback) {
        Object v = get(obj, name);
        return v instanceof Boolean ? (Boolean) v : fallback;
    }

    public static Object call(Object obj, String name, Object... args) {
        if (obj == null) return null;
        try {
            return XposedHelpers.callMethod(obj, name, args);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean hasMethod(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name)) return true;
            }
        }
        return false;
    }
}
