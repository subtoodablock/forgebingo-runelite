package com.forgebingo.core;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/**
 * Screenshots go up as JPEG: a full game window as PNG is several MB and timed out on ordinary home upload speeds
 * (owner report 2026-11-12, "SocketTimeoutException"). JPEG at 85% is roughly a tenth of that and still reads fine
 * for proof. Falls back to lower quality if a shot is still over the limit.
 */
public final class ScreenshotEncode
{
    private ScreenshotEncode()
    {
    }

    /** JPEG bytes no bigger than maxBytes (tries 85%, 70%, 55%), or null if the image cannot be encoded. */
    public static byte[] jpeg(BufferedImage img, int maxBytes) throws IOException
    {
        BufferedImage rgb = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        try
        {
            g.setColor(Color.BLACK); // JPEG has no transparency
            g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            g.drawImage(img, 0, 0, null);
        }
        finally
        {
            g.dispose();
        }
        byte[] out = null;
        for (float q : new float[] {0.85f, 0.7f, 0.55f})
        {
            out = encode(rgb, q);
            if (out == null || out.length <= maxBytes) return out;
        }
        return out;
    }

    private static byte[] encode(BufferedImage rgb, float quality) throws IOException
    {
        Iterator<ImageWriter> it = ImageIO.getImageWritersByFormatName("jpeg");
        if (!it.hasNext()) return null;
        ImageWriter w = it.next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(bytes))
        {
            w.setOutput(ios);
            ImageWriteParam p = w.getDefaultWriteParam();
            p.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            p.setCompressionQuality(quality);
            w.write(null, new IIOImage(rgb, null, null), p);
        }
        finally
        {
            w.dispose();
        }
        return bytes.toByteArray();
    }

    /** widest a preview picture is, and the most it may weigh (the server refuses bigger ones) */
    public static final int PREVIEW_WIDTH = 480;
    public static final int PREVIEW_MAX_BYTES = 150_000;

    /**
     * A small JPEG of a screenshot (at most PREVIEW_WIDTH wide), sent along with it so lists on the website can show
     * this instead of downloading the full picture (2.1.14: full pictures in lists were most of the site's data use).
     * Null when the picture cannot be read or shrunk; the upload then simply goes without one.
     */
    public static byte[] preview(byte[] picture)
    {
        try
        {
            BufferedImage img = picture == null ? null : ImageIO.read(new java.io.ByteArrayInputStream(picture));
            if (img == null || img.getWidth() < 1 || img.getHeight() < 1) return null;
            int w = Math.min(PREVIEW_WIDTH, img.getWidth());
            int h = Math.max(1, Math.round(img.getHeight() * (w / (float) img.getWidth())));
            // halve until close to the target, then one last step: much cleaner text than a single big shrink
            BufferedImage cur = img;
            while (cur.getWidth() / 2 >= w && cur.getHeight() / 2 >= 1)
            {
                cur = scaled(cur, cur.getWidth() / 2, Math.max(1, cur.getHeight() / 2));
            }
            if (cur.getWidth() != w || cur.getHeight() != h || cur.getType() != BufferedImage.TYPE_INT_RGB) cur = scaled(cur, w, h);
            for (float q : new float[] {0.72f, 0.55f, 0.4f})
            {
                byte[] out = encode(cur, q);
                if (out == null) return null;
                if (out.length <= PREVIEW_MAX_BYTES) return out;
            }
            return null;
        }
        catch (IOException | RuntimeException ex)
        {
            return null;
        }
    }

    private static BufferedImage scaled(BufferedImage src, int w, int h)
    {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try
        {
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, w, h);
            g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(src, 0, 0, w, h, null);
        }
        finally
        {
            g.dispose();
        }
        return out;
    }

    /** True when the bytes are a JPEG (FF D8 FF), else they are treated as PNG. */
    public static boolean isJpeg(byte[] b)
    {
        return b != null && b.length > 3 && (b[0] & 0xff) == 0xff && (b[1] & 0xff) == 0xd8 && (b[2] & 0xff) == 0xff;
    }
}
