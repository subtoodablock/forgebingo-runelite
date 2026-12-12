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
        System.out.println("Wrote tile tips to " + out.getAbsolutePath());
        System.exit(0);
    }
}
