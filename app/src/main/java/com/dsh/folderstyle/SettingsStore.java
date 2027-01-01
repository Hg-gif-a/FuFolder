package com.dsh.folderstyle;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

/** Persistence for the module app and its exported provider. */
public final class SettingsStore {
    private static final String PREFS = "module_settings";
    private static final String KEY_CONFIG = "config_json";
    private static final String KEY_VERSION = "config_version";
    private static final String KEY_RESTART_TOKEN = "restart_token";
    private static final String STATUS_PREFS = "hook_status";

    private SettingsStore() {
    }

    public static Config load(Context context) {
        try {
            SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            return Config.fromJson(sp.getString(KEY_CONFIG, null));
        } catch (Throwable ignored) {
            return Config.defaultConfig();
        }
    }

    public static void save(Context context, Config config) {
        try {
            SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            JSONObject json = config.toJson();
            int version = sp.getInt(KEY_VERSION, 0) + 1;
            sp.edit()
                    .putString(KEY_CONFIG, json.toString())
                    .putInt(KEY_VERSION, version)
                    .apply();
        } catch (Throwable ignored) {
        }
    }

    public static String loadJson(Context context) {
        return load(context).toJson().toString();
    }

    public static void reportHook(Context context, String key) {
        try {
            context.getSharedPreferences(STATUS_PREFS, Context.MODE_PRIVATE)
                    .edit().putLong(key, System.currentTimeMillis()).apply();
        } catch (Throwable ignored) {
        }
    }

    public static long hookTime(Context context, String key) {
        try {
            return context.getSharedPreferences(STATUS_PREFS, Context.MODE_PRIVATE)
                    .getLong(key, 0L);
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    /** Incrementing this token asks the launcher process to kill itself and let Android restart it. */
    public static long bumpRestartToken(Context context) {
        try {
            SharedPreferences sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            long token = sp.getLong(KEY_RESTART_TOKEN, 0L) + 1L;
            sp.edit().putLong(KEY_RESTART_TOKEN, token).commit();
            return token;
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    public static long getRestartToken(Context context) {
        try {
            return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getLong(KEY_RESTART_TOKEN, 0L);
        } catch (Throwable ignored) {
            return 0L;
        }
    }
}
