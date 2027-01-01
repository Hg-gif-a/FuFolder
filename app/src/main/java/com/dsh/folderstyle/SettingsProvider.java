package com.dsh.folderstyle;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.content.pm.PackageManager;

import java.io.File;
import java.io.FileNotFoundException;

import org.json.JSONObject;

/** Gives the launcher process read-only access to config and background images. */
public final class SettingsProvider extends ContentProvider {
    public static final String AUTHORITY = ConfigManager.AUTHORITY;

    @Override
    public boolean onCreate() {
        return true;
    }

    private boolean allowed() {
        int uid = Binder.getCallingUid();
        if (uid == android.os.Process.myUid()) return true;
        Context ctx = getContext();
        if (ctx == null) return false;
        try {
            String[] packages = ctx.getPackageManager().getPackagesForUid(uid);
            if (packages == null) return false;
            for (String pkg : packages) {
                if ("com.android.launcher".equals(pkg) || "com.oppo.launcher".equals(pkg)) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        if (!allowed()) throw new SecurityException("FolderStyle config is private");
        MatrixCursor c = new MatrixCursor(new String[]{"json"});
        Context ctx = getContext();
        if (ctx != null) {
            String json = SettingsStore.loadJson(ctx);
            try {
                JSONObject o = new JSONObject(json);
                o.put("restart", SettingsStore.getRestartToken(ctx));
                json = o.toString();
            } catch (Throwable ignored) {
            }
            c.addRow(new Object[]{json});
        }
        return c;
    }

    @Override
    public String getType(Uri uri) {
        if (uri != null && uri.getPathSegments().size() >= 2
                && "image".equals(uri.getPathSegments().get(0))) {
            return "image/*";
        }
        return "text/plain";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!allowed()) throw new SecurityException("FolderStyle images are private");
        if (mode != null && mode.contains("w")) throw new SecurityException("Read-only");
        if (uri == null || uri.getPathSegments().size() < 2
                || !"image".equals(uri.getPathSegments().get(0))) {
            throw new FileNotFoundException("Unknown path");
        }
        String name = uri.getPathSegments().get(1);
        Context ctx = getContext();
        File f = ctx == null ? null : ImageStore.file(ctx, name);
        if (f == null || !f.isFile()) throw new FileNotFoundException(String.valueOf(uri));
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if (!allowed()) throw new SecurityException("FolderStyle status is private");
        if ("report".equals(method) && extras != null) {
            String key = extras.getString("key");
            if (key != null) {
                SettingsStore.reportHook(getContext(), key);
            }
            Bundle result = new Bundle();
            result.putBoolean("ok", true);
            return result;
        }
        return super.call(method, arg, extras);
    }
}
