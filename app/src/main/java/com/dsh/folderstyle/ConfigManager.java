package com.dsh.folderstyle;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

import org.json.JSONObject;

/**
 * Runs inside the launcher process. Pulls config from the module's exported provider,
 * caches decoded images and asks the live launcher views to redraw after changes.
 */
public final class ConfigManager {
    public static final String AUTHORITY = "com.dsh.folderstyle.settings";
    public static final Uri CONFIG_URI = Uri.parse("content://" + AUTHORITY + "/config");
    public static final Uri STATUS_URI = Uri.parse("content://" + AUTHORITY + "/status");
    public static final Uri IMAGE_BASE = Uri.parse("content://" + AUTHORITY + "/image/");

    private static volatile Config sConfig = Config.defaultConfig();
    private static volatile boolean sInitialized;
    private static volatile boolean sLoading;
    private static Context sAppContext;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final AtomicBoolean sReloadQueued = new AtomicBoolean(false);
    private static final Object LOCK = new Object();
    private static final Map<String, Bitmap> IMAGES = new HashMap<>();
    private static final Set<View> VIEWS = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<String> REPORTED = Collections.synchronizedSet(new HashSet<>());

    private ConfigManager() {
    }

    public static Config get() {
        return sConfig;
    }

    /** May be called from any launcher thread; only the first call does real work. */
    public static void init(Context context) {
        if (context == null) return;
        if (sInitialized) return;
        synchronized (ConfigManager.class) {
            if (sInitialized) return;
            Context app = context.getApplicationContext();
            sAppContext = app != null ? app : context;
            try {
                ContentResolver cr = sAppContext.getContentResolver();
                cr.registerContentObserver(CONFIG_URI, false, new ContentObserver(MAIN) {
                    @Override
                    public void onChange(boolean selfChange) {
                        reload();
                    }
                });
            } catch (Throwable ignored) {
            }
            sInitialized = true;
        }
        report(context, "config");
        FolderHooks.reportInstallStatus(context);
        reload();
    }

    /** Reports that a hook actually ran inside the launcher, for the in-app status panel. */
    public static void report(Context ctx, String key) {
        if (ctx == null || key == null) return;
        if (!REPORTED.add(key)) return;
        try {
            Bundle bundle = new Bundle();
            bundle.putString("key", key);
            ctx.getContentResolver().call(STATUS_URI, "report", null, bundle);
        } catch (Throwable ignored) {
            REPORTED.remove(key);
        }
    }

    public static void reload() {
        if (sLoading) {
            sReloadQueued.set(true);
            return;
        }
        sLoading = true;
        final Context ctx = sAppContext;
        if (ctx == null) {
            sLoading = false;
            return;
        }
        new Thread(() -> {
            String json = null;
            try (Cursor c = ctx.getContentResolver().query(CONFIG_URI, null, null, null, null)) {
                if (c != null && c.moveToFirst()) json = c.getString(0);
            } catch (Throwable ignored) {
            }
            if (json != null) {
                long restartToken = -1L;
                try {
                    restartToken = new JSONObject(json).optLong("restart", -1L);
                } catch (Throwable ignored) {
                }
                boolean shouldRestart = false;
                if (restartToken >= 0L) {
                    // Persist the token in the launcher process so a request made before the
                    // first config load is still honored, and a self-kill never loops.
                    SharedPreferences state = ctx.getSharedPreferences(
                            "folderstyle_state", Context.MODE_PRIVATE);
                    long seen = state.getLong("restart_seen", -1L);
                    if (seen < 0L) {
                        shouldRestart = restartToken > 0L;
                    } else if (restartToken > seen) {
                        shouldRestart = true;
                    }
                    if (restartToken != seen) {
                        state.edit().putLong("restart_seen", restartToken).commit();
                    }
                }
                try {
                    sConfig = Config.fromJson(json);
                    pruneImages();
                } catch (Throwable ignored) {
                }
                if (shouldRestart) {
                    MAIN.postDelayed(() -> {
                        try {
                            android.os.Process.killProcess(android.os.Process.myPid());
                        } catch (Throwable ignored) {
                        }
                    }, 250L);
                }
            }
            sLoading = false;
            MAIN.post(ConfigManager::invalidateAll);
            if (sReloadQueued.compareAndSet(true, false)) reload();
        }, "FolderStyleConfig").start();
    }

    public static void registerView(View view) {
        if (view == null) return;
        synchronized (LOCK) {
            VIEWS.add(view);
        }
    }

    public static void invalidateAll() {
        try {
            DockHooks.onConfigChanged();
        } catch (Throwable ignored) {
        }
        ArrayList<View> copy;
        synchronized (LOCK) {
            copy = new ArrayList<>(VIEWS);
        }
        for (View v : copy) {
            try {
                if (v != null) {
                    v.invalidate();
                    if (v.getParent() instanceof View) ((View) v.getParent()).invalidate();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    public static Bitmap getBitmap(String name) {
        return getBitmap(name, false);
    }

    public static Bitmap getBitmap(String name, boolean ninePatch) {
        if (name == null || name.isEmpty() || !ImageStore.validName(name)) return null;
        String key = imageKey(name, ninePatch);
        synchronized (IMAGES) {
            Bitmap cached = IMAGES.get(key);
            if (cached != null && !cached.isRecycled()) return cached;
        }
        Context ctx = sAppContext;
        if (ctx == null) return null;
        Bitmap bmp = null;
        try {
            Uri uri = IMAGE_BASE.buildUpon().appendPath(name).build();
            ContentResolver cr = ctx.getContentResolver();
            byte[] bytes;
            try (InputStream in = cr.openInputStream(uri)) {
                bytes = readAll(in);
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                int sample = 1;
                if (!ninePatch) {
                    int max = 2048;
                    while (bounds.outWidth / sample > max || bounds.outHeight / sample > max) sample *= 2;
                }
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = sample;
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
                if (bmp != null) {
                    NinePatchRegistry.register(bmp, bytes);
                }
            }
        } catch (Throwable ignored) {
        }
        if (bmp != null) {
            synchronized (IMAGES) {
                IMAGES.put(key, bmp);
            }
        }
        return bmp;
    }

    private static String imageKey(String name, boolean ninePatch) {
        return name + (ninePatch ? "#9" : "#1");
    }

    private static byte[] readAll(InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static void pruneImages() {
        HashSet<String> keep = new HashSet<>();
        Config c = sConfig;
        for (int i = 0; i < Config.CAT_COUNT; i++) {
            Style s = c.get(i);
            if (s != null && s.image != null && !s.image.isEmpty()) keep.add(s.image);
        }
        synchronized (IMAGES) {
            ArrayList<String> remove = new ArrayList<>();
            for (String key : IMAGES.keySet()) {
                int hash = key.indexOf('#');
                String base = hash >= 0 ? key.substring(0, hash) : key;
                if (!keep.contains(base)) remove.add(key);
            }
            for (String key : remove) {
                Bitmap b = IMAGES.remove(key);
                if (b != null) b.recycle();
            }
        }
    }
}
