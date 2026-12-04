package com.forgebingo.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RaidTrackerTest
{
    @Test
    public void aChambersChestCarriesPointsAndTheLargestTeamSeen()
    {
        RaidTracker t = new RaidTracker();
        t.seeCox(100, 3, 1_000, 2_500, false);
        t.seeCox(150, 2, 31_000, 84_000, false); // a teammate left; points went up
        RaidTracker.Info i = t.forChest("Chambers of Xeric", 155);
        assertNotNull(i);
        assertEquals("cox", i.kind);
        assertEquals(Integer.valueOf(3), i.teamSize);
        assertEquals(Integer.valueOf(31_000), i.personalPoints);
        assertEquals(Integer.valueOf(84_000), i.teamPoints);
        assertEquals(Boolean.FALSE, i.challengeMode);
        assertNull(i.raidLevel);
    }

    @Test
    public void aSoloRaidNeverReportsLessTeamPointsThanYourOwn()
    {
        RaidTracker t = new RaidTracker();
        t.seeCox(10, 1, 28_000, 0, true);
        RaidTracker.Info i = t.forChest("chambers of xeric", 12);
        assertEquals(Integer.valueOf(28_000), i.teamPoints);
        assertEquals(Boolean.TRUE, i.challengeMode);
    }

    @Test
    public void theatreAndTombsCarryTeamSizeAndLevelButNoPoints()
    {
        RaidTracker t = new RaidTracker();
        t.seeTob(50, 4);
        t.seeToa(60, 2, 350);
        RaidTracker.Info tob = t.forChest("Theatre of Blood", 70);
        assertEquals("tob", tob.kind);
        assertEquals(Integer.valueOf(4), tob.teamSize);
        assertNull(tob.personalPoints);
        assertNull(tob.teamPoints);
        RaidTracker.Info toa = t.forChest("Tombs of Amascut", 70);
        assertEquals("toa", toa.kind);
        assertEquals(Integer.valueOf(2), toa.teamSize);
        assertEquals(Integer.valueOf(350), toa.raidLevel);
        assertNull(toa.teamPoints);
    }

    @Test
    public void otherChestsAndStaleRaidsGetNothing()
    {
        RaidTracker t = new RaidTracker();
        t.seeCox(100, 3, 1_000, 2_500, false);
        assertNull(t.forChest("Barrows", 101));
        assertNull(t.forChest(null, 101));
        assertNull("no Theatre was seen", t.forChest("Theatre of Blood", 101));
        assertNull("too long after the raid", t.forChest("Chambers of Xeric", 100 + RaidTracker.FRESH_TICKS + 1));
    }

    @Test
    public void aNewRaidStartsFromNothing()
    {
        RaidTracker t = new RaidTracker();
        t.seeCox(100, 5, 40_000, 200_000, true);
        t.seeCox(100 + RaidTracker.NEW_RAID_TICKS + 50, 2, 500, 900, false);
        RaidTracker.Info i = t.forChest("Chambers of Xeric", 100 + RaidTracker.NEW_RAID_TICKS + 51);
        assertEquals(Integer.valueOf(2), i.teamSize);
        assertEquals(Integer.valueOf(500), i.personalPoints);
        assertEquals(Boolean.FALSE, i.challengeMode);
    }

    @Test
    public void wildNumbersAreClamped()
    {
        RaidTracker t = new RaidTracker();
        t.seeCox(1, 5000, -5, Integer.MAX_VALUE, false);
        RaidTracker.Info i = t.forChest("Chambers of Xeric", 2);
        assertTrue(i.teamSize <= 100);
        assertEquals(Integer.valueOf(0), i.personalPoints);
        assertTrue(i.teamPoints <= 100_000_000);
    }
}
