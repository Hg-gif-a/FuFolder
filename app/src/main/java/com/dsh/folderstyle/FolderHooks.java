package com.dsh.folderstyle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.util.SparseArray;
import android.view.View;
import android.view.ViewParent;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Hooks closed-folder backgrounds. Older ColorOS launchers draw the background in
 * OplusPreviewBackground.drawBackground; newer launchers (which have three big-folder layouts)
 * draw it through OplusPreviewBackground.mBgView / FolderRoundImageView. Both paths are hooked.
 */
public final class FolderHooks {
    private static Class<?> sBigClass;
    private static Class<?> sFolderIconClass;
    private static Class<?> sBigFolderIconClass;
    private static Class<?> sFlexibleFolderIconClass;
    private static boolean sPreviewClassFound;
    private static boolean sPreviewDrawHooked;
    private static boolean sBaseDrawHooked;
    private static boolean sPreviewSetBgHooked;
    private static boolean sBigClassFound;
    private static boolean sBigDrawHooked;
    private static boolean sBigSetBgHooked;
    private static boolean sBgViewClassFound;
    private static boolean sBgViewDrawHooked;
    private static boolean sReportedSmall;
    private static boolean sReportedBig;
    private static boolean sReportedBgView;
    private static final Map<View, Detect> DETECT = new WeakHashMap<>();
    private static final Map<View, WeakReference<View>> BG_OWNERS = new WeakHashMap<>();

    private FolderHooks() {
    }

    private static final class Detect {
        int kind;
        long at;
    }

    public static void install(XC_LoadPackage.LoadPackageParam lp) {
        ClassLoader cl = lp.classLoader;
        Class<?> preview = XposedHelpers.findClassIfExists(
                "com.android.launcher3.folder.OplusPreviewBackground", cl);
        sPreviewClassFound = preview != null;
        sBigClass = XposedHelpers.findClassIfExists(
                "com.android.launcher3.folder.big.BigFolderBackground", cl);
        sBigClassFound = sBigClass != null;
        sFolderIconClass = XposedHelpers.findClassIfExists(
                "com.android.launcher3.folder.FolderIcon", cl);
        sBigFolderIconClass = XposedHelpers.findClassIfExists(
                "com.android.launcher3.folder.big.BigFolderIcon", cl);
        sFlexibleFolderIconClass = XposedHelpers.findClassIfExists(
                "com.android.launcher3.folder.FlexibleFolderIcon", cl);

        if (preview != null) {
            try {
                XposedHelpers.findAndHookMethod(preview, "drawBackground", Canvas.class, newDrawHook());
                sPreviewDrawHooked = true;
                XposedBridge.log("FolderStyle: preview drawBackground hook installed");
            } catch (Throwable t) {
                XposedBridge.log("FolderStyle: preview drawBackground failed: " + t);
            }
            try {
                // ColorOS 16.4.5 uses drawBackground(Canvas, ConvertBgParams, ItemInfo)
                // while a folder icon is animating/falling. Replace that system background too.
                Set<XC_MethodHook.Unhook> hooks = XposedBridge.hookAllMethods(
                        preview, "drawBackground", newConvertDrawHook());
                if (!hooks.isEmpty()) {
                    XposedBridge.log("FolderStyle: preview convert background hook installed");
                }
            } catch (Throwable t) {
                XposedBridge.log("FolderStyle: preview convert background failed: " + t);
            }
            try {
                Set<XC_MethodHook.Unhook> hooks = XposedBridge.hookAllMethods(
                        preview, "setBackground", newSetBgHook());
                sPreviewSetBgHooked = !hooks.isEmpty();
                if (sPreviewSetBgHooked) {
                    XposedBridge.log("FolderStyle: preview setBackground hook installed");
                }
            } catch (Throwable t) {
                XposedBridge.log("FolderStyle: preview setBackground failed: " + t);
            }
            try {
                XposedBridge.hookAllMethods(preview, "setup", newSetupHook());
            } catch (Throwable t) {
                XposedBridge.log("FolderStyle: preview setup hook failed: " + t);
            }
        } else {
            XposedBridge.log("FolderStyle: OplusPreviewBackground not found");
        }

        if (!sPreviewDrawHooked) {
            Class<?> base = XposedHelpers.findClassIfExists(
                    "com.android.launcher3.folder.PreviewBackground", cl);
            if (base != null) {
                try {
                    XposedHelpers.findAndHookMethod(base, "drawBackground", Canvas.class, newDrawHook());
                    sBaseDrawHooked = true;
                    XposedBridge.log("FolderStyle: PreviewBackground drawBackground hook installed");
                } catch (Throwable t) {
                    XposedBridge.log("FolderStyle: base drawBackground failed: " + t);
                }
            }
        }

        if (sBigClass != null) {
            try {
                Set<XC_MethodHook.Unhook> hooks = XposedBridge.hookAllMethods(
                        sBigClass, "drawBackground", newBigDrawHook());
                sBigDrawHooked = !hooks.isEmpty();
                if (sBigDrawHooked) {
                    XposedBridge.log("FolderStyle: big drawBackground hook installed");
                }
            } catch (Throwable t) {
                XposedBridge.log("FolderStyle: big drawBackground failed: " + t);
            }
            try {
                Set<XC_MethodHook.Unhook> hooks = XposedBridge.hookAllMethods(
                        sBigClass, "setBackground", newSetBgHook());
                sBigSetBgHooked = sPreviewSetBgHooked || !hooks.isEmpty();
            } catch (Throwable t) {
                XposedBridge.log("FolderStyle: big setBackground failed: " + t);
                sBigSetBgHooked = sPreviewSetBgHooked;
            }
            try {
                XposedBridge.hookAllMethods(sBigClass, "setup", newSetupHook());
            } catch (Throwable t) {
                XposedBridge.log("FolderStyle: big setup hook failed: " + t);
            }
        } else {
            XposedBridge.log("FolderStyle: BigFolderBackground not found");
        }

        Class<?> bgView = XposedHelpers.findClassIfExists(
                "com.android.launcher3.folder.FolderRoundImageView", cl);
        sBgViewClassFound = bgView != null;
        if (bgView != null) {
            try {
                Set<XC_MethodHook.Unhook> hooks = XposedBridge.hookAllMethods(
                        bgView, "onDraw", new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) {
                                if (param.args == null || param.args.length != 1
                                        || !(param.args[0] instanceof Canvas)) {
                                    return;
                                }
                                try {
                                    if (drawOnBackgroundView((View) param.thisObject,
                                            (Canvas) param.args[0])) {
                                        // A custom background completely replaces the system
                                        // folder background, including its cover/blur drawable.
                                        param.setResult(null);
                                    }
                                } catch (Throwable t) {
                                    if (!sReportedBgView) {
                                        sReportedBgView = true;
                                        XposedBridge.log("FolderStyle: background view draw failed: " + t);
                                    }
                                }
                            }
                        });
                sBgViewDrawHooked = !hooks.isEmpty();
                if (sBgViewDrawHooked) {
                    XposedBridge.log("FolderStyle: FolderRoundImageView hook installed");
                }
            } catch (Throwable t) {
                XposedBridge.log("FolderStyle: FolderRoundImageView hook failed: " + t);
            }
        }
    }

    /** Called once after the launcher has loaded the module, to show what actually exists. */
    public static void reportInstallStatus(Context ctx) {
        if (ctx == null) return;
        reportPair(ctx, "inst_preview_class", sPreviewClassFound);
        reportPair(ctx, "inst_preview_draw", sPreviewDrawHooked);
        reportPair(ctx, "inst_base_draw", sBaseDrawHooked);
        reportPair(ctx, "inst_preview_setbg", sPreviewSetBgHooked);
        reportPair(ctx, "inst_foldericon_class", sFolderIconClass != null);
        reportPair(ctx, "inst_bigicon_class", sBigFolderIconClass != null);
        reportPair(ctx, "inst_flexibleicon_class", sFlexibleFolderIconClass != null);
        reportPair(ctx, "inst_big_class", sBigClassFound);
        reportPair(ctx, "inst_big_draw", sBigDrawHooked);
        reportPair(ctx, "inst_big_setbg", sBigSetBgHooked);
        reportPair(ctx, "inst_bgview_class", sBgViewClassFound);
        reportPair(ctx, "inst_bgview_draw", sBgViewDrawHooked);
    }

    private static void reportPair(Context ctx, String key, boolean ok) {
        ConfigManager.report(ctx, key + (ok ? "_ok" : "_fail"));
    }

    private static XC_MethodHook newDrawHook() {
        return new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                try {
                    // Big folders use the one-argument path when they are not animating.
                    if (sBigClass != null && sBigClass.isInstance(param.thisObject)) {
                        if (handleBigFlat(param.thisObject, (Canvas) param.args[0])) {
                            param.setResult(null);
                        }
                        return;
                    }
                    if (handleSmall(param.thisObject, (Canvas) param.args[0])) {
                        param.setResult(null);
                    }
                } catch (Throwable t) {
                    if (!sReportedSmall) {
                        sReportedSmall = true;
                        XposedBridge.log("FolderStyle: small folder draw failed: " + t);
                    }
                }
            }
        };
    }

    private static XC_MethodHook newBigDrawHook() {
        return new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.args == null || param.args.length != 2
                        || !(param.args[0] instanceof Canvas) || param.args[1] == null) {
                    return;
                }
                try {
                    if (handleBig(param.thisObject, (Canvas) param.args[0], param.args[1])) {
                        param.setResult(null);
                    }
                } catch (Throwable t) {
                    if (!sReportedBig) {
                        sReportedBig = true;
                        XposedBridge.log("FolderStyle: big folder draw failed: " + t);
                    }
                }
            }
        };
    }

    private static XC_MethodHook newConvertDrawHook() {
        return new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                if (param.args == null || param.args.length != 3
                        || !(param.args[0] instanceof Canvas)
                        || param.args[1] == null || param.args[2] == null) {
                    return;
                }
                try {
                    if (drawConvertBackground(param.thisObject, (Canvas) param.args[0],
                            param.args[1])) {
                        param.setResult(null);
                    }
                } catch (Throwable t) {
                    if (!sReportedBig) {
                        sReportedBig = true;
                        XposedBridge.log("FolderStyle: convert background draw failed: " + t);
                    }
                }
            }
        };
    }

    private static XC_MethodHook newSetBgHook() {
        return new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    Object bg = param.thisObject;
                    Context ctx = contextOf(bg);
                    if (ctx == null) return;
                    ConfigManager.init(ctx);
                    View owner = ownerOf(bg);
                    boolean big = owner != null ? isBigFolderIcon(owner)
                            : (sBigClass != null && sBigClass.isInstance(bg));
                    ConfigManager.report(ctx, big ? "big_setbg_run" : "preview_setbg_run");
                    rememberBgView(bg);
                } catch (Throwable ignored) {
                }
            }
        };
    }

    private static XC_MethodHook newSetupHook() {
        return new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    rememberBgView(param.thisObject);
                } catch (Throwable ignored) {
                }
            }
        };
    }

    private static boolean handleSmall(Object bg, Canvas canvas) {
        Context ctx = contextOf(bg);
        if (ctx == null) return false;
        ConfigManager.init(ctx);
        ConfigManager.report(ctx, "small");
        if (useBackgroundView(bg)) return false;

        Style style = ConfigManager.get().get(Config.CAT_SMALL);
        if (style.mode == Style.MODE_SYSTEM) return false;

        View owner = ownerOf(bg);
        if (owner != null) ConfigManager.registerView(owner);

        Object rectObj = Reflect.call(bg, "getBackgroundRect");
        if (!(rectObj instanceof Rect)) return false;
        RectF bounds = new RectF((Rect) rectObj);
        if (bounds.width() <= 0 || bounds.height() <= 0) return false;

        float density = ctx.getResources().getDisplayMetrics().density;
        float radius = Reflect.getFloat(bg, "mRadius", 0f)
                * Reflect.getFloat(bg, "mScale", 1f);
        if (radius <= 0f) radius = 16f * density;
        Bitmap image = style.mode == Style.MODE_IMAGE ? ConfigManager.getBitmap(style.image, style.ninePatch) : null;
        StyleRenderer.draw(canvas, bounds, style, radius, density, image, 1f);
        return true;
    }

    /** Static big-folder path: BigFolderBackground inherits OplusPreviewBackground.drawBackground(Canvas). */
    private static boolean handleBigFlat(Object bg, Canvas canvas) {
        Context ctx = contextOf(bg);
        if (ctx == null) return false;
        ConfigManager.init(ctx);
        ConfigManager.report(ctx, "big_flat");
        if (useBackgroundView(bg)) return false;

        View owner = ownerOf(bg);
        int kind = detectBig(bg, owner, ctx);
        Style style = ConfigManager.get().get(kind);
        if (style.mode == Style.MODE_SYSTEM) return false;
        if (owner != null) ConfigManager.registerView(owner);

        Object rectObj = Reflect.call(bg, "getBackgroundRect");
        if (!(rectObj instanceof Rect)) return false;
        RectF bounds = new RectF((Rect) rectObj);
        if (bounds.width() <= 0f || bounds.height() <= 0f) return false;

        float density = ctx.getResources().getDisplayMetrics().density;
        float radius = -1f;
        Object drawable = Reflect.get(bg, "mBgDrawable");
        if (drawable instanceof GradientDrawable) {
            float nativeRadius = ((GradientDrawable) drawable).getCornerRadius();
            if (nativeRadius > 0f) radius = nativeRadius;
        }
        if (radius <= 0f) radius = 18f * density;
        Bitmap image = style.mode == Style.MODE_IMAGE ? ConfigManager.getBitmap(style.image, style.ninePatch) : null;
        StyleRenderer.draw(canvas, bounds, style, radius, density, image, 1f);
        return true;
    }

    private static boolean handleBig(Object bg, Canvas canvas, Object bgParams) {
        Context ctx = contextOf(bg);
        if (ctx == null) return false;
        ConfigManager.init(ctx);
        ConfigManager.report(ctx, "big_anim");
        View owner = ownerOf(bg);
        int kind = detectBig(bg, owner, ctx);
        Style style = ConfigManager.get().get(kind);
        if (style.mode == Style.MODE_SYSTEM) return false;
        if (owner != null) ConfigManager.registerView(owner);

        RectF bounds = new RectF();
        float radius;
        float x = number(Reflect.call(bgParams, "getX"), Float.NaN);
        float y = number(Reflect.call(bgParams, "getY"), Float.NaN);
        float sx = number(Reflect.call(bgParams, "getSizeX"), Float.NaN);
        float sy = number(Reflect.call(bgParams, "getSizeY"), Float.NaN);
        if (Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(sx) && Float.isFinite(sy)
                && sx > 0f && sy > 0f) {
            bounds.set(x, y, x + sx, y + sy);
            radius = number(Reflect.call(bgParams, "getRadius"), -1f);
        } else {
            Object rectObj = Reflect.call(bg, "getBackgroundRect");
            if (!(rectObj instanceof Rect)) return false;
            bounds.set((Rect) rectObj);
            radius = Reflect.getFloat(bg, "mRadius", -1f);
        }
        if (bounds.width() <= 0f || bounds.height() <= 0f) return false;

        float density = ctx.getResources().getDisplayMetrics().density;
        if (radius < 0f) radius = 18f * density;
        Bitmap image = style.mode == Style.MODE_IMAGE ? ConfigManager.getBitmap(style.image, style.ninePatch) : null;
        StyleRenderer.draw(canvas, bounds, style, radius, density, image, 1f);
        return true;
    }

    /**
     * Newer ColorOS launchers render the closed folder background with a FolderRoundImageView
     * (OplusPreviewBackground.mBgView). This is called before its onDraw: a configured custom
     * background replaces the system one, so the system background is never layered underneath.
     */
    private static boolean drawOnBackgroundView(View bgView, Canvas canvas) {
        if (bgView.getWidth() <= 0 || bgView.getHeight() <= 0) return false;
        View owner = findOwner(bgView);
        if (owner == null) return false;
        Context ctx = bgView.getContext();
        if (ctx == null) return false;
        ConfigManager.init(ctx);
        boolean big = isBigFolderIcon(owner);
        Object background = Reflect.get(owner, "mBackground");
        Style style;
        if (big) {
            int kind = detectBig(background == null ? owner : background, owner, ctx);
            style = ConfigManager.get().get(kind);
        } else {
            style = ConfigManager.get().get(Config.CAT_SMALL);
        }
        if (style.mode == Style.MODE_SYSTEM) return false;
        ConfigManager.registerView(owner);
        ConfigManager.registerView(bgView);
        ConfigManager.report(ctx, big ? "bgview_big" : "bgview_small");

        float density = ctx.getResources().getDisplayMetrics().density;
        float radius = Reflect.getFloat(bgView, "mRadius", -1f);
        if (background != null) {
            float bgRadius = Reflect.getFloat(background, "mRadius", -1f);
            float scale = Reflect.getFloat(background, "mScale", 1f);
            if (bgRadius > 0f) radius = bgRadius * scale;
        }
        if (radius <= 0f) radius = (big ? 18f : 16f) * density;
        Bitmap image = style.mode == Style.MODE_IMAGE ? ConfigManager.getBitmap(style.image, style.ninePatch) : null;
        StyleRenderer.draw(canvas, new RectF(0, 0, bgView.getWidth(), bgView.getHeight()),
                style, radius, density, image, 1f);
        return true;
    }

    /**
     * Newer launchers draw via mBgView; in that case the old drawBackground hook must not draw a
     * second background. Return false when no usable background view is available so the old path
     * remains a fallback.
     */
    private static boolean useBackgroundView(Object bg) {
        if (!sBgViewDrawHooked) return false;
        Object bgViewObj = Reflect.get(bg, "mBgView");
        if (!(bgViewObj instanceof View)) return false;
        View bgView = (View) bgViewObj;
        View owner = ownerOf(bg);
        if (owner != null) {
            rememberBgView(bgView, owner);
            return true;
        }
        return findOwner(bgView) != null;
    }

    /**
     * ColorOS 16.4.5's animated folder path draws the background directly from
     * OplusPreviewBackground.drawBackground(Canvas, ConvertBgParams, ItemInfo). Replace it
     * with the custom background as well so the system background does not flash back in.
     */
    private static boolean drawConvertBackground(Object bg, Canvas canvas, Object bgParams) {
        Context ctx = contextOf(bg);
        if (ctx == null || canvas == null || bgParams == null) return false;
        ConfigManager.init(ctx);
        View owner = ownerOf(bg);
        if (owner == null) return false;
        boolean big = isBigFolderIcon(owner);
        Object background = Reflect.get(owner, "mBackground");
        Style style;
        if (big) {
            int kind = detectBig(background == null ? owner : background, owner, ctx);
            style = ConfigManager.get().get(kind);
        } else {
            style = ConfigManager.get().get(Config.CAT_SMALL);
        }
        if (style.mode == Style.MODE_SYSTEM) return false;
        ConfigManager.registerView(owner);
        ConfigManager.report(ctx, big ? "bgconvert_big" : "bgconvert_small");

        RectF bounds = new RectF();
        float sx = number(Reflect.call(bgParams, "getSizeX"), Float.NaN);
        float sy = number(Reflect.call(bgParams, "getSizeY"), Float.NaN);
        float x = number(Reflect.call(bgParams, "getX"), Float.NaN);
        float y = number(Reflect.call(bgParams, "getY"), Float.NaN);
        float radius = number(Reflect.call(bgParams, "getRadius"), -1f);
        if (Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(sx) && Float.isFinite(sy)
                && sx > 0f && sy > 0f) {
            bounds.set(x, y, x + sx, y + sy);
        } else {
            Object rectObj = Reflect.call(bg, "getBackgroundRect");
            if (!(rectObj instanceof Rect)) return false;
            bounds.set((Rect) rectObj);
            radius = Reflect.getFloat(bg, "mRadius", -1f);
        }
        if (bounds.width() <= 0f || bounds.height() <= 0f) return false;
        float density = ctx.getResources().getDisplayMetrics().density;
        if (radius <= 0f) radius = Reflect.getFloat(bg, "mRadius", -1f);
        if (radius <= 0f) radius = (big ? 18f : 16f) * density;
        Bitmap image = style.mode == Style.MODE_IMAGE
                ? ConfigManager.getBitmap(style.image, style.ninePatch) : null;
        StyleRenderer.draw(canvas, bounds, style, radius, density, image, 1f);
        return true;
    }

    private static void rememberBgView(Object bg) {
        if (bg == null) return;
        Object bgView = Reflect.get(bg, "mBgView");
        View owner = ownerOf(bg);
        if (bgView instanceof View && owner != null) {
            rememberBgView((View) bgView, owner);
        }
    }

    private static void rememberBgView(View bgView, View owner) {
        if (bgView == null || owner == null) return;
        synchronized (BG_OWNERS) {
            BG_OWNERS.put(bgView, new WeakReference<>(owner));
        }
    }

    private static View findOwner(View bgView) {
        synchronized (BG_OWNERS) {
            WeakReference<View> ref = BG_OWNERS.get(bgView);
            if (ref != null) {
                View owner = ref.get();
                if (owner != null) return owner;
            }
        }
        ViewParent parent = bgView.getParent();
        while (parent instanceof View) {
            View parentView = (View) parent;
            if (isFolderOwner(parentView)) {
                return parentView;
            }
            parent = parentView.getParent();
        }
        return null;
    }

    private static boolean isBigFolderIcon(View owner) {
        int span = folderSpan(owner);
        Boolean declared = callBoolean(owner, "isBigFolderIcon");
        if (declared != null && declared) return true;
        if (span > 1) return true;
        if (span == 1) return false;
        if (declared != null) return declared;
        if (sBigFolderIconClass != null && sBigFolderIconClass.isInstance(owner)) return true;
        if (sFlexibleFolderIconClass != null && sFlexibleFolderIconClass.isInstance(owner)) {
            Object info = folderInfoOf(owner);
            if (info != null) return Reflect.getInt(info, "spanX", 1) > 1
                    || Reflect.getInt(info, "spanY", 1) > 1;
        }
        String name = owner.getClass().getName();
        return name.contains("BigFolderIcon") || name.contains("LargeFolderIcon");
    }

    private static boolean isFolderOwner(View view) {
        if (sFolderIconClass != null && sFolderIconClass.isInstance(view)) return true;
        if (folderSpan(view) > 0) return true;
        String name = view.getClass().getName();
        return name.contains("FolderIcon");
    }

    /** FolderInfo.spanX is the most reliable small/large signal across launcher versions. */
    private static int folderSpan(View owner) {
        if (owner == null) return -1;
        int span = -1;
        Object info = folderInfoOf(owner);
        if (info != null) {
            int sx = Reflect.getInt(info, "spanX", -1);
            int sy = Reflect.getInt(info, "spanY", -1);
            span = Math.max(sx, sy);
        }
        return span;
    }

    /** FolderInfo is both the view tag and the mInfo field across ColorOS launcher versions. */
    private static Object folderInfoOf(View owner) {
        if (owner == null) return null;
        Object info = null;
        try {
            info = owner.getTag();
        } catch (Throwable ignored) {
        }
        if (info == null || Reflect.field(info.getClass(), "spanX") == null) {
            info = Reflect.get(owner, "mInfo");
        }
        if (info == null) {
            info = Reflect.call(owner, "getInfo");
        }
        return info;
    }

    private static Boolean callBoolean(Object target, String name) {
        Object result = Reflect.call(target, name);
        if (result instanceof Boolean) return (Boolean) result;
        return null;
    }

    private static int callInt(Object target, String name, int fallback) {
        Object result = Reflect.call(target, name);
        return result instanceof Number ? ((Number) result).intValue() : fallback;
    }

    /**
     * ColorOS 16.4.5+ stores the three big-folder layouts as FolderInfo options:
     * 8 = 3x3 / nine-grid, 16 = 2x2 / four-grid, 32 = highlight first app.
     */
    private static int detectBigFromInfo(View owner) {
        Object info = folderInfoOf(owner);
        if (info == null) return -1;
        int sx = Reflect.getInt(info, "spanX", -1);
        int sy = Reflect.getInt(info, "spanY", -1);
        if (sx <= 0 || sy <= 0) return -1;
        if (sx == 2 && sy == 2) {
            Boolean hl = callBoolean(info, "isCurrentDisplayHighLightGrid");
            Boolean four = callBoolean(info, "isCurrentDisplayFourGrid");
            Boolean nine = callBoolean(info, "isCurrentDisplayNineGrid");
            if (Boolean.TRUE.equals(hl)) return Config.CAT_BIG_HIGHLIGHT;
            if (Boolean.TRUE.equals(four)) return Config.CAT_BIG_FOUR;
            if (Boolean.TRUE.equals(nine)) return Config.CAT_BIG_NINE;
            int options = Reflect.getInt(info, "options", 0);
            if ((options & 32) != 0) return Config.CAT_BIG_HIGHLIGHT;
            if ((options & 16) != 0) return Config.CAT_BIG_FOUR;
            if ((options & 8) != 0) return Config.CAT_BIG_NINE;
            // No option bit yet: let the preview-grid heuristic decide.
            return -1;
        }
        if (sx > 1 || sy > 1) {
            int column = callInt(info, "getPreviewColumn", -1);
            int row = callInt(info, "getPreviewRow", -1);
            if (column == 3 && row == 1) return Config.CAT_BIG_3X1;
            if (column == 1 && row == 3) return Config.CAT_BIG_1X3;
            // Some launcher versions expose only the raw cell span.
            if (sx == 2 && sy == 1) return Config.CAT_BIG_3X1;
            if (sx == 1 && sy == 2) return Config.CAT_BIG_1X3;
            if (sx == 3 && sy == 1) return Config.CAT_BIG_3X1;
            if (sx == 1 && sy == 3) return Config.CAT_BIG_1X3;
            return Config.CAT_BIG_DEFAULT;
        }
        return -1;
    }

    /**
     * A big folder has three visual layouts. We classify the current one from the preview grid:
     * a large first icon means "highlight first app", a 2x2 grid means "4-grid", otherwise 3x3.
     * This avoids depending on fields that may be renamed by the launcher.
     */
    private static int detectBig(Object bg, View owner, Context ctx) {
        if (owner == null) return Config.CAT_BIG_DEFAULT;
        // FolderInfo.options is authoritative and cheap; do not cache it so a style change
        // in the launcher's long-press menu is reflected immediately.
        int exact = detectBigFromInfo(owner);
        if (exact != -1) return exact;
        long now = SystemClock.uptimeMillis();
        synchronized (DETECT) {
            Detect d = DETECT.get(owner);
            if (d != null && now - d.at < 600L) return d.kind;
        }
        int kind = computeBigKind(bg, owner);
        synchronized (DETECT) {
            Detect d = new Detect();
            d.kind = kind;
            d.at = now;
            DETECT.put(owner, d);
        }
        return kind;
    }

    private static int computeBigKind(Object bg, View owner) {
        Object verifier = Reflect.call(owner, "getPreviewVerifier");
        if (verifier == null) verifier = Reflect.get(owner, "mPreviewVerifier");
        int cx = Reflect.getInt(verifier, "mCountX", -1);
        int cy = Reflect.getInt(verifier, "mCountY", -1);

        Object manager = Reflect.call(owner, "getPreviewItemManager");
        if (manager == null) manager = Reflect.get(owner, "mPreviewItemManager");

        // Newer launchers may keep the same 2x2 layout for "highlight first app" and only
        // enlarge the first item's scale. Check the drawing params before the cell grid.
        Object pageParams = Reflect.call(manager, "getCurrentPageParams");
        if (pageParams instanceof List) {
            List<?> params = (List<?>) pageParams;
            if (params.size() >= 2) {
                float s0 = Reflect.getFloat(params.get(0), "scale", 0f);
                float s1 = Reflect.getFloat(params.get(1), "scale", 0f);
                if (s0 > 0f && s1 > 0f && s0 > s1 * 1.3f) {
                    return Config.CAT_BIG_HIGHLIGHT;
                }
            }
        }

        Object rectsObj = Reflect.call(manager, "getMItemRectArray");
        if (rectsObj == null) rectsObj = Reflect.get(manager, "mItemRectArray");

        int previewWidth = Reflect.getInt(bg, "mPreviewSizeX", 0);
        if (rectsObj instanceof SparseArray) {
            SparseArray<?> rects = (SparseArray<?>) rectsObj;
            int n = rects.size();
            if (n >= 2) {
                Object a = rects.valueAt(0);
                Object b = rects.valueAt(1);
                if (a instanceof RectF && b instanceof RectF) {
                    RectF r0 = (RectF) a;
                    RectF r1 = (RectF) b;
                    float area0 = r0.width() * r0.height();
                    float area1 = r1.width() * r1.height();
                    if (area0 > area1 * 1.6f) return Config.CAT_BIG_HIGHLIGHT;
                    float ratio = previewWidth > 0 ? r0.width() / previewWidth : 0f;
                    if (ratio > 0.36f) return Config.CAT_BIG_FOUR;
                    if (n >= 8) return Config.CAT_BIG_NINE;
                }
            }
        }
        if (cx == 3 && cy == 3) return Config.CAT_BIG_NINE;
        if (cx == 2 && cy == 2) return Config.CAT_BIG_FOUR;
        if (cx > 0 && cy > 0) {
            int cells = cx * cy;
            if (cells >= 8) return Config.CAT_BIG_NINE;
            if (cells <= 4) return Config.CAT_BIG_FOUR;
        }
        return Config.CAT_BIG_DEFAULT;
    }

    private static View ownerOf(Object bg) {
        Object v = Reflect.get(bg, "mInvalidateDelegate");
        return v instanceof View ? (View) v : null;
    }

    private static Context contextOf(Object bg) {
        Object c = Reflect.get(bg, "mContext");
        if (c instanceof Context) return (Context) c;
        View v = ownerOf(bg);
        return v == null ? null : v.getContext();
    }

    private static float number(Object o, float fallback) {
        return o instanceof Number ? ((Number) o).floatValue() : fallback;
    }
}
