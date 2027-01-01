package com.dsh.folderstyle;

import android.graphics.Bitmap;
import android.graphics.Color;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Parses nine-patch metadata for user-picked images and keeps it next to the decoded Bitmap.
 *
 * Two forms are supported:
 *  - a source .9.png: the 1px top/left black marker border is parsed and the border is skipped;
 *  - an APK-compiled .9.png: the PNG npTc chunk is parsed (and the bitmap has no marker border).
 */
public final class NinePatchRegistry {
    public static final class Data {
        public final int offset;
        public final int[] xDivs;
        public final int[] yDivs;

        Data(int offset, int[] xDivs, int[] yDivs) {
            this.offset = offset;
            this.xDivs = xDivs;
            this.yDivs = yDivs;
        }
    }

    private static final Map<Bitmap, Data> CACHE = new WeakHashMap<>();
    private static final Object LOCK = new Object();

    private NinePatchRegistry() {
    }

    public static Data get(Bitmap bitmap) {
        if (bitmap == null) return null;
        synchronized (LOCK) {
            return CACHE.get(bitmap);
        }
    }

    public static void register(Bitmap bitmap, byte[] pngBytes) {
        if (bitmap == null || bitmap.isRecycled() || pngBytes == null) return;
        Data data = parse(bitmap, pngBytes);
        if (data != null) {
            synchronized (LOCK) {
                CACHE.put(bitmap, data);
            }
        }
    }

    private static Data parse(Bitmap bitmap, byte[] pngBytes) {
        byte[] chunk = findChunk(pngBytes, "npTc");
        if (chunk != null) {
            Data fromChunk = parseChunk(chunk);
            if (fromChunk != null) {
                int w = bitmap.getWidth();
                int h = bitmap.getHeight();
                if (valid(fromChunk, w, h)) return fromChunk;
            }
        }
        Data fromBorder = parseBorder(bitmap);
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        if (fromBorder != null && valid(fromBorder, w, h)) return fromBorder;
        return null;
    }

    private static boolean valid(Data data, int w, int h) {
        if (data == null || data.xDivs == null || data.yDivs == null) return false;
        if (data.xDivs.length < 2 || data.yDivs.length < 2) return false;
        int contentW = w - data.offset * 2;
        int contentH = h - data.offset * 2;
        if (contentW <= 0 || contentH <= 0) return false;
        return orderedWithin(data.xDivs, contentW) && orderedWithin(data.yDivs, contentH);
    }

    private static boolean orderedWithin(int[] divs, int max) {
        int last = -1;
        for (int d : divs) {
            if (d < 0 || d > max || d < last) return false;
            last = d;
        }
        return true;
    }

    private static Data parseBorder(Bitmap bitmap) {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        if (w < 3 || h < 3) return null;
        List<Integer> xDivs = runsOnEdge(bitmap, true, w, h);
        List<Integer> yDivs = runsOnEdge(bitmap, false, w, h);
        if (xDivs.isEmpty() || yDivs.isEmpty()) return null;
        return new Data(1, toArray(xDivs), toArray(yDivs));
    }

    /** Returns [start,end) pairs in content coordinates excluding the 1px marker border. */
    private static List<Integer> runsOnEdge(Bitmap bitmap, boolean horizontal, int w, int h) {
        int length = horizontal ? w - 2 : h - 2;
        ArrayList<Integer> runs = new ArrayList<>();
        int runStart = -1;
        for (int i = 0; i < length; i++) {
            int pixel = horizontal ? bitmap.getPixel(i + 1, 0) : bitmap.getPixel(0, i + 1);
            boolean black = isMarker(pixel);
            if (black && runStart < 0) {
                runStart = i;
            } else if (!black && runStart >= 0) {
                runs.add(runStart);
                runs.add(i);
                runStart = -1;
            }
        }
        if (runStart >= 0) {
            runs.add(runStart);
            runs.add(length);
        }
        return runs;
    }

    private static boolean isMarker(int pixel) {
        return Color.alpha(pixel) > 127
                && Color.red(pixel) < 128
                && Color.green(pixel) < 128
                && Color.blue(pixel) < 128;
    }

    private static int[] toArray(List<Integer> list) {
        int[] out = new int[list.size()];
        for (int i = 0; i < out.length; i++) out[i] = list.get(i);
        return out;
    }

    private static Data parseChunk(byte[] chunk) {
        if (chunk.length < 32) return null;
        int numX = chunk[1] & 0xFF;
        int numY = chunk[2] & 0xFF;
        if (numX < 2 || numY < 2 || (numX & 1) != 0 || (numY & 1) != 0) return null;
        int xOff = leInt(chunk, 4);
        int yOff = leInt(chunk, 8);
        if (xOff < 0 || yOff < 0) return null;
        if (xOff + numX * 4 > chunk.length || yOff + numY * 4 > chunk.length) return null;
        int[] xDivs = new int[numX];
        int[] yDivs = new int[numY];
        // Modern aapt/aapt2 stores the offsets little-endian but the division
        // arrays (xDivs/yDivs/colors) big-endian.
        for (int i = 0; i < numX; i++) xDivs[i] = beInt(chunk, xOff + i * 4);
        for (int i = 0; i < numY; i++) yDivs[i] = beInt(chunk, yOff + i * 4);
        return new Data(0, xDivs, yDivs);
    }

    private static int leInt(byte[] data, int offset) {
        return (data[offset] & 0xFF)
                | ((data[offset + 1] & 0xFF) << 8)
                | ((data[offset + 2] & 0xFF) << 16)
                | ((data[offset + 3] & 0xFF) << 24);
    }

    private static int beInt(byte[] data, int offset) {
        return ((data[offset] & 0xFF) << 24)
                | ((data[offset + 1] & 0xFF) << 16)
                | ((data[offset + 2] & 0xFF) << 8)
                | (data[offset + 3] & 0xFF);
    }

    private static byte[] findChunk(byte[] png, String wanted) {
        if (png == null || png.length < 8) return null;
        int pos = 8;
        while (pos + 12 <= png.length) {
            long length = ((long) (png[pos] & 0xFF) << 24)
                    | ((long) (png[pos + 1] & 0xFF) << 16)
                    | ((long) (png[pos + 2] & 0xFF) << 8)
                    | (long) (png[pos + 3] & 0xFF);
            if (length < 0 || pos + 12 + length > png.length) return null;
            String type = new String(png, pos + 4, 4, StandardCharsets.US_ASCII);
            int dataStart = pos + 8;
            int dataEnd = dataStart + (int) length;
            if (wanted.equals(type)) {
                return Arrays.copyOfRange(png, dataStart, dataEnd);
            }
            pos = dataEnd + 4;
            if ("IEND".equals(type)) break;
        }
        return null;
    }
}
