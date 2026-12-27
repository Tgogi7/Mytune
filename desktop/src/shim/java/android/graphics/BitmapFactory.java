package android.graphics;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;

/**
 * Desktop stand-in for Android's BitmapFactory, as the shared sticker code uses it: bytes
 * become a Bitmap, or null when they aren't a picture this Java can read (Animated WebP
 * included: ImageIO reads it here, as Android itself does).
 */
public class BitmapFactory {

    public static Bitmap decodeByteArray(byte[] bytes, int offset, int length) {
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes, offset, length));
            return image == null ? null : new Bitmap(image);
        } catch (Exception e) {
            return null;
        }
    }
}
