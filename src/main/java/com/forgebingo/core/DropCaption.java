package com.forgebingo.core;

import java.util.List;

/**
 * The words on a proof picture's card (owner, 2026-12-02): what dropped, and what it came from. Pure Java so it is
 * unit-tested without RuneLite.
 */
public final class DropCaption
{
    /** two item names are written out only when together they stay this short */
    static final int PAIR_MAX = 34;

    private DropCaption()
    {
    }

    /** "3 x Dragon bones", or just the name for one */
    static String one(String name, int qty)
    {
        return qty > 1 ? String.format("%,d x %s", qty, name) : name;
    }

    /**
     * The headline for the board items of a drop, most important first: "Abyssal whip", "Guthan's helm, Karil's coif",
     * or "Guthan's helm +2 more" (the card shows a picture of each). Null when there are none.
     */
    public static String items(List<String> names, List<Integer> qtys)
    {
        if (names == null || names.isEmpty()) return null;
        String first = one(names.get(0), qty(qtys, 0));
        if (names.size() == 1) return first;
        if (names.size() == 2)
        {
            String both = first + ", " + one(names.get(1), qty(qtys, 1));
            if (both.length() <= PAIR_MAX) return both;
        }
        return first + " +" + (names.size() - 1) + " more";
    }

    private static int qty(List<Integer> qtys, int i)
    {
        return qtys == null || i >= qtys.size() || qtys.get(i) == null ? 1 : qtys.get(i);
    }

    /**
     * The headline of a card: the board items when the drop has any, else the pet or the boss the event names (a pet,
     * a kill count, a raid that counted by being finished). Null when there is nothing to name.
     */
    public static String headline(String sourceType, String sourceName, String items)
    {
        if (items != null && !items.isEmpty()) return items;
        String src = sourceName == null ? "" : sourceName.trim();
        if (src.isEmpty()) return null;
        if (GameEvent.PET.equals(sourceType) || GameEvent.KC.equals(sourceType) || GameEvent.RAID_CHEST.equals(sourceType)) return src;
        return null;
    }

    /** "from Abyssal demon" under an item headline; null when the headline already is the source, or there is none. */
    public static String from(String sourceType, String sourceName, String items)
    {
        if (items == null || items.isEmpty()) return null;
        String src = sourceName == null ? "" : sourceName.trim();
        if (src.isEmpty() || GameEvent.COLLECTION_LOG.equals(sourceType)) return null;
        if (GameEvent.CLUE.equals(sourceType)) return "from a clue (" + src + ")";
        return "from " + src;
    }
}
