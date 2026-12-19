package com.dursun.atvlauncher;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Minimal, zero-dependency, strictly read-only ContentProvider that exposes ONLY the
 * SHA-256 verified OTA APK file inside app cache to Android's PackageInstaller via
 * explicit FLAG_GRANT_READ_URI_PERMISSION grants.
 *
 * Security invariants:
 * - exported="false", grantUriPermissions="true" in AndroidManifest.xml.
 * - Single fixed URI path (/apk/ftl-update.apk); zero arbitrary path resolution.
 * - Canonical path containment verified before opening.
 * - Only read mode ("r") is accepted; write/insert/update/delete are always rejected.
 */
public final class OtaApkFileProvider extends ContentProvider {

    public static final String AUTHORITY = "com.dursun.atvlauncher.ota.provider";
    public static final String APK_MIME_TYPE = "application/vnd.android.package-archive";
    static final String OTA_DIR_NAME = "ota";
    static final String OTA_APK_FILENAME = "ftl-update.apk";
    static final String URI_PATH = "/apk/" + OTA_APK_FILENAME;

    private static final String[] DEFAULT_COLUMNS = {
            OpenableColumns.DISPLAY_NAME,
            OpenableColumns.SIZE
    };

    public static File getOtaDir(Context ctx) {
        Context app = ctx.getApplicationContext();
        if (app == null) app = ctx;
        return new File(app.getCacheDir(), OTA_DIR_NAME);
    }

    public static File getVerifiedApkFile(Context ctx) {
        return new File(getOtaDir(ctx), OTA_APK_FILENAME);
    }

    public static Uri getApkContentUri() {
        return new Uri.Builder()
                .scheme("content")
                .authority(AUTHORITY)
                .appendPath("apk")
                .appendPath(OTA_APK_FILENAME)
                .build();
    }

    static boolean isValidOtaUriPath(String authority, String path) {
        return AUTHORITY.equals(authority) && URI_PATH.equals(path);
    }

    static boolean isValidOpenMode(String mode) {
        return "r".equals(mode);
    }

    static boolean isCanonicalChildFile(File dir, File candidate) {
        if (dir == null || candidate == null) return false;
        try {
            File canonicalDir = dir.getCanonicalFile();
            // Do NOT canonicalize expected: reject any symlink even if it points inside canonicalDir.
            File expected = new File(canonicalDir, OTA_APK_FILENAME);
            File actual = candidate.getCanonicalFile();
            return actual.equals(expected)
                    && actual.getPath().startsWith(canonicalDir.getPath() + File.separator);
        } catch (Exception ignored) {
            return false;
        }
    }

    private File resolveVerifiedApkFile() {
        Context ctx = getContext();
        if (ctx == null) return null;
        File dir = getOtaDir(ctx);
        File file = new File(dir, OTA_APK_FILENAME);
        if (!isCanonicalChildFile(dir, file)) {
            return null;
        }
        if (!file.exists() || !file.isFile() || !file.canRead()) {
            return null;
        }
        return file;
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        if (uri == null || !isValidOtaUriPath(uri.getAuthority(), uri.getPath())) {
            return null;
        }
        return APK_MIME_TYPE;
    }

    @Override
    public Cursor query(
            Uri uri,
            String[] projection,
            String selection,
            String[] selectionArgs,
            String sortOrder) {
        if (uri == null || !isValidOtaUriPath(uri.getAuthority(), uri.getPath())) {
            throw new SecurityException("Unauthorized OTA URI");
        }
        String[] cols = (projection != null && projection.length > 0) ? projection : DEFAULT_COLUMNS;
        MatrixCursor cursor = new MatrixCursor(cols, 1);
        File file = resolveVerifiedApkFile();
        if (file == null) {
            return cursor;
        }
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            String col = cols[i];
            if (OpenableColumns.DISPLAY_NAME.equals(col)) {
                row[i] = OTA_APK_FILENAME;
            } else if (OpenableColumns.SIZE.equals(col)) {
                row[i] = Long.valueOf(file.length());
            } else {
                row[i] = null;
            }
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (uri == null || !isValidOtaUriPath(uri.getAuthority(), uri.getPath())) {
            throw new SecurityException("Unauthorized OTA URI");
        }
        if (!isValidOpenMode(mode)) {
            throw new SecurityException("Read-only OTA provider");
        }
        File file = resolveVerifiedApkFile();
        if (file == null) {
            throw new FileNotFoundException("Verified OTA APK not found");
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("Read-only OTA provider");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only OTA provider");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("Read-only OTA provider");
    }
}
