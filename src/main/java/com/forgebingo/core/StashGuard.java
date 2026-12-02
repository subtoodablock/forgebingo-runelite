package com.forgebingo.core;

import java.util.Locale;

/**
 * STASH units (the clue-scroll gear stores built around the world) hand a player's own gear back straight into the
 * backpack. They are not item containers, so nothing else tells that apart from a reward (owner, 2026-12-01: Blue
 * moon gear and a Sunfire fanatic piece taken out of a STASH unit were reported as rewards). Pure Java so it is
 * unit-tested without RuneLite.
 */
public final class StashGuard
{
    /** how long after a click on a STASH unit nothing counts (the player may still be walking to it): about a minute */
    public static final int CLICK_TICKS = 100;
    /** how long after a STASH unit's own chat line nothing counts */
    public static final int MESSAGE_TICKS = 5;

    private StashGuard()
    {
    }

    /**
     * true for a STASH unit's object id: the ids the game places in the world (28958 to 29060 and the later
     * additions) and the forms they show as once built (bush, hole, rock, crate of each clue tier).
     */
    public static boolean isStashObject(int id)
    {
        if (id >= 28958 && id <= 29060) return true;
        if (id >= 28933 && id <= 28957) return true;
        if (id >= 15943 && id <= 15945) return true;
        if (id >= 16014 && id <= 16024) return true;
        switch (id)
        {
            case 6657:
            case 29718:
            case 34647:
            case 34736:
            case 34737:
            case 34738:
            case 34953:
            case 41758:
            case 50738:
            case 50739:
            case 50740:
            case 54275:
            case 55403:
            case 55404:
                return true;
            default:
                return false;
        }
    }

    /** true when a menu target or a game message names a STASH unit ("STASH (hard)", "... from the STASH unit.") */
    public static boolean namesStash(String text)
    {
        if (text == null) return false;
        String t = text.toLowerCase(Locale.ROOT);
        int at = t.indexOf("stash");
        while (at >= 0)
        {
            boolean startsWord = at == 0 || !Character.isLetter(t.charAt(at - 1));
            int end = at + 5;
            boolean endsWord = end >= t.length() || !Character.isLetter(t.charAt(end));
            if (startsWord && endsWord) return true;
            at = t.indexOf("stash", at + 1);
        }
        return false;
    }
}
