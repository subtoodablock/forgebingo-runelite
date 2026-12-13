package com.forgebingo.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.Test;

public class ScreenshotPreviewTest
{
    private static byte[] shot(int w, int h) throws Exception
    {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        Random r = new Random(7);
        for (int i = 0; i < 400; i++)
        {
            g.setColor(new Color(r.nextInt(256), r.nextInt(256), r.nextInt(256)));
            g.fillRect(r.nextInt(w), r.nextInt(h), 40 + r.nextInt(200), 20 + r.nextInt(120));
        }
        g.setColor(Color.YELLOW);
        g.drawString("Twisted bow", 30, 40);
        g.dispose();
        return ScreenshotEncode.jpeg(img, 10 * 1024 * 1024);
    }

    @Test
    public void aGameWindowBecomesASmallJpeg() throws Exception
    {
        byte[] full = shot(1920, 1080);
        byte[] small = ScreenshotEncode.preview(full);
        assertNotNull(small);
        assertTrue(ScreenshotEncode.isJpeg(small));
        assertTrue("preview " + small.length + " bytes", small.length <= ScreenshotEncode.PREVIEW_MAX_BYTES);
        assertTrue(small.length < full.length / 3);
        BufferedImage back = ImageIO.read(new ByteArrayInputStream(small));
        assertEquals(480, back.getWidth());
        assertEquals(270, back.getHeight());
    }

    @Test
    public void aSmallPictureIsNotEnlarged() throws Exception
    {
        BufferedImage back = ImageIO.read(new ByteArrayInputStream(ScreenshotEncode.preview(shot(300, 200))));
        assertEquals(300, back.getWidth());
        assertEquals(200, back.getHeight());
    }

    @Test
    public void aTallStackedShotKeepsItsShape() throws Exception
    {
        BufferedImage back = ImageIO.read(new ByteArrayInputStream(ScreenshotEncode.preview(shot(1000, 3000))));
        assertEquals(480, back.getWidth());
        assertEquals(1440, back.getHeight());
    }

    @Test
    public void rubbishGivesNoPreview()
    {
        assertNull(ScreenshotEncode.preview(null));
        assertNull(ScreenshotEncode.preview(new byte[] {1, 2, 3, 4, 5}));
    }
}
