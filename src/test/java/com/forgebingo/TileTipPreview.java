package com.forgebingo;

import com.forgebingo.core.ApiModels;
import com.google.gson.Gson;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

/**
 * Draws the board's hover cards (TileTip) to a PNG without starting RuneLite: one of each kind, in both font
 * settings. Not a test; run its main with the test classpath and an output folder as the only argument.
 */
public class TileTipPreview
{
    private static final String TILES = "["
        + "{'id':'a','title':'Down to Earth','points':6,'completionMode':'all','completed':false,'tasks':["
        + "{'id':'a1','description':'300 Giant Mole Kills','requiredQty':300,'approvedQty':300,'completed':true,'points':1.5},"
        + "{'id':'a2','description':'Baby Mole','requiredQty':1,'approvedQty':0,'completed':false,'points':1.5},"
        + "{'id':'a3','description':'Bandos Uniques','requiredQty':5,'approvedQty':5,'completed':true,'points':1.5},"
        + "{'id':'a4','description':'3 Grotesque Guardians uniques','requiredQty':3,'approvedQty':3,'completed':true,'points':1.5}]},"
        + "{'id':'b','title':'Any 3 Corporeal Beast uniques from the cave','points':3,'completionMode':'all','completed':false,'tasks':["
        + "{'id':'b1','description':'Corp uniques','requiredQty':3,'approvedQty':1,'pendingQty':1,'completed':false}]},"
        + "{'id':'c','title':'12.5M XP','points':2,'completionMode':'all','completed':false,'tasks':["
        + "{'id':'c1','description':'Gain 12.5M XP in any skill','requiredQty':12500000,'approvedQty':4200000,'completed':false}]},"
        + "{'id':'d','title':'Raid purple','points':4,'completionMode':'all','completed':false,'tasks':["
        + "{'id':'d1','description':'Any Chambers of Xeric unique','requiredQty':1,'approvedQty':0,'completed':false,'group':1},"
        + "{'id':'d2','description':'Any Theatre of Blood unique','requiredQty':1,'approvedQty':1,'completed':true,'group':1},"
        + "{'id':'d3','description':'50 raids completed','requiredQty':50,'approvedQty':12,'completed':false,'rejectedReason':'The keyword is missing from the screenshot'}]},"
        + "{'id':'e','title':'Fighter torso','points':1,'completionMode':'all','completed':true,'tasks':["
        + "{'id':'e1','description':'Fighter torso','requiredQty':1,'approvedQty':1,'completed':true}]},"
        + "{'id':'f','title':'?','secret':true,'description':'Something lurks in the swamp.','points':1,'completionMode':'all','completed':false,'tasks':[]},"
        + "{'id':'g','title':'Free space','points':1,'completionMode':'all','completed':true,'tasks':[]}"
        + "]";

    /** the fullest tile on the live site (2026-12-12): five tasks, descriptions up to 80 letters, a 69-letter name */
    private static final String FULLEST = "{'id':'z','title':'The longest tile name on the site runs to about sixty nine letters','points':12.5,'completionMode':'all','completed':false,'tasks':["
        + "{'id':'z1','description':'Any one unique drop from the Chambers of Xeric, challenge mode counts as well','requiredQty':1,'approvedQty':1,'completed':true},"
        + "{'id':'z2','description':'Two thousand five hundred kills of anything in the God Wars Dungeon as a team','requiredQty':2500,'approvedQty':1310,'pendingQty':200,'completed':false},"
        + "{'id':'z3','description':'A pet from any boss, skilling pets and the chompy chick do not count for this one','requiredQty':1,'approvedQty':0,'completed':false},"
        + "{'id':'z4','description':'Gain twelve and a half million experience in one single combat skill of your choice','requiredQty':12500000,'approvedQty':4200000,'completed':false},"
        + "{'id':'z5','description':'Five Barrows uniques, one from each of five different brothers, duplicates are out','requiredQty':5,'approvedQty':2,'completed':false}]}";

    /** The card where it really appears: over the side panel, just below the mouse, on a typical and on the fullest tile. */
    private static void inPlace(File out) throws Exception
    {
        ForgeBingoPanel.usePixelFonts(false);
        PanelUi.animations = false;
        ForgeBingoPanel panel = new ForgeBingoPanel(new PanelPreview.Fake(), null);
        ApiModels.BoardResponse board = new Gson().fromJson(PanelPreview.BOARD, ApiModels.BoardResponse.class);
        ApiModels.BoardSummary summary = new ApiModels.BoardSummary();
        summary.teamBoardId = "b1";
        summary.eventName = "BINGIOOOOO";
        summary.teamName = "Team 1";
        panel.setBoards(java.util.Arrays.asList(summary), "b1");
        panel.setBoard(board, null, null);
        javax.swing.JFrame frame = new javax.swing.JFrame();
        frame.setUndecorated(true);
        frame.getContentPane().add(panel);
        frame.pack();
        int pw = net.runelite.client.ui.PluginPanel.PANEL_WIDTH;
        int ph = 1060;
        frame.setSize(pw, ph);
        frame.validate();
        java.util.List<PanelUi.TileCell> cells = new java.util.ArrayList<>();
        collect(frame.getContentPane(), cells);
        ApiModels.Tile[] tiles = new Gson().fromJson(TILES, ApiModels.Tile[].class);
        ApiModels.Tile[] shown = {tiles[0], new Gson().fromJson(FULLEST, ApiModels.Tile.class)};
        int game = 300; // a strip of the game window to the left of the panel
        BufferedImage img = new BufferedImage((game + pw + 16) * shown.length, ph, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        for (int i = 0; i < shown.length; i++)
        {
            int ox = i * (game + pw + 16);
            g.setColor(new Color(0x1a2a1c));
            g.fillRect(ox, 0, game, ph);
            g.translate(ox + game, 0);
            frame.getContentPane().paint(g);
            g.translate(-(ox + game), 0);
            // the mouse rests on the middle tile of the top row; Swing puts the card 20 px below it and keeps it on screen
            PanelUi.TileCell cell = cells.get(Math.min(1, cells.size() - 1));
            java.awt.Point at = SwingUtilities.convertPoint(cell, cell.getWidth() / 2, cell.getHeight() / 2, frame.getContentPane());
            TileTip tip = new TileTip(shown[i], cell);
            Dimension d = tip.getPreferredSize();
            tip.setSize(d);
            int tx = Math.min(ox + game + at.x, ox + game + pw - d.width);
            int ty = at.y + 20;
            g.translate(tx, ty);
            tip.paint(g);
            g.translate(-tx, -ty);
            g.setColor(Color.WHITE);
            g.fillPolygon(new int[] {ox + game + at.x, ox + game + at.x, ox + game + at.x + 8}, new int[] {at.y, at.y + 12, at.y + 8}, 3);
            System.out.println("card " + i + ": " + d.width + " x " + d.height + " px, panel " + pw + " x " + ph);
        }
        g.dispose();
        ImageIO.write(img, "png", new File(out, "tile-tip-in-place.png"));
        frame.dispose();
    }

    private static void collect(java.awt.Container c, java.util.List<PanelUi.TileCell> out)
    {
        for (java.awt.Component k : c.getComponents())
        {
            if (k instanceof PanelUi.TileCell) out.add((PanelUi.TileCell) k);
            if (k instanceof java.awt.Container) collect((java.awt.Container) k, out);
        }
    }

    public static void main(String[] args) throws Exception
    {
        File out = new File(args.length > 0 ? args[0] : "build/preview");
        out.mkdirs();
        SwingUtilities.invokeAndWait(() -> {
            try
            {
                ApiModels.Tile[] tiles = new Gson().fromJson(TILES, ApiModels.Tile[].class);
                for (boolean pixel : new boolean[] {false, true})
                {
                    ForgeBingoPanel.usePixelFonts(pixel);
                    TileTip[] tips = new TileTip[tiles.length];
                    int w = 12;
                    int h = 0;
                    for (int i = 0; i < tiles.length; i++)
                    {
                        tips[i] = new TileTip(tiles[i], new JLabel());
                        Dimension d = tips[i].getPreferredSize();
                        tips[i].setSize(d);
                        w += d.width + 12;
                        h = Math.max(h, d.height);
                    }
                    BufferedImage img = new BufferedImage(w, h + 24, BufferedImage.TYPE_INT_RGB);
                    Graphics2D g = img.createGraphics();
                    g.setColor(new Color(0x282420));
                    g.fillRect(0, 0, img.getWidth(), img.getHeight());
                    int x = 12;
                    for (TileTip t : tips)
                    {
                        g.translate(x, 12);
                        t.paint(g);
                        g.translate(-x, -12);
                        x += t.getWidth() + 12;
                    }
                    g.dispose();
                    ImageIO.write(img, "png", new File(out, pixel ? "tile-tips-pixel.png" : "tile-tips-clean.png"));
                }
            }
            catch (Exception e)
            {
                throw new RuntimeException(e);
            }
        });
        SwingUtilities.invokeAndWait(() -> {
            try
            {
                inPlace(out);
            }
            catch (Exception e)
            {
                throw new RuntimeException(e);
            }
        });
        System.out.println("Wrote tile tips to " + out.getAbsolutePath());
        System.exit(0);
    }
}
