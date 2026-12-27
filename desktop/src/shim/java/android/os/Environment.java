package android.os;

import java.io.File;

/**
 * Desktop stand-in for Android's Environment, as the shared sticker code looks for
 * WhatsApp's sticker folder with it. There is no such folder on a desktop, and the
 * desktop's sticker import picks its own folders, so nothing ever calls this here.
 */
public class Environment {

    private Environment() {}

    public static File getExternalStorageDirectory() {
        throw new UnsupportedOperationException("No shared storage on a desktop");
    }
}
