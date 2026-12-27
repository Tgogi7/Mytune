package android.graphics;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Desktop stand-in for Android's Bitmap, as the shared sticker code uses it: a picture that
 * can be scaled and re-encoded. The desktop keeps the picture in a BufferedImage and writes
 * it back out as PNG (or JPEG), which travels inside a message as well as WebP does.
 */
public class Bitmap {

    /** The formats Android names; WEBP falls to PNG here, which squeezes just as small. */
    public enum CompressFormat { PNG, JPEG, WEBP }

    final BufferedImage image;

    Bitmap(BufferedImage image) {
        this.image = image;
    }

    public int getWidth() { return image.getWidth(); }

    public int getHeight() { return image.getHeight(); }

    public static Bitmap createScaledBitmap(Bitmap src, int width, int height, boolean filter) {
        BufferedImage out = new BufferedImage(Math.max(1, width), Math.max(1, height), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(src.image, 0, 0, out.getWidth(), out.getHeight(), null);
        } finally {
            g.dispose();
        }
        return new Bitmap(out);
    }

    /** The picture as PNG (or JPEG) in [out]; false when it couldn't be written. */
    public boolean compress(CompressFormat format, int quality, ByteArrayOutputStream out) {
        try {
            return ImageIO.write(image, format == CompressFormat.JPEG ? "jpg" : "png", out);
        } catch (IOException e) {
            return false;
        }
    }
}
