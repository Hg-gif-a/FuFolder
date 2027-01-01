package com.dsh.folderstyle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import java.util.Map;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/** Hooks ColorOS application cards (LauncherCardView / USCardContainerView). */
public final class CardHooks {
    private static final String US_CONTAINER = "com.android.launcher3.card.uscard.USCardContainerView";
    private static boolean sReported;
    private static final Map<View, Long> LAST_SCAN = new WeakHashMap<>();

    private CardHooks() {
    }

    public static void install(XC_LoadPackage.LoadPackageParam lp) {
        ClassLoader cl = lp.classLoader;
        Class<?> card = XposedHelpers.findClassIfExists(
                "com.android.launcher3.card.LauncherCardView", cl);
        if (card != null) {
            try {
                XposedHelpers.findAndHookMethod(card, "dispatchDraw", Canvas.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        try {
                            if (param.thisObject == null) return;
                            if (US_CONTAINER.equals(param.thisObject.getClass().getName())) return;
                            drawUnderlay((View) param.thisObject, (Canvas) param.args[0]);
                        } catch (Throwable t) {
                            report(t);
                        }
                    }
                });
                XposedBridge.log("FolderStyle: app card underlay hook installed");
            } catch (Throwable t) {
                XposedBridge.log("FolderStyle: app card underlay install failed: " + t);
            }
        } else {
            XposedBridge.log("FolderStyle: LauncherCardView not found");
        }

        Class<?> container = XposedHelpers.findClassIfExists(US_CONTAINER, cl);
        if (container != null) {
            try {
                XposedHelpers.findAndHookMethod(container, "drawBackgroundIfNecessary", Canvas.class,
                        new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) {
                                try {
                                    if (drawContainer(param.thisObject, (Canvas) param.args[0])) {
                                        param.setResult(null);
                                    }
                                } catch (Throwable t) {
                                    report(t);
                                }
                            }
                        });
                XposedBridge.log("FolderStyle: US card container hook installed");
            } catch (Throwable t) {
                XposedBridge.log("FolderStyle: US card container install failed: " + t);
            }
        }

        Class<?> widgetHost = XposedHelpers.findClassIfExists(
                "com.android.launcher3.widget.LauncherAppWidgetHostView", cl);
        if (widgetHost != null) {
            try {
                XposedHelpers.findAndHookMethod(widgetHost, "onAttachedToWindow", new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            View v = (View) param.thisObject;
                            Context ctx = v.getContext();
                            ConfigManager.init(ctx);
                            ConfigManager.report(ctx, "widget");
                            if (!(v.getBackground() instanceof StyleDrawable)) {
                                Drawable original = v.getBackground();
                                v.setBackground(new StyleDrawable(ctx, original, Config.CAT_WIDGET));
                                ConfigManager.registerView(v);
                            }
                        } catch (Throwable t) {
                            report(t);
                        }
                    }
                });
                XposedBridge.log("FolderStyle: widget host hook installed");
            } catch (Throwable t) {
                XposedBridge.log("FolderStyle: widget host install failed: " + t);
            }
        }
    }

    private static void drawUnderlay(View view, Canvas canvas) {
        Context ctx = view.getContext();
        if (ctx == null) return;
        ConfigManager.init(ctx);
        ConfigManager.report(ctx, "card");
        Style style = ConfigManager.get().get(Config.CAT_CARD);
        if (style.mode == Style.MODE_SYSTEM) return;
        if (view.getWidth() <= 0 || view.getHeight() <= 0) return;
        ConfigManager.registerView(view);
        scanCard(view);
        float density = ctx.getResources().getDisplayMetrics().density;
        float radius = Reflect.getInt(view, "mRadius", -1);
        if (radius <= 0) radius = 18f * density;
        Bitmap image = style.mode == Style.MODE_IMAGE ? ConfigManager.getBitmap(style.image, style.ninePatch) : null;
        StyleRenderer.draw(canvas, new RectF(0, 0, view.getWidth(), view.getHeight()),
                style, radius, density, image, 1f);
    }

    /**
     * App cards often draw their real background on a large child view (usually the card content
     * root). Replace only large solid/gradient/round-rect backgrounds; small icons and images are
     * untouched. A wrapper delegates to the original drawable when the style is set to system.
     */
    private static void scanCard(View root) {
        long now = SystemClock.uptimeMillis();
        synchronized (LAST_SCAN) {
            Long last = LAST_SCAN.get(root);
            if (last != null && now - last < 1200L) return;
            LAST_SCAN.put(root, now);
        }
        int rootArea = root.getWidth() * root.getHeight();
        if (rootArea <= 0) return;
        scanChildren(root, root, rootArea, 0);
    }

    private static void scanChildren(View view, View root, int rootArea, int depth) {
        if (depth > 24) return;
        if (view != root) {
            int area = view.getWidth() * view.getHeight();
            if (area < rootArea / 4) return;
            Drawable bg = view.getBackground();
            if (bg != null && !(bg instanceof StyleDrawable) && eligible(bg)) {
                try {
                    view.setBackground(new StyleDrawable(view.getContext(), bg, Config.CAT_CARD));
                } catch (Throwable ignored) {
                }
            }
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                scanChildren(group.getChildAt(i), root, rootArea, depth + 1);
            }
        }
    }

    private static boolean eligible(Drawable d) {
        if (d instanceof StyleDrawable) return false;
        if (d instanceof ColorDrawable || d instanceof GradientDrawable || d instanceof ShapeDrawable) {
            return true;
        }
        String name = d.getClass().getName();
        if (name.contains("Ripple") || name.contains("Bitmap") || name.contains("NinePatch")
                || name.contains("StateList") || name.contains("Layer") || name.contains("Inset")
                || name.contains("Scale") || name.contains("Animation")) {
            return false;
        }
        return name.contains("RoundRect") || name.contains("Shape")
                || name.contains("MaterialShape") || name.contains("Background");
    }

    private static boolean drawContainer(Object view, Canvas canvas) {
        if (!(view instanceof View)) return false;
        View v = (View) view;
        Context ctx = v.getContext();
        if (ctx == null) return false;
        ConfigManager.init(ctx);
        ConfigManager.report(ctx, "card_container");
        Style style = ConfigManager.get().get(Config.CAT_CARD);
        if (style.mode == Style.MODE_SYSTEM) return false;
        if (!Reflect.getBoolean(view, "mIsNeedDrawBg", true)) return false;
        ConfigManager.registerView(v);

        Rect rect = null;
        Object startObj = Reflect.get(view, "mBgDrawRectOnAnimStart");
        Object endObj = Reflect.get(view, "mBgDrawRectOnAnimEnd");
        if (endObj instanceof Rect) {
            Rect end = (Rect) endObj;
            float fraction = Reflect.getFloat(view, "mScaleFractionDuringRecovery", 1f);
            if (startObj instanceof Rect && fraction != 1f) {
                Object evaluator = Reflect.get(view, "mEvaluator");
                Object eval = Reflect.call(evaluator, "evaluate", fraction, startObj, end);
                if (eval instanceof Rect) rect = (Rect) eval;
            }
            if (rect == null) rect = new Rect(end);
        }
        if (rect == null || rect.width() <= 0 || rect.height() <= 0) return false;

        float density = ctx.getResources().getDisplayMetrics().density;
        float radius = Reflect.getFloat(view, "mBgRadius", 18f * density);
        Bitmap image = style.mode == Style.MODE_IMAGE ? ConfigManager.getBitmap(style.image, style.ninePatch) : null;
        StyleRenderer.draw(canvas, new RectF(rect), style, radius, density, image, 1f);
        return true;
    }

    private static void report(Throwable t) {
        if (sReported) return;
        sReported = true;
        XposedBridge.log("FolderStyle: card hook failed: " + t);
    }
}
