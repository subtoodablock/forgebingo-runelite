package com.forgebingo.core;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * The proof card in the top-left corner of a proof screenshot copy (owner, 2026-12-02): what dropped and from what,
 * who got it and for which team, the tile it counts for, the bingo's code word and the local date and time. Drawn
 * in the website's look (dark panel, gold edge) and see-through, so the game behind it still shows.
 */
public final class ScreenshotStamp
{
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter OFFSET = DateTimeFormatter.ofPattern("xxx");
    /** the card's darkness, 0-255: under half, so the game shows through */
    static final int BOX_ALPHA = 125;
    /** never more item icons than this on one card */
    public static final int MAX_ICONS = 3;

    private static final Color GOLD = new Color(255, 191, 31);
    private static final Color GOLD_SOFT = new Color(255, 216, 61);
    private static final Color CREAM = new Color(232, 226, 214);
    private static final Color MUTED = new Color(196, 184, 164);
    private static final Color SHADOW = new Color(0, 0, 0, 210);

    private ScreenshotStamp()
    {
    }

    /** Everything a card can say. Any field may be null or blank and is then left out; {@code when} is required. */
    public static final class Card
    {
        /** what dropped ("Abyssal whip"), in gold; without it the tile is the headline */
        public String headline;
        /** under the headline, e.g. "from Abyssal demon" */
        public String from;
        /** item pictures in front of the headline (at most {@link #MAX_ICONS} are drawn) */
        public List<BufferedImage> icons;
        public String player;
        public String team;
        /** the team's colour as "#rrggbb", for the dot in front of its name */
        public String teamColor;
        public String tile;
        public String keyword;
        public ZonedDateTime when;
    }

    /** "yyyy-MM-dd HH:mm +02:00" */
    public static String timeText(ZonedDateTime t)
    {
        return TIME.format(t) + " UTC" + OFFSET.format(t);
    }

    /** Returns a new image (same size) with the stamp drawn; the source is not modified. */
    public static BufferedImage stamp(BufferedImage src, String keyword, ZonedDateTime when)
    {
        return stamp(src, keyword, when, null, null);
    }

    /** The card without a drop: the tile it is for, the player, the code word and the date/time. */
    public static BufferedImage stamp(BufferedImage src, String keyword, ZonedDateTime when, String player, String tile)
    {
        Card c = new Card();
        c.keyword = keyword;
        c.when = when;
        c.player = player;
        c.tile = tile;
        return card(src, c);
    }

    private static String text(String s, int max)
    {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        return t.length() <= max ? t : t.substring(0, max - 1) + "…";
    }

    /** the team's colour, or null when it is not "#rrggbb" */
    static Color colour(String hex)
    {
        if (hex == null) return null;
        String h = hex.trim();
        if (h.startsWith("#")) h = h.substring(1);
        if (h.length() != 6) return null;
        try
        {
            return new Color(Integer.parseInt(h, 16));
        }
        catch (NumberFormatException ex)
        {
            return null;
        }
    }

    /** cuts a line to the width it may take, ending in "…" */
    static String fit(String s, FontMetrics fm, int maxWidth)
    {
        if (s == null || fm.stringWidth(s) <= maxWidth) return s;
        String t = s;
        while (t.length() > 1 && fm.stringWidth(t + "…") > maxWidth) t = t.substring(0, t.length() - 1);
        return t.trim() + "…";
    }

    /** Returns a new image (same size) with the card drawn top-left; the source is not modified. */
    public static BufferedImage card(BufferedImage src, Card c)
    {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        try
        {
            g.drawImage(src, 0, 0, null);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

            int base = Math.max(13, Math.min(22, src.getHeight() / 42));
            Font headFont = new Font(Font.SANS_SERIF, Font.BOLD, Math.round(base * 1.2f));
            Font nameFont = new Font(Font.SANS_SERIF, Font.BOLD, base);
            Font bodyFont = new Font(Font.SANS_SERIF, Font.PLAIN, base);
            Font smallFont = new Font(Font.SANS_SERIF, Font.PLAIN, Math.max(11, Math.round(base * 0.8f)));
            FontMetrics headFm = g.getFontMetrics(headFont);
            FontMetrics nameFm = g.getFontMetrics(nameFont);
            FontMetrics bodyFm = g.getFontMetrics(bodyFont);
            FontMetrics smallFm = g.getFontMetrics(smallFont);

            int pad = Math.max(7, Math.round(base * 0.6f));
            int gap = Math.max(2, base / 6);
            // never wider than about a third of the picture (but always room for a name and a time)
            int maxInner = Math.max(200, Math.min(src.getWidth() - pad * 2, Math.round(src.getWidth() * 0.36f)));

            String tile = text(c.tile, 64);
            String headline = text(c.headline, 60);
            String from = text(c.from, 48);
            // nothing dropped (a screenshot sent by hand, a kill count): the tile is what the picture is about
            boolean tileIsHead = headline == null && tile != null;
            if (tileIsHead)
            {
                headline = tile;
                tile = null;
            }
            String player = text(c.player, 24);
            String team = text(c.team, 32);
            String keyword = text(c.keyword, 40);
            String time = c.when == null ? null : timeText(c.when);
            String foot = keyword == null ? time : time == null ? "Code: " + keyword : "Code: " + keyword + "  ·  " + time;

            List<BufferedImage> icons = new ArrayList<>();
            if (c.icons != null && !tileIsHead)
            {
                for (BufferedImage i : c.icons) if (i != null && icons.size() < MAX_ICONS) icons.add(i);
            }
            int iconSize = Math.round(base * 2f);
            int iconsW = icons.isEmpty() ? 0 : icons.size() * iconSize + (icons.size() - 1) * gap + pad / 2;

            headline = fit(headline, headFm, maxInner - iconsW);
            from = fit(from, smallFm, maxInner - iconsW);
            tile = fit(tile, bodyFm, maxInner);
            foot = fit(foot, smallFm, maxInner);
            int dot = team == null ? 0 : Math.max(6, base / 2);
            String sep = player != null && team != null ? "  " : "";
            int playerW = player == null ? 0 : nameFm.stringWidth(player + sep);
            team = fit(team, bodyFm, Math.max(40, maxInner - playerW - (dot > 0 ? dot + gap * 2 : 0)));

            // rows, top to bottom: [icons + headline / from] [player . team] [tile] ---- [code . time]
            int headTextH = headline == null ? 0 : headFm.getHeight() + (from == null ? 0 : smallFm.getHeight());
            int headH = headline == null ? 0 : Math.max(headTextH, icons.isEmpty() ? 0 : iconSize);
            int whoH = player == null && team == null ? 0 : nameFm.getHeight();
            int tileH = tile == null ? 0 : bodyFm.getHeight();
            int footH = foot == null ? 0 : smallFm.getHeight();
            boolean rule = footH > 0 && headH + whoH + tileH > 0;

            int inner = 0;
            if (headline != null) inner = Math.max(inner, iconsW + Math.max(headFm.stringWidth(headline), from == null ? 0 : smallFm.stringWidth(from)));
            if (whoH > 0) inner = Math.max(inner, playerW + (team == null ? 0 : dot + gap * 2 + bodyFm.stringWidth(team)));
            if (tile != null) inner = Math.max(inner, bodyFm.stringWidth(tile));
            if (foot != null) inner = Math.max(inner, smallFm.stringWidth(foot));

            int rows = (headH > 0 ? 1 : 0) + (whoH > 0 ? 1 : 0) + (tileH > 0 ? 1 : 0);
            int boxW = Math.min(src.getWidth(), inner + pad * 2);
            int boxH = Math.min(src.getHeight(), pad * 2 + headH + whoH + tileH + footH + Math.max(0, rows - 1) * gap + (rule ? gap * 2 + 1 : 0));

            // the panel sits flush in the corner; only its bottom-right corner is rounded
            float r = Math.min(base * 0.7f, Math.min(boxW, boxH) / 2f);
            Path2D.Float panel = new Path2D.Float();
            panel.moveTo(0, 0);
            panel.lineTo(boxW, 0);
            panel.lineTo(boxW, boxH - r);
            panel.quadTo(boxW, boxH, boxW - r, boxH);
            panel.lineTo(0, boxH);
            panel.closePath();
            // see-through dark brown, a touch lighter at the top like the website's panels
            g.setPaint(new GradientPaint(0, 0, new Color(30, 24, 16, BOX_ALPHA), 0, boxH, new Color(14, 11, 8, BOX_ALPHA)));
            g.fill(panel);
            // gold edge on the two open sides
            Path2D.Float edge = new Path2D.Float();
            edge.moveTo(boxW, 0);
            edge.lineTo(boxW, boxH - r);
            edge.quadTo(boxW, boxH, boxW - r, boxH);
            edge.lineTo(0, boxH);
            g.setStroke(new BasicStroke(Math.max(1.5f, base / 9f)));
            g.setColor(new Color(GOLD.getRed(), GOLD.getGreen(), GOLD.getBlue(), 190));
            g.draw(edge);

            int y = pad;
            if (headH > 0)
            {
                int x = pad;
                int iy = y + (headH - iconSize) / 2;
                for (BufferedImage icon : icons)
                {
                    drawIcon(g, icon, x, iy, iconSize);
                    x += iconSize + gap;
                }
                if (!icons.isEmpty()) x += pad / 2 - gap;
                int ty = y + (headH - headTextH) / 2;
                line(g, headline, headFont, tileIsHead ? GOLD_SOFT : GOLD, x, ty + headFm.getAscent());
                if (from != null) line(g, from, smallFont, MUTED, x, ty + headFm.getHeight() + smallFm.getAscent());
                y += headH + gap;
            }
            if (whoH > 0)
            {
                int x = pad;
                int baseY = y + nameFm.getAscent();
                if (player != null)
                {
                    line(g, player, nameFont, Color.WHITE, x, baseY);
                    x += playerW;
                }
                if (team != null)
                {
                    Color tc = colour(c.teamColor);
                    int dy = y + (nameFm.getHeight() - dot) / 2;
                    g.setColor(SHADOW);
                    g.fillOval(x - 1, dy - 1, dot + 2, dot + 2);
                    g.setColor(tc == null ? GOLD : tc);
                    g.fillOval(x, dy, dot, dot);
                    line(g, team, bodyFont, CREAM, x + dot + gap * 2, baseY);
                }
                y += whoH + gap;
            }
            if (tileH > 0)
            {
                line(g, tile, bodyFont, CREAM, pad, y + bodyFm.getAscent());
                y += tileH + gap;
            }
            if (footH > 0)
            {
                if (rule)
                {
                    g.setStroke(new BasicStroke(1f));
                    g.setColor(new Color(GOLD.getRed(), GOLD.getGreen(), GOLD.getBlue(), 90));
                    g.drawLine(pad, y, boxW - pad, y);
                    y += gap + 1;
                }
                else
                {
                    y -= rows > 0 ? gap : 0;
                }
                line(g, foot, smallFont, MUTED, pad, y + smallFm.getAscent());
            }
        }
        finally
        {
            g.dispose();
        }
        return out;
    }

    /** an item picture, kept in proportion, with a soft dark plate behind it so it reads on any scenery */
    private static void drawIcon(Graphics2D g, BufferedImage icon, int x, int y, int size)
    {
        g.setColor(new Color(0, 0, 0, 70));
        g.fillRoundRect(x, y, size, size, size / 4, size / 4);
        double s = Math.min((size - 2) / (double) icon.getWidth(), (size - 2) / (double) icon.getHeight());
        int w = Math.max(1, (int) Math.round(icon.getWidth() * s));
        int h = Math.max(1, (int) Math.round(icon.getHeight() * s));
        java.awt.Composite old = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver);
        g.drawImage(icon, x + (size - w) / 2, y + (size - h) / 2, w, h, null);
        g.setComposite(old);
    }

    /** one line of text with a soft dark shadow under it, so it stays crisp and still reads on bright scenery */
    private static void line(Graphics2D g, String s, Font f, Color c, int x, int y)
    {
        if (s == null) return;
        g.setFont(f);
        g.setColor(SHADOW);
        g.drawString(s, x + 1, y + 1);
        g.drawString(s, x, y + 1);
        g.drawString(s, x + 1, y);
        g.setColor(c);
        g.drawString(s, x, y);
    }
}
