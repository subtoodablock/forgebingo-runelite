package com.forgebingo.core;

/**
 * Remembers how a raid went so the reward chest's event can say it: team size, and for the Chambers of Xeric the
 * points (owner, 2026-12-03: "calculate how many total points we've done in a raid", for the bingo's dry meter).
 *
 * <p>The plugin feeds it what the game client shows while the player is inside a raid; the chest asks for it when it
 * opens. Only numbers are kept: no names of other players. Team size is the largest party seen during the raid, so a
 * teammate who leaves before the chest still counts. What the game does not show (points in the Theatre of Blood and
 * the Tombs of Amascut) is left out, never guessed.
 */
public final class RaidTracker
{
    public static final String COX = "Chambers of Xeric";
    public static final String TOB = "Theatre of Blood";
    public static final String TOA = "Tombs of Amascut";
    /** a chest opened longer than this after the raid was last seen (ticks) gets no raid details: about five minutes */
    static final int FRESH_TICKS = 500;
    /** no sight of a raid for this long (ticks) means the next sighting is a new raid */
    static final int NEW_RAID_TICKS = 100;

    /** What is sent with the chest, as {@code raid} on the game event. Fields the game does not show stay null. */
    public static final class Info
    {
        /** "cox", "tob" or "toa" */
        public String kind;
        public Integer teamSize;
        /** Chambers of Xeric only */
        public Integer personalPoints;
        /** Chambers of Xeric only: the whole party's points */
        public Integer teamPoints;
        /** Chambers of Xeric only */
        public Boolean challengeMode;
        /** Tombs of Amascut only */
        public Integer raidLevel;
    }

    private static final class Seen
    {
        int tick = Integer.MIN_VALUE / 2;
        int teamSize;
        int personal;
        int team;
        boolean challenge;
        int level;
    }

    private final Seen cox = new Seen();
    private final Seen tob = new Seen();
    private final Seen toa = new Seen();

    private static Seen fresh(Seen s, int tick)
    {
        if (tick - s.tick > NEW_RAID_TICKS)
        {
            s.teamSize = 0;
            s.personal = 0;
            s.team = 0;
            s.challenge = false;
            s.level = 0;
        }
        s.tick = tick;
        return s;
    }

    /** Inside the Chambers of Xeric this tick. */
    public void seeCox(int tick, int partySize, int personalPoints, int teamPoints, boolean challengeMode)
    {
        Seen s = fresh(cox, tick);
        s.teamSize = Math.max(s.teamSize, clamp(partySize, 0, 100));
        // points only go up during a raid, apart from deaths; the chest wants what stands at the end
        s.personal = clamp(personalPoints, 0, 10_000_000);
        s.team = clamp(teamPoints, 0, 100_000_000);
        s.challenge = challengeMode;
    }

    /** Inside the Theatre of Blood this tick, with this many filled party slots. */
    public void seeTob(int tick, int partySize)
    {
        Seen s = fresh(tob, tick);
        s.teamSize = Math.max(s.teamSize, clamp(partySize, 0, 5));
    }

    /** Inside the Tombs of Amascut this tick. */
    public void seeToa(int tick, int partySize, int raidLevel)
    {
        Seen s = fresh(toa, tick);
        s.teamSize = Math.max(s.teamSize, clamp(partySize, 0, 8));
        s.level = Math.max(s.level, clamp(raidLevel, 0, 1000));
    }

    /**
     * The raid details for a chest with this loot-source name, or null when it is not one of the three raids or the
     * raid was not seen recently enough to be sure the numbers belong to this chest.
     */
    public Info forChest(String sourceName, int tick)
    {
        if (sourceName == null)
        {
            return null;
        }
        String n = sourceName.trim();
        Info out = new Info();
        if (COX.equalsIgnoreCase(n) && recent(cox, tick))
        {
            out.kind = "cox";
            out.teamSize = positive(cox.teamSize);
            out.personalPoints = cox.personal;
            out.teamPoints = Math.max(cox.team, cox.personal);
            out.challengeMode = cox.challenge;
            return out;
        }
        if (TOB.equalsIgnoreCase(n) && recent(tob, tick))
        {
            out.kind = "tob";
            out.teamSize = positive(tob.teamSize);
            return out;
        }
        if (TOA.equalsIgnoreCase(n) && recent(toa, tick))
        {
            out.kind = "toa";
            out.teamSize = positive(toa.teamSize);
            out.raidLevel = toa.level;
            return out;
        }
        return null;
    }

    private static boolean recent(Seen s, int tick)
    {
        return tick >= s.tick && tick - s.tick <= FRESH_TICKS;
    }

    private static Integer positive(int n)
    {
        return n > 0 ? n : null;
    }

    private static int clamp(int v, int lo, int hi)
    {
        return Math.max(lo, Math.min(hi, v));
    }
}
