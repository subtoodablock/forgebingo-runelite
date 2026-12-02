package com.forgebingo.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import org.junit.Test;

public class DropMarkerTest
{
    private static GameEvent drop(int... ids)
    {
        GameEvent ev = new GameEvent();
        ev.items = new ArrayList<>();
        for (int id : ids)
        {
            GameEvent.Item it = new GameEvent.Item();
            it.itemId = id;
            it.quantity = 1;
            ev.items.add(it);
        }
        return ev;
    }

    @Test
    public void onlyItemsTheBoardAsksForAreRinged()
    {
        ApiModels.BoardResponse board = new ApiModels.BoardResponse();
        ApiModels.Tile tile = new ApiModels.Tile();
        ApiModels.Task task = new ApiModels.Task();
        task.itemIds = new ArrayList<>(Arrays.asList(4151, 11235));
        tile.tasks = new ArrayList<>(Collections.singletonList(task));
        board.tiles = new ArrayList<>(Collections.singletonList(tile));
        board.hiddenItemIds = new ArrayList<>(Collections.singletonList(12073));

        Set<Integer> w = DropMarker.wanted(drop(526, 4151, 12073), board);
        assertEquals(2, w.size());
        assertTrue(w.contains(4151) && w.contains(12073));
        assertTrue(DropMarker.wanted(drop(526, 995), board).isEmpty());
        assertTrue(DropMarker.wanted(drop(4151), null).isEmpty());
    }

    @Test
    public void ringFollowsTheWindowScale()
    {
        Rectangle tile = new Rectangle(100, 200, 60, 30);
        Rectangle same = DropMarker.scaled(tile, 1, 1, 800, 600);
        assertNotNull(same);
        assertEquals(130, same.getCenterX(), 1.5);
        assertEquals(215, same.getCenterY(), 1.5);
        Rectangle doubled = DropMarker.scaled(tile, 2, 2, 1600, 1200);
        assertEquals(260, doubled.getCenterX(), 1.5);
        assertEquals(430, doubled.getCenterY(), 1.5);
        // a far-away, tiny tile still gets a ring big enough to see
        Rectangle tiny = DropMarker.scaled(new Rectangle(400, 100, 6, 3), 1, 1, 800, 600);
        assertTrue(tiny.width >= 46 && tiny.height >= 34);
        // off the picture, or a scale that makes no sense: nothing
        assertNull(DropMarker.scaled(new Rectangle(5000, 5000, 60, 30), 1, 1, 800, 600));
        assertNull(DropMarker.scaled(tile, 0, 1, 800, 600));
        assertNull(DropMarker.scaled(tile, 20, 20, 800, 600));
    }

    @Test
    public void drawsARingAndLeavesTheMiddleAlone()
    {
        BufferedImage img = new BufferedImage(300, 200, BufferedImage.TYPE_INT_RGB);
        int before = img.getRGB(150, 100);
        DropMarker.mark(img, Collections.singletonList(new Rectangle(100, 70, 100, 60)));
        assertEquals(before, img.getRGB(150, 100));
        assertNotEquals(before, img.getRGB(100, 100)); // left edge of the ring
        DropMarker.mark(img, null); // nothing to draw: no error
    }
}
