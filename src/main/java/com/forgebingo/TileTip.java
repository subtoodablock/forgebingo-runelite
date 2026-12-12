package com.forgebingo;

import com.forgebingo.core.ApiModels;
import com.forgebingo.core.TileInfo;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JToolTip;

/**
 * The card shown when the mouse rests on a tile of the side panel's board (owner, 2026-12-12: the plain
 * "[x] task 300/300" text box "looks terrible"). Drawn by hand: the tile's name and points, how far along it is,
 * and one row per task with a tick box, its count and a progress bar. Secret tiles show only the organizer's
 * message, never their tasks.
 */
final class TileTip extends JToolTip
{
    private static final int W = 222;
    private static final int PAD = 9;
    private static final int BOX = 11;
    private static final Color TEXT_DONE = new Color(0x9fcf9f);
    private static final Color TRACK = new Color(0, 0, 0, 110);

    private final ApiModels.Tile tile;

    TileTip(ApiModels.Tile tile, JComponent owner)
    {
        this.tile = tile;
        setComponent(owner);
        setBorder(null);
        setOpaque(true);
    }

    @Override
    public Dimension getPreferredSize()
    {
        return new Dimension(W, render(null));
    }

    @Override
    protected void paintComponent(Graphics g0)
    {
        Graphics2D g = (Graphics2D) g0.create();
        try
        {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            render(g);
        }
        finally
        {
            g.dispose();
        }
    }

    /** Draws the card (or only measures it when g is null) and returns its height. */
    private int render(Graphics2D g)
    {
        Font small = ForgeBingoPanel.smallFont();
        Font bold = ForgeBingoPanel.boldFont();
        FontMetrics sm = getFontMetrics(small);
        FontMetrics bm = getFontMetrics(bold);
        TileInfo.State st = TileInfo.state(tile);
        boolean secret = st == TileInfo.State.SECRET;
        Color accent = stateColour(st);
        int h = g == null ? 0 : getHeight();

        if (g != null)
        {
            g.setColor(PanelUi.INSET);
            g.fillRect(0, 0, W, h);
            g.setColor(PanelUi.CARD_TOP);
            g.fillRect(0, 0, W, headerHeight(bm, sm, secret));
            g.setColor(accent);
            g.fillRect(0, 0, 3, h);
            g.setColor(PanelUi.CARD_EDGE);
            g.drawRect(0, 0, W - 1, h - 1);
        }

        int x = PAD + 3;
        int right = W - PAD;
        int y = PAD;

        // ---- name and points
        String pts = secret ? "" : BoardOverlay.points(TileInfo.worth(tile));
        int pillW = pts.isEmpty() ? 0 : sm.stringWidth(pts) + 12;
        List<String> title = wrap(secret ? "Secret tile" : safe(tile.title), bm, right - x - (pillW == 0 ? 0 : pillW + 8), 2);
        if (g != null)
        {
            g.setFont(bold);
            g.setColor(secret ? PanelUi.GOLD : PanelUi.GOLD_SOFT);
            for (int i = 0; i < title.size(); i++) g.drawString(title.get(i), x, y + bm.getAscent() + i * bm.getHeight());
            if (pillW > 0)
            {
                int ph = sm.getHeight() + 2;
                g.setColor(new Color(PanelUi.GOLD_DARK.getRed(), PanelUi.GOLD_DARK.getGreen(), PanelUi.GOLD_DARK.getBlue(), 90));
                g.fillRoundRect(right - pillW, y, pillW, ph, ph, ph);
                g.setColor(PanelUi.GOLD_DARK);
                g.drawRoundRect(right - pillW, y, pillW - 1, ph - 1, ph, ph);
                g.setFont(small);
                g.setColor(PanelUi.GOLD);
                g.drawString(pts, right - pillW + 6, y + 1 + sm.getAscent());
            }
        }
        y += title.size() * bm.getHeight() + 3;

        // ---- where it stands
        List<List<ApiModels.Task>> groups = secret ? new ArrayList<>() : TileInfo.taskGroups(tile);
        String status = statusText(st, groups);
        if (g != null)
        {
            g.setFont(small);
            g.setColor(accent);
            g.drawString(status, x, y + sm.getAscent());
        }
        y += sm.getHeight() + 3;
        if (!secret)
        {
            if (g != null) bar(g, x, y, right - x, 4, TileInfo.progress(tile), 0, st == TileInfo.State.DONE ? PanelUi.GREEN : PanelUi.GOLD_SOFT);
            y += 4;
        }
        y += PAD - 1;

        // ---- a secret tile: only the organizer's own message
        if (secret)
        {
            if (tile.description != null && !tile.description.isEmpty())
            {
                y = lines(g, wrap(tile.description, sm, right - x, 6), small, sm, PanelUi.TEXT, x, y) + 2;
            }
            return y + PAD - 4;
        }

        String reason = TileInfo.needsChangesReason(tile);
        if (reason != null) y = lines(g, wrap("Sent back: " + reason, sm, right - x, 4), small, sm, PanelUi.RED, x, y) + 5;

        // ---- one row per task; "OR" options sit together
        for (List<ApiModels.Task> group : groups)
        {
            boolean groupDone = tile.completed;
            for (ApiModels.Task k : group) groupDone |= k.completed;
            for (int i = 0; i < group.size(); i++)
            {
                ApiModels.Task k = group.get(i);
                if (i > 0)
                {
                    if (g != null)
                    {
                        g.setFont(small);
                        g.setColor(PanelUi.MUTED);
                        g.drawString("or", x + BOX + 6, y + sm.getAscent() - 2);
                    }
                    y += sm.getHeight() - 3;
                }
                boolean done = k.completed || (tile.completed && group.size() == 1);
                boolean skipped = groupDone && !done;
                String count = k.requiredQty > 1 ? compact(Math.min(k.approvedQty, k.requiredQty)) + " / " + compact(k.requiredQty) : "";
                int countW = count.isEmpty() ? 0 : sm.stringWidth(count) + 8;
                int tx = x + BOX + 6;
                List<String> text = wrap(safe(k.description), sm, right - tx - countW, 2);
                if (g != null)
                {
                    tick(g, x, y + (sm.getHeight() - BOX) / 2, done, skipped);
                    g.setFont(small);
                    g.setColor(done ? PanelUi.GREEN : skipped ? PanelUi.MUTED : PanelUi.GOLD_SOFT);
                    if (!count.isEmpty()) g.drawString(count, right - sm.stringWidth(count), y + sm.getAscent());
                }
                y = lines(g, text, small, sm, done ? TEXT_DONE : skipped ? PanelUi.MUTED : PanelUi.TEXT, tx, y);
                if (!done && !skipped && k.requiredQty > 1)
                {
                    double got = Math.min(1, (double) k.approvedQty / k.requiredQty);
                    double waiting = Math.min(1 - got, (double) k.pendingQty / k.requiredQty);
                    if (g != null) bar(g, tx, y + 1, right - tx, 3, got, waiting, PanelUi.GOLD_SOFT);
                    y += 5;
                }
                if (k.pendingQty > 0 && !done)
                {
                    String wait = (k.requiredQty > 1 ? "+" + compact(k.pendingQty) + " " : "") + "waiting for review";
                    y = lines(g, wrap(wait, sm, right - tx, 1), small, sm, PanelUi.AMBER, tx, y);
                }
                y += 4;
            }
        }

        // ---- what a click does
        if (g != null)
        {
            g.setColor(PanelUi.INSET_EDGE);
            g.drawLine(x, y + 1, right, y + 1);
            g.setFont(small);
            g.setColor(PanelUi.MUTED);
            g.drawString("Click to open", x, y + 6 + sm.getAscent());
        }
        return y + 6 + sm.getHeight() + PAD - 3;
    }

    private int headerHeight(FontMetrics bm, FontMetrics sm, boolean secret)
    {
        String pts = secret ? "" : BoardOverlay.points(TileInfo.worth(tile));
        int pillW = pts.isEmpty() ? 0 : sm.stringWidth(pts) + 12;
        int lines = wrap(secret ? "Secret tile" : safe(tile.title), bm, W - PAD - (PAD + 3) - (pillW == 0 ? 0 : pillW + 8), 2).size();
        return PAD + lines * bm.getHeight() + 3 + sm.getHeight() + 3 + (secret ? 0 : 4) + 4;
    }

    private static String statusText(TileInfo.State st, List<List<ApiModels.Task>> groups)
    {
        switch (st)
        {
            case SECRET: return "Hidden until it is found";
            case DONE: return "Completed";
            case NEEDS_CHANGES: return "Proof sent back";
            case WAITING: return "Waiting for review";
            default:
        }
        int done = 0;
        for (List<ApiModels.Task> group : groups)
        {
            for (ApiModels.Task k : group)
            {
                if (k.completed)
                {
                    done++;
                    break;
                }
            }
        }
        if (groups.size() <= 1) return st == TileInfo.State.IN_PROGRESS ? "In progress" : "Not started";
        return done + " of " + groups.size() + " tasks done";
    }

    private static Color stateColour(TileInfo.State st)
    {
        switch (st)
        {
            case DONE: return PanelUi.GREEN;
            case NEEDS_CHANGES: return PanelUi.RED;
            case WAITING: return PanelUi.AMBER;
            case SECRET: return PanelUi.GOLD;
            case IN_PROGRESS: return PanelUi.GOLD_SOFT;
            default: return PanelUi.MUTED;
        }
    }

    /** A drawn tick box: green and ticked when done, a dash for an "OR" option that is no longer needed. */
    private static void tick(Graphics2D g, int x, int y, boolean done, boolean skipped)
    {
        g.setColor(done ? new Color(0x1d4a1d) : new Color(0, 0, 0, 120));
        g.fillRoundRect(x, y, BOX - 1, BOX - 1, 3, 3);
        g.setColor(done ? PanelUi.GREEN : skipped ? PanelUi.INSET_EDGE : PanelUi.GOLD_DARK);
        g.drawRoundRect(x, y, BOX - 1, BOX - 1, 3, 3);
        java.awt.Stroke was = g.getStroke();
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (done) g.drawPolyline(new int[] {x + 2, x + BOX / 2 - 1, x + BOX - 3}, new int[] {y + BOX / 2, y + BOX - 3, y + 2}, 3);
        else if (skipped) g.drawLine(x + 3, y + BOX / 2, x + BOX - 4, y + BOX / 2);
        g.setStroke(was);
    }

    /** A thin progress bar: the approved share in its colour, the share still with the reviewers in amber. */
    private static void bar(Graphics2D g, int x, int y, int w, int h, double got, double waiting, Color fill)
    {
        g.setColor(TRACK);
        g.fillRoundRect(x, y, w, h, h, h);
        int gw = (int) Math.round(w * Math.max(0, Math.min(1, got)));
        int ww = (int) Math.round(w * Math.max(0, Math.min(1, waiting)));
        if (ww > 0)
        {
            g.setColor(PanelUi.AMBER);
            g.fillRoundRect(x, y, Math.min(w, gw + ww), h, h, h);
        }
        if (gw > 0)
        {
            g.setColor(fill);
            g.fillRoundRect(x, y, Math.max(h, gw), h, h, h);
        }
    }

    private static int lines(Graphics2D g, List<String> text, Font f, FontMetrics fm, Color c, int x, int y)
    {
        if (g != null)
        {
            g.setFont(f);
            g.setColor(c);
            for (int i = 0; i < text.size(); i++) g.drawString(text.get(i), x, y + fm.getAscent() + i * fm.getHeight());
        }
        return y + Math.max(1, text.size()) * fm.getHeight();
    }

    /** Word wrap to a pixel width; the last allowed line ends in "..." when there is more. */
    static List<String> wrap(String s, FontMetrics fm, int width, int maxLines)
    {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : safe(s).trim().split("\\s+"))
        {
            String tryLine = line.length() == 0 ? word : line + " " + word;
            if (line.length() > 0 && fm.stringWidth(tryLine) > width)
            {
                out.add(line.toString());
                line = new StringBuilder(word);
            }
            else line = new StringBuilder(tryLine);
        }
        if (line.length() > 0) out.add(line.toString());
        if (out.isEmpty()) out.add("");
        boolean cut = out.size() > maxLines;
        while (out.size() > maxLines) out.remove(out.size() - 1);
        for (int i = 0; i < out.size(); i++)
        {
            String l = out.get(i);
            boolean dots = cut && i == out.size() - 1;
            if (!dots && fm.stringWidth(l) <= width) continue;
            while (l.length() > 1 && fm.stringWidth(l + "...") > width) l = l.substring(0, l.length() - 1);
            out.set(i, l + "...");
        }
        return out;
    }

    /** 300, 12,500, 125K, 12.5M: short enough to sit beside the task's name. */
    static String compact(long n)
    {
        if (n >= 1_000_000) return trim(n / 1_000_000.0) + "M";
        if (n >= 100_000) return trim(n / 1_000.0) + "K";
        return String.format("%,d", n);
    }

    private static String trim(double v)
    {
        String s = String.format(java.util.Locale.ROOT, "%.1f", Math.floor(v * 10) / 10);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    private static String safe(String s)
    {
        return s == null ? "" : s;
    }
}
