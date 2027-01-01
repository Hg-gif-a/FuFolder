package com.dsh.folderstyle;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Hooks the bottom dock of ColorOS 16 (OplusHotseat).
 *
 * The dock background is the background Drawable of OplusHotseat.mShortcutsAndWidgets.
 * We wrap the original drawable and replace what is drawn when the Dock category is custom;
 * the system drawable is retained and delegated to in "follow system" mode.
 */
public final class DockHooks {
    private static final Map<View, Boolean> HOTSEATS = new WeakHashMap<>();
    private static boolean sInstalled;
    private static boolean sSetBgHooked;
    private static boolean sBlurHooked;
    private static boolean sReportedError;

    private DockHooks() {
    }

    public static void install(XC_LoadPackage.LoadPackageParam lp) {
        Class<?> hotseat = XposedHelpers.findClassIfExists(
                "com.android.launcher3.OplusHotseat", lp.classLoader);
        if (hotseat == null) {
            XposedBridge.log("FolderStyle: OplusHotseat not found, dock background disabled");
            return;
        }

        try {
            XposedBridge.hookAllConstructors(hotseat, new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (!(param.thisObject instanceof View)) return;
                    View view = (View) param.thisObject;
                    synchronized (HOTSEATS) {
                        HOTSEATS.put(view, Boolean.TRUE);
                    }
                    reportInstall(view.getContext());
                }
            });
        } catch (Throwable t) {
            logError("constructor", t);
        }

        try {
            XposedBridge.hookAllMethods(hotseat, "setDockerBackground", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.args == null || param.args.length != 0) return;
                    if (!(param.thisObject instanceof View)) return;
                    try {
                        apply((View) param.thisObject);
                    } catch (Throwable t) {
                        logError("setDockerBackground", t);
                    }
                }
            });
            sSetBgHooked = true;
        } catch (Throwable t) {
            logError("setDockerBackground hook", t);
        }

        try {
            XposedBridge.hookAllMethods(hotseat, "createBlurDrawable", new XC_MethodHook() {
                @Override
                protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args == null || param.args.length != 0) return;
                    if (!(param.thisObject instanceof View)) return;
                    try {
                        View view = (View) param.thisObject;
                        DockBackgroundDrawable wrapper = currentWrapper(view);
                        if (wrapper != null && isCustomDock(view.getContext())) {
                            // Keep the custom drawable instead of making the system allocate
                            // a fresh blur drawable on every dock layout.
                            param.setResult(wrapper);
                        }
                    } catch (Throwable t) {
                        logError("createBlurDrawable", t);
                    }
                }
            });
            sBlurHooked = true;
        } catch (Throwable t) {
            // The method is private on some versions; this is only a performance optimization.
            XposedBridge.log("FolderStyle: dock blur fast path unavailable: " + t);
        }

        try {
            XposedBridge.hookAllMethods(hotseat, "onLayout", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    if (param.args == null || param.args.length != 5) return;
                    if (!(param.thisObject instanceof View)) return;
                    try {
                        apply((View) param.thisObject);
                    } catch (Throwable t) {
                        logError("onLayout", t);
                    }
                }
            });
        } catch (Throwable t) {
            logError("onLayout hook", t);
        }

        sInstalled = true;
        XposedBridge.log("FolderStyle: OplusHotseat dock hooks installed"
                + " (background=" + sSetBgHooked + ", blur=" + sBlurHooked + ")");
    }

    /** Called after the launcher config reloads, so style changes apply immediately. */
    public static void onConfigChanged() {
        if (!sInstalled) return;
        ArrayList<View> copy;
        synchronized (HOTSEATS) {
            copy = new ArrayList<>(HOTSEATS.keySet());
        }
        for (View view : copy) {
            try {
                apply(view);
            } catch (Throwable t) {
                logError("config change", t);
            }
        }
    }

    private static void apply(View hotseat) {
        ViewGroup dock = dockView(hotseat);
        if (dock == null) return;
        Context ctx = hotseat.getContext();
        if (ctx == null) return;
        ConfigManager.init(ctx);
        Config config = ConfigManager.get();
        Style style = config == null ? null : config.get(Config.CAT_DOCK);
        if (style == null) style = new Style();

        Drawable current = dock.getBackground();
        if (dock.getChildCount() == 0) {
            if (current instanceof DockBackgroundDrawable) {
                dock.setBackground(null);
            }
            return;
        }

        if (style.mode == Style.MODE_SYSTEM) {
            if (current instanceof DockBackgroundDrawable) {
                dock.setBackground(((DockBackgroundDrawable) current).getSystemDrawable());
            }
            return;
        }

        ConfigManager.registerView(dock);
        ConfigManager.report(ctx, "dock");
        if (current instanceof DockBackgroundDrawable) return;

        int alpha = 255;
        if (current != null) {
            try {
                alpha = current.getAlpha();
            } catch (Throwable ignored) {
            }
        } else {
            alpha = Reflect.getBoolean(hotseat, "mBackgroundVisible", true) ? 255 : 0;
        }
        DockBackgroundDrawable wrapper = new DockBackgroundDrawable(ctx, current);
        wrapper.setAlpha(alpha);
        dock.setBackground(wrapper);
    }

    private static DockBackgroundDrawable currentWrapper(View hotseat) {
        ViewGroup dock = dockView(hotseat);
        if (dock == null) return null;
        Drawable background = dock.getBackground();
        return background instanceof DockBackgroundDrawable ? (DockBackgroundDrawable) background : null;
    }

    private static ViewGroup dockView(View hotseat) {
        Object view = Reflect.get(hotseat, "mShortcutsAndWidgets");
        return view instanceof ViewGroup ? (ViewGroup) view : null;
    }

    private static boolean isCustomDock(Context ctx) {
        if (ctx == null) return false;
        ConfigManager.init(ctx);
        Config config = ConfigManager.get();
        return config != null && config.get(Config.CAT_DOCK).mode != Style.MODE_SYSTEM;
    }

    private static void reportInstall(Context ctx) {
        if (ctx == null) return;
        try {
            ConfigManager.init(ctx);
            ConfigManager.report(ctx, "inst_dock_hotseat_ok");
            ConfigManager.report(ctx, sSetBgHooked ? "inst_dock_hook_ok" : "inst_dock_hook_fail");
        } catch (Throwable ignored) {
        }
    }

    private static void logError(String where, Throwable t) {
        if (sReportedError) return;
        sReportedError = true;
        XposedBridge.log("FolderStyle: dock " + where + " failed: " + t);
    }
}
