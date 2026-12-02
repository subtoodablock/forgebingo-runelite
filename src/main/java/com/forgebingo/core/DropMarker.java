package com.forgebingo.core;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A gold ring round a drop lying on the ground in a proof screenshot (owner, 2026-12-02: drops on the floor are
 * sometimes hard to see). Pure Java so it is unit-tested without RuneLite.
 */
public final class DropMarker
{
    /** never more rings than this on one picture */
    public static final int MAX_RINGS = 3;
    private static final Color GOLD = new Color(255, 191, 31);
    private static final Color SHADOW = new Color(0, 0, 0, 200);

    private DropMarker()
    {
    }

    /**
     * The items of a drop worth pointing at: the ones a task on the board asks for (secret tiles included). Empty
     * when the board asks for none of them, and then nothing is ringed.
     */
    public static Set<Integer> wanted(GameEvent ev, ApiModels.BoardResponse board)
    {
        Set<Integer> out = new HashSet<>();
        if (ev == null || ev.items == null || board == null) return out;
        Set<Integer> asked = new HashSet<>();
        if (board.tiles != null)
        {
            for (ApiModels.Tile t : board.tiles)
            {
                if (t == null || t.tasks == null) continue;
                for (ApiModels.Task k : t.tasks) if (k != null && k.itemIds != null) asked.addAll(k.itemIds);
            }
        }
        if (board.hiddenItemIds != null) asked.addAll(board.hiddenItemIds);
        for (GameEvent.Item it : ev.items) if (it != null && asked.contains(it.itemId)) out.add(it.itemId);
        return out;
    }

    /**
     * A tile's outline in the game's own coordinates, as the area to ring in a picture that is {@code sx} by
     * {@code sy} times that size (stretched or scaled game windows), with room around it. Null when the scale makes
     * no sense or the area is not in the picture.
     */
    public static Rectangle scaled(Rectangle tile, double sx, double sy, int imageWidth, int imageHeight)
    {
        if (tile == null || !(sx > 0.25 && sx < 8) || !(sy > 0.25 && sy < 8)) return null;
        if (tile.width <= 0 || tile.height <= 0) return null;
        double cx = tile.getCenterX() * sx;
        double cy = tile.getCenterY() * sy;
        // a tile seen from the side is flat: the ring is never smaller than this, so the item's name fits inside
        double w = Math.max(tile.width * sx * 1.25, 46);
        double h = Math.max(tile.height * sy * 1.45, 34);
        Rectangle r = new Rectangle((int) Math.round(cx - w / 2), (int) Math.round(cy - h / 2), (int) Math.round(w), (int) Math.round(h));
        if (!r.intersects(new Rectangle(0, 0, imageWidth, imageHeight))) return null;
        return r;
    }

    /** Draws the rings on the picture (at most {@link #MAX_RINGS}). The picture is changed in place. */
    public static void mark(BufferedImage img, List<Rectangle> rings)
    {
        if (img == null || rings == null || rings.isEmpty()) return;
        Graphics2D g = img.createGraphics();
        try
        {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int n = 0;
            for (Rectangle r : rings)
            {
                if (r == null) continue;
                if (n++ >= MAX_RINGS) break;
                g.setColor(SHADOW);
                g.setStroke(new BasicStroke(6f));
                g.drawOval(r.x, r.y, r.width, r.height);
                g.setColor(GOLD);
                g.setStroke(new BasicStroke(3f));
                g.drawOval(r.x, r.y, r.width, r.height);
            }
        }
        finally
        {
            g.dispose();
        }
    }
}
