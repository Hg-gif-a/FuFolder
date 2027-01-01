package com.dsh.folderstyle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Background of the bottom dock (OplusHotseat's mShortcutsAndWidgets).
 *
 * The original system drawable is retained and delegated to when the dock category is set to
 * "follow system". In every custom mode only our Style is drawn, so the system dock background
 * is not layered underneath.
 */
public final class DockBackgroundDrawable extends Drawable {
    private final Context context;
    private final Drawable system;
    private final Drawable.Callback systemCallback = new Drawable.Callback() {
        @Override
        public void invalidateDrawable(Drawable who) {
            invalidateSelf();
        }

        @Override
        public void scheduleDrawable(Drawable who, Runnable what, long when) {
            scheduleSelf(what, when);
        }

        @Override
        public void unscheduleDrawable(Drawable who, Runnable what) {
            unscheduleSelf(what);
        }
    };

    private int alpha = 255;
    private ColorFilter colorFilter;

    public DockBackgroundDrawable(Context context, Drawable system) {
        this.context = context;
        this.system = system;
        if (system != null) {
            try {
                system.setCallback(systemCallback);
            } catch (Throwable ignored) {
            }
            try {
                alpha = system.getAlpha();
            } catch (Throwable ignored) {
            }
            try {
                colorFilter = system.getColorFilter();
            } catch (Throwable ignored) {
            }
        }
    }

    public Drawable getSystemDrawable() {
        return system;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        if (canvas == null || bounds == null || bounds.isEmpty() || context == null) return;
        ConfigManager.init(context);
        Config config = ConfigManager.get();
        if (config == null) {
            drawSystem(canvas, bounds);
            return;
        }
        Style style = config.get(Config.CAT_DOCK);
        if (style == null || style.mode == Style.MODE_SYSTEM) {
            drawSystem(canvas, bounds);
            return;
        }
        float density = context.getResources().getDisplayMetrics().density;
        if (density <= 0f) density = 1f;
        Bitmap image = style.mode == Style.MODE_IMAGE
                ? ConfigManager.getBitmap(style.image, style.ninePatch) : null;
        StyleRenderer.draw(canvas, new RectF(bounds), style, 20f * density, density, image,
                alpha / 255f);
    }

    private void drawSystem(Canvas canvas, Rect bounds) {
        if (system == null) return;
        try {
            system.setBounds(bounds);
            system.setAlpha(alpha);
            system.setColorFilter(colorFilter);
            system.setVisible(isVisible(), false);
            system.draw(canvas);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void setAlpha(int alpha) {
        if (alpha < 0) alpha = 0;
        if (alpha > 255) alpha = 255;
        this.alpha = alpha;
        if (system != null) {
            try {
                system.setAlpha(alpha);
            } catch (Throwable ignored) {
            }
        }
        invalidateSelf();
    }

    @Override
    public int getAlpha() {
        return alpha;
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        this.colorFilter = colorFilter;
        if (system != null) {
            try {
                system.setColorFilter(colorFilter);
            } catch (Throwable ignored) {
            }
        }
        invalidateSelf();
    }

    @Override
    public ColorFilter getColorFilter() {
        return colorFilter;
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (system != null) {
            try {
                system.setVisible(visible, restart);
            } catch (Throwable ignored) {
            }
        }
        return changed;
    }

    @Override
    public void setBounds(int left, int top, int right, int bottom) {
        super.setBounds(left, top, right, bottom);
        if (system != null) {
            try {
                system.setBounds(left, top, right, bottom);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void setBounds(Rect bounds) {
        super.setBounds(bounds);
        if (system != null) {
            try {
                system.setBounds(bounds);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public boolean getPadding(Rect padding) {
        if (system != null) {
            try {
                return system.getPadding(padding);
            } catch (Throwable ignored) {
            }
        }
        return super.getPadding(padding);
    }

    @Override
    public void jumpToCurrentState() {
        if (system != null) {
            try {
                system.jumpToCurrentState();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public Drawable mutate() {
        if (system != null) {
            try {
                system.mutate();
            } catch (Throwable ignored) {
            }
        }
        return this;
    }
}
