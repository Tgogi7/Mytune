package android.content;

import android.database.Cursor;
import android.net.Uri;
import java.io.FileNotFoundException;
import java.io.InputStream;

/**
 * Desktop stand-in for Android's ContentResolver, as the shared sticker code names it. The
 * desktop picks sticker files straight off the disk its own way, so nothing ever calls these.
 */
public class ContentResolver {
    public InputStream openInputStream(Uri uri) throws FileNotFoundException {
        throw new FileNotFoundException("The desktop picks files its own way");
    }

    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        throw new UnsupportedOperationException("The desktop picks folders its own way");
    }
}
