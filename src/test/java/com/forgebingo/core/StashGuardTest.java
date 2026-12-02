package com.forgebingo.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class StashGuardTest
{
    @Test
    public void knowsStashUnitObjects()
    {
        assertTrue(StashGuard.isStashObject(28958));
        assertTrue(StashGuard.isStashObject(29060));
        assertTrue(StashGuard.isStashObject(55404));
        assertTrue(StashGuard.isStashObject(28947)); // a built rock (elite)
        assertTrue(StashGuard.isStashObject(15943));
        assertFalse(StashGuard.isStashObject(29061));
        assertFalse(StashGuard.isStashObject(10355)); // a bank booth
        assertFalse(StashGuard.isStashObject(0));
    }

    @Test
    public void readsStashInNamesAndMessages()
    {
        assertTrue(StashGuard.namesStash("STASH (hard)"));
        assertTrue(StashGuard.namesStash("You withdraw your items from the STASH unit."));
        assertTrue(StashGuard.namesStash("stash unit"));
        assertFalse(StashGuard.namesStash("Moustache"));
        assertFalse(StashGuard.namesStash("stashed"));
        assertFalse(StashGuard.namesStash(null));
        assertFalse(StashGuard.namesStash("Bank chest"));
    }

    /** Gear handed back by a STASH unit is treated like a reclaim: it never counts as a reward. */
    @Test
    public void gearFromAStashUnitIsNotAReward()
    {
        ActivityWatcher w = new ActivityWatcher();
        // click on the unit at tick 100, items arrive at tick 103
        for (int t = 100; t <= 103; t++) w.onReclaim(t);
        w.onInventoryAdded(29019, 1, 103); // Blue moon helm
        w.onInventoryAdded(28933, 1, 103); // Sunfire fanatic helm
        assertTrue(w.flush(104, false, 1_000L).isEmpty());

        // a real reward much later still counts
        w.onInventoryAdded(29019, 1, 400);
        List<ActivityWatcher.Drop> drops = w.flush(401, false, 2_000L);
        assertEquals(1, drops.size());
        assertEquals("Moons of Peril", drops.get(0).activity);
    }
}
