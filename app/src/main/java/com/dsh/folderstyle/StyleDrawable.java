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
 * Drawable used on large app-card content views. When the user switches back to "system" it
 * delegates to the original drawable, so no restart or manual restore is needed.
 */
public final class StyleDrawable extends Drawable {
    private final Drawable original;
    private final float density;
    private final int category;

    public StyleDrawable(Context context, Drawable original, int category) {
        this.original = original;
        this.density = context.getResources().getDisplayMetrics().density;
        this.category = category;
    }

    @Override
    public void draw(Canvas canvas) {
        Style style = ConfigManager.get().get(category);
        if (style.mode == Style.MODE_SYSTEM) {
            if (original != null) original.draw(canvas);
            return;
        }
        Bitmap image = style.mode == Style.MODE_IMAGE ? ConfigManager.getBitmap(style.image, style.ninePatch) : null;
        StyleRenderer.draw(canvas, new RectF(getBounds()), style, 18f * density,
                density, image, 1f);
    }

    @Override
    public void setBounds(int left, int top, int right, int bottom) {
        super.setBounds(left, top, right, bottom);
        if (original != null) original.setBounds(left, top, right, bottom);
    }

    @Override
    public void setBounds(Rect bounds) {
        super.setBounds(bounds);
        if (original != null) original.setBounds(bounds);
    }

    @Override
    public boolean getPadding(Rect padding) {
        if (original != null) return original.getPadding(padding);
        return super.getPadding(padding);
    }

    @Override
    public int getMinimumWidth() {
        return original != null ? original.getMinimumWidth() : super.getMinimumWidth();
    }

    @Override
    public int getMinimumHeight() {
        return original != null ? original.getMinimumHeight() : super.getMinimumHeight();
    }

    @Override
    public int getIntrinsicWidth() {
        return original != null ? original.getIntrinsicWidth() : super.getIntrinsicWidth();
    }

    @Override
    public int getIntrinsicHeight() {
        return original != null ? original.getIntrinsicHeight() : super.getIntrinsicHeight();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public void setAlpha(int alpha) {
        if (original != null) original.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        if (original != null) original.setColorFilter(colorFilter);
    }
}
