package com.dsh.folderstyle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** In-app preview of the selected style on a mock wallpaper and mock folder/card. */
public final class PreviewView extends View {
    private Style style = new Style();
    private Bitmap bitmap;
    private String imageName = "";
    private boolean ninePatchLoaded;
    private int category = Config.CAT_SMALL;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public PreviewView(Context context) {
        super(context);
    }

    public PreviewView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setPreview(Style s, int cat) {
        style = s == null ? new Style() : s.copy();
        category = cat;
        if (style.mode == Style.MODE_IMAGE && style.image != null && !style.image.isEmpty()) {
            if (!style.image.equals(imageName) || style.ninePatch != ninePatchLoaded) {
                imageName = style.image;
                ninePatchLoaded = style.ninePatch;
                bitmap = ImageStore.loadBitmap(getContext(), imageName, ninePatchLoaded);
            }
        } else {
            imageName = "";
            ninePatchLoaded = false;
            bitmap = null;
        }
        invalidate();
    }

    public void onImageChanged() {
        imageName = "";
        ninePatchLoaded = false;
        bitmap = null;
        if (style != null && style.image != null && !style.image.isEmpty()) {
            imageName = style.image;
            ninePatchLoaded = style.ninePatch;
            bitmap = ImageStore.loadBitmap(getContext(), imageName, ninePatchLoaded);
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = (int) (150 * getResources().getDisplayMetrics().density);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float d = getResources().getDisplayMetrics().density;
        float w = getWidth();
        float h = getHeight();
        paint.setShader(new LinearGradient(0, 0, w, h,
                Color.parseColor("#FFD9ECFF"), Color.parseColor("#FFFFD9E6"),
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        float cw;
        float ch;
        float defaultRadius;
        if (category == Config.CAT_SMALL) {
            cw = 74 * d;
            ch = 74 * d;
            defaultRadius = 19 * d;
        } else if (category == Config.CAT_CARD) {
            cw = 190 * d;
            ch = 84 * d;
            defaultRadius = 18 * d;
        } else if (category == Config.CAT_BIG_3X1) {
            cw = 170 * d;
            ch = 58 * d;
            defaultRadius = 18 * d;
        } else if (category == Config.CAT_BIG_1X3) {
            cw = 58 * d;
            ch = 170 * d;
            defaultRadius = 18 * d;
        } else if (category == Config.CAT_DOCK) {
            cw = 260 * d;
            ch = 64 * d;
            defaultRadius = 20 * d;
        } else {
            cw = 130 * d;
            ch = 130 * d;
            defaultRadius = 26 * d;
        }
        float left = (w - cw) / 2f;
        float top = (h - ch) / 2f;
        RectF rect = new RectF(left, top, left + cw, top + ch);

        if (style.mode == Style.MODE_SYSTEM) {
            paint.setColor(0x30FFFFFF);
            canvas.drawRoundRect(rect, defaultRadius, defaultRadius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1f * d);
            paint.setColor(0x66FFFFFF);
            canvas.drawRoundRect(rect, defaultRadius, defaultRadius, paint);
            paint.setStyle(Paint.Style.FILL);
        } else {
            StyleRenderer.draw(canvas, rect, style, defaultRadius, d, bitmap, 1f);
        }

        // Sample label, so the preview reads as a launcher folder/card.
        paint.setColor(0xCCFFFFFF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(12 * d);
        String label = category == Config.CAT_CARD ? "应用卡片"
                : category == Config.CAT_DOCK ? "底部 Dock 栏"
                : category == Config.CAT_SMALL ? "小文件夹" : "大文件夹";
        canvas.drawText(label, w / 2f, Math.min(h - 8 * d, rect.bottom + 18 * d), paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }
}
