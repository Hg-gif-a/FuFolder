package com.dsh.folderstyle;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.ArrayList;
import java.util.List;

/** Draws a Style into any bounds. Shared by the Xposed hooks and the in-app preview. */
public final class StyleRenderer {
    private StyleRenderer() {
    }

    public static void draw(Canvas canvas, RectF bounds, Style style, float defaultRadiusPx,
                            float density, Bitmap image, float alphaScale) {
        if (canvas == null || bounds == null || style == null) return;
        if (style.mode == Style.MODE_SYSTEM) return;
        if (alphaScale <= 0f) return;
        if (density <= 0f) density = 1f;

        RectF b = new RectF(bounds);
        float inset = style.insetDp * density;
        if (inset > 0f) b.inset(inset, inset);
        if (b.width() <= 0f || b.height() <= 0f) return;

        float radius = style.cornerDp >= 0
                ? style.cornerDp * density
                : defaultRadiusPx;
        if (!Float.isFinite(radius) || radius < 0f) radius = 0f;
        float limit = Math.min(b.width(), b.height()) / 2f;
        if (radius > limit) radius = limit;

        float alpha = style.opacity / 100f * alphaScale;
        if (alpha < 0f) alpha = 0f;
        if (alpha > 1f) alpha = 1f;

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setFilterBitmap(true);
        paint.setDither(true);
        boolean hasFill = false;

        boolean ninePatchDrawn = false;
        if (style.mode == Style.MODE_IMAGE && style.ninePatch && image != null) {
            NinePatchRegistry.Data ninePatch = NinePatchRegistry.get(image);
            if (ninePatch != null) {
                ninePatchDrawn = drawNinePatch(canvas, b, image, ninePatch, alpha,
                        style, radius, density);
            }
        }

        if (ninePatchDrawn) {
            // The nine-patch draw has already filled the background.
        } else if (style.mode == Style.MODE_COLOR) {
            int c = withAlpha(style.color, alpha);
            if (((c >>> 24) & 0xFF) > 0) {
                paint.setColor(c);
                hasFill = true;
            }
        } else if (style.mode == Style.MODE_GRADIENT) {
            int c1 = withAlpha(style.color, alpha);
            int c2 = withAlpha(style.color2, alpha);
            if (((c1 >>> 24) & 0xFF) > 0 || ((c2 >>> 24) & 0xFF) > 0) {
                float rad = (float) Math.toRadians(style.angle);
                float cx = b.centerX();
                float cy = b.centerY();
                float half = (float) Math.hypot(b.width(), b.height()) / 2f;
                float dx = (float) Math.cos(rad) * half;
                float dy = (float) Math.sin(rad) * half;
                paint.setShader(new LinearGradient(cx - dx, cy - dy, cx + dx, cy + dy,
                        c1, c2, Shader.TileMode.CLAMP));
                hasFill = true;
            }
        } else if (style.mode == Style.MODE_IMAGE) {
            if (image != null && !image.isRecycled() && image.getWidth() > 0 && image.getHeight() > 0) {
                BitmapShader shader = new BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                Matrix m = new Matrix();
                float iw = image.getWidth();
                float ih = image.getHeight();
                float bw = b.width();
                float bh = b.height();
                float sx;
                float sy;
                float dx;
                float dy;
                if (style.imageScale == Style.IMAGE_STRETCH) {
                    sx = bw / iw;
                    sy = bh / ih;
                    dx = 0f;
                    dy = 0f;
                } else {
                    float scale = style.imageScale == Style.IMAGE_FIT
                            ? Math.min(bw / iw, bh / ih)
                            : Math.max(bw / iw, bh / ih);
                    sx = scale;
                    sy = scale;
                    dx = (bw - iw * scale) / 2f;
                    dy = (bh - ih * scale) / 2f;
                }
                m.setScale(sx, sy);
                m.postTranslate(b.left + dx, b.top + dy);
                shader.setLocalMatrix(m);
                paint.setShader(shader);
                paint.setAlpha(Math.round(alpha * 255f));
                hasFill = true;
            } else {
                // Missing image: fall back to the saved color.
                int c = withAlpha(style.color, alpha);
                if (((c >>> 24) & 0xFF) > 0) {
                    paint.setColor(c);
                    hasFill = true;
                }
            }
        }

        if (hasFill) {
            canvas.drawRoundRect(b, radius, radius, paint);
        }

        int sw = style.strokeWidthDp;
        if (sw > 0 && ((style.strokeColor >>> 24) & 0xFF) > 0) {
            Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(sw * density);
            stroke.setColor(withAlpha(style.strokeColor, alpha));
            float insetStroke = sw * density / 2f;
            RectF sb = new RectF(b);
            sb.inset(insetStroke, insetStroke);
            float sr = Math.max(0f, radius - insetStroke);
            if (sb.width() > 0f && sb.height() > 0f) {
                canvas.drawRoundRect(sb, sr, sr, stroke);
            }
        }
    }

    private static final class Segment {
        final int start;
        final int end;
        final boolean stretch;

        Segment(int start, int end, boolean stretch) {
            this.start = start;
            this.end = end;
            this.stretch = stretch;
        }

        int srcLength() {
            return end - start;
        }
    }

    private static boolean drawNinePatch(Canvas canvas, RectF bounds, Bitmap bitmap,
                                         NinePatchRegistry.Data data, float alpha,
                                         Style style, float radius, float density) {
        int offset = data.offset;
        int contentW = bitmap.getWidth() - offset * 2;
        int contentH = bitmap.getHeight() - offset * 2;
        List<Segment> xs = buildSegments(contentW, data.xDivs);
        List<Segment> ys = buildSegments(contentH, data.yDivs);
        if (xs == null || ys == null) return false;
        float[] widths = distribute(xs, bounds.width());
        float[] heights = distribute(ys, bounds.height());
        if (widths == null || heights == null) return false;

        int save = -1;
        if (style.cornerDp >= 0) {
            save = canvas.save();
            Path path = new Path();
            path.addRoundRect(bounds, radius, radius, Path.Direction.CW);
            canvas.clipPath(path);
        }

        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setFilterBitmap(true);
        paint.setDither(true);
        paint.setAlpha(Math.round(alpha * 255f));

        float top = bounds.top;
        for (int yi = 0; yi < ys.size(); yi++) {
            Segment y = ys.get(yi);
            float height = heights[yi];
            if (height <= 0f) {
                top += height;
                continue;
            }
            float left = bounds.left;
            for (int xi = 0; xi < xs.size(); xi++) {
                Segment x = xs.get(xi);
                float width = widths[xi];
                if (width > 0f) {
                    Rect src = new Rect(offset + x.start, offset + y.start,
                            offset + x.end, offset + y.end);
                    RectF dst = new RectF(left, top, left + width, top + height);
                    canvas.drawBitmap(bitmap, src, dst, paint);
                }
                left += width;
            }
            top += height;
        }

        if (save >= 0) canvas.restoreToCount(save);
        return true;
    }

    /** Builds fixed/stretchable segments from Android's pairs of xDivs/yDivs. */
    private static List<Segment> buildSegments(int total, int[] divs) {
        if (total <= 0 || divs == null || divs.length < 2) return null;
        ArrayList<Segment> out = new ArrayList<>();
        int pos = 0;
        for (int i = 0; i + 1 < divs.length; i += 2) {
            int start = Math.max(0, Math.min(total, divs[i]));
            int end = Math.max(0, Math.min(total, divs[i + 1]));
            if (end < start) {
                int tmp = start;
                start = end;
                end = tmp;
            }
            if (start > pos) out.add(new Segment(pos, start, false));
            if (end > start) out.add(new Segment(start, end, true));
            pos = Math.max(pos, end);
        }
        if (pos < total) out.add(new Segment(pos, total, false));
        boolean hasStretch = false;
        for (Segment s : out) {
            if (s.stretch && s.srcLength() > 0) {
                hasStretch = true;
                break;
            }
        }
        return hasStretch ? out : null;
    }

    private static float[] distribute(List<Segment> segments, float target) {
        float fixed = 0f;
        float stretchTotal = 0f;
        for (Segment s : segments) {
            if (s.stretch) stretchTotal += s.srcLength();
            else fixed += s.srcLength();
        }
        if (stretchTotal <= 0f || target < fixed) return null;
        float extra = target - fixed;
        float[] lengths = new float[segments.size()];
        int lastStretch = -1;
        float assigned = 0f;
        for (int i = 0; i < segments.size(); i++) {
            Segment s = segments.get(i);
            if (s.stretch) {
                lengths[i] = extra * s.srcLength() / stretchTotal;
                lastStretch = i;
                assigned += lengths[i];
            } else {
                lengths[i] = s.srcLength();
            }
        }
        if (lastStretch >= 0) {
            lengths[lastStretch] += extra - assigned;
        }
        return lengths;
    }

    public static int withAlpha(int color, float factor) {
        if (factor < 0f) factor = 0f;
        if (factor > 1f) factor = 1f;
        int a = (int) Math.round(((color >>> 24) & 0xFF) * factor);
        return (a << 24) | (color & 0x00FFFFFF);
    }
}
