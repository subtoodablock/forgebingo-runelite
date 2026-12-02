package com.forgebingo.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import org.junit.Test;

public class ScreenshotStampTest
{
    private static final ZonedDateTime T = ZonedDateTime.of(2026, 11, 6, 14, 5, 0, 0, ZoneOffset.ofHours(2));

    private static BufferedImage white(int w, int h)
    {
        BufferedImage b = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) b.setRGB(x, y, Color.WHITE.getRGB());
        return b;
    }

    @Test
    public void stampsTopLeftAndKeepsSize()
    {
        BufferedImage src = white(765, 503);
        BufferedImage out = ScreenshotStamp.stamp(src, "Zulrah42", T);
        assertEquals(765, out.getWidth());
        assertEquals(503, out.getHeight());
        assertNotEquals(Color.WHITE.getRGB() & 0xffffff, out.getRGB(2, 2) & 0xffffff);
        assertEquals(Color.WHITE.getRGB() & 0xffffff, out.getRGB(700, 450) & 0xffffff);
        assertEquals(Color.WHITE.getRGB(), src.getRGB(2, 2));
    }

    /** Tile, player, code and time make a taller card than the time alone (three rows instead of one small one). */
    @Test
    public void proofStampHasTilePlayerCodeAndTime()
    {
        BufferedImage full = ScreenshotStamp.stamp(white(765, 503), "Zulrah42", T, "Goonferno", "Big bones x10");
        BufferedImage bare = ScreenshotStamp.stamp(white(765, 503), null, T, null, null);
        int fullBox = boxHeight(full), bareBox = boxHeight(bare);
        assertTrue("full card " + fullBox + " vs time only " + bareBox, fullBox > bareBox * 2);
    }

    /** A drop's card: the item (with its picture) and where it came from make it taller, and it stays in its corner. */
    @Test
    public void dropCardNamesTheItemAndStaysSmall()
    {
        ScreenshotStamp.Card c = new ScreenshotStamp.Card();
        c.headline = "Abyssal whip";
        c.from = "from Abyssal demon";
        BufferedImage icon = new BufferedImage(36, 32, BufferedImage.TYPE_INT_ARGB);
        for (int y = 8; y < 24; y++) for (int x = 8; x < 28; x++) icon.setRGB(x, y, 0xff2060ff);
        c.icons = java.util.Collections.singletonList(icon);
        c.player = "Goonferno";
        c.team = "A team with a very long name that would never fit on one line of a small card";
        c.teamColor = "#e2574c";
        c.tile = "Whip it (1 of 2)";
        c.keyword = "Zulrah42";
        c.when = T;
        BufferedImage out = ScreenshotStamp.card(white(765, 503), c);
        BufferedImage plain = ScreenshotStamp.stamp(white(765, 503), "Zulrah42", T, "Goonferno", "Whip it (1 of 2)");
        assertTrue(boxHeight(out) > boxHeight(plain));
        // under a quarter of the height, and nothing past 45% of the width however long the names are
        assertTrue("too tall: " + boxHeight(out), boxHeight(out) < 503 / 4);
        for (int y = 0; y < 503; y++) assertEquals(Color.WHITE.getRGB() & 0xffffff, out.getRGB(765 * 45 / 100, y) & 0xffffff);
        // the item's picture is drawn (its blue shows near the top-left)
        boolean blue = false;
        for (int y = 0; y < 60 && !blue; y++) for (int x = 0; x < 60 && !blue; x++)
        {
            Color p = new Color(out.getRGB(x, y));
            blue = p.getBlue() > 200 && p.getRed() < 90;
        }
        assertTrue("no item picture", blue);
    }

    @Test
    public void readsTeamColoursAndCutsLongLines()
    {
        assertEquals(new Color(0xe2, 0x57, 0x4c), ScreenshotStamp.colour("#e2574c"));
        assertEquals(new Color(0x10, 0x20, 0x30), ScreenshotStamp.colour("102030"));
        assertEquals(null, ScreenshotStamp.colour("red"));
        assertEquals(null, ScreenshotStamp.colour(null));
        java.awt.FontMetrics fm = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics().getFontMetrics(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 14));
        String cut = ScreenshotStamp.fit("A very long tile name that goes on and on and on", fm, 100);
        assertTrue(cut.endsWith("…") && fm.stringWidth(cut) <= 100);
        assertEquals("Short", ScreenshotStamp.fit("Short", fm, 100));
    }

    private static int boxHeight(BufferedImage img)
    {
        int y = 0;
        while (y < img.getHeight() && (img.getRGB(1, y) & 0xffffff) != (Color.WHITE.getRGB() & 0xffffff)) y++;
        return y;
    }

    @Test
    public void stampsTimeWithoutKeyword()
    {
        BufferedImage out = ScreenshotStamp.stamp(white(400, 300), null, T);
        assertNotEquals(Color.WHITE.getRGB() & 0xffffff, out.getRGB(2, 2) & 0xffffff);
        assertTrue(ScreenshotStamp.timeText(T).startsWith("2026-11-06 14:05 UTC+02:00"));
    }
}
