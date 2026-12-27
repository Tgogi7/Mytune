package android.database;

/**
 * Desktop stand-in for Android's Cursor, as the shared sticker code walks a picked folder
 * tree's rows with it. The desktop picks folders its own way, so nothing ever reads one here.
 */
public interface Cursor extends java.io.Closeable {
    boolean moveToNext();
    String getString(int column);
    void close();
}
