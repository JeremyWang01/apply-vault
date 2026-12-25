package io.github.jeremywang01.applyvault;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * The only thing this provider exposes is the already verified update APK
 * inside our private cache directory. It is not exported; the install intent
 * grants read access to the system package installer for this one URI.
 */
public final class UpdateFileProvider extends ContentProvider {
    static Uri uriFor(Context context) {
        return new Uri.Builder()
                .scheme("content")
                .authority(context.getPackageName() + UpdateManager.OTA_AUTHORITY_SUFFIX)
                .appendPath(UpdateManager.APK_NAME)
                .build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        boolean readOnly = "r".equals(mode);
        boolean rightFile = uri != null
                && uri.getPathSegments().size() == 1
                && UpdateManager.APK_NAME.equals(uri.getLastPathSegment())
                && getContext() != null
                && (getContext().getPackageName() + UpdateManager.OTA_AUTHORITY_SUFFIX)
                        .equals(uri.getAuthority());
        if (!readOnly || !rightFile) throw new FileNotFoundException("update apk not accessible");
        File file = UpdateManager.updateFile(getContext());
        if (!file.isFile()) throw new FileNotFoundException("update apk missing");
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("read only");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("read only");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("read only");
    }
}
