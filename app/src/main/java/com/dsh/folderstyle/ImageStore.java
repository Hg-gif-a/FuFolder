package com.dsh.folderstyle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.UUID;

/** Stores user picked background images in the module app's private files. */
public final class ImageStore {
    private static final String DIR = "images";

    private ImageStore() {
    }

    public static File dir(Context context) {
        File d = new File(context.getFilesDir(), DIR);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static boolean validName(String name) {
        if (name == null || name.isEmpty() || name.length() > 100) return false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '.' || c == '_' || c == '-';
            if (!ok) return false;
        }
        return !name.contains("..");
    }

    public static File file(Context context, String name) {
        if (!validName(name)) return null;
        return new File(dir(context), name);
    }

    public static String save(Context context, Uri uri) {
        try {
            String name = "img_" + UUID.randomUUID().toString().replace("-", "") + ".img";
            File out = new File(dir(context), name);
            try (InputStream in = context.getContentResolver().openInputStream(uri);
                 FileOutputStream os = new FileOutputStream(out)) {
                if (in == null) return "";
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            }
            return name;
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static Bitmap loadBitmap(Context context, String name) {
        return loadBitmap(context, name, false);
    }

    public static Bitmap loadBitmap(Context context, String name, boolean ninePatch) {
        try {
            File f = file(context, name);
            if (f == null || !f.isFile()) return null;
            byte[] bytes = readAll(f);
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            if (!ninePatch) {
                int max = 2048;
                while (bounds.outWidth / sample > max || bounds.outHeight / sample > max) sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
            if (bmp != null) {
                NinePatchRegistry.register(bmp, bytes);
            }
            return bmp;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static byte[] readAll(File f) throws java.io.IOException {
        try (InputStream in = new FileInputStream(f);
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }
}
