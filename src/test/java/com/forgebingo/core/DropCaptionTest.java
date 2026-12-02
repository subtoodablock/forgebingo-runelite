package com.forgebingo.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class DropCaptionTest
{
    @Test
    public void namesTheItems()
    {
        assertEquals("Abyssal whip", DropCaption.items(Collections.singletonList("Abyssal whip"), Collections.singletonList(1)));
        assertEquals("1,200 x Death rune", DropCaption.items(Collections.singletonList("Death rune"), Collections.singletonList(1200)));
        assertEquals("Guthan's helm, Karil's coif", DropCaption.items(Arrays.asList("Guthan's helm", "Karil's coif"), Arrays.asList(1, 1)));
        // two long names, or three and more: the first and how many others (the card shows a picture of each)
        assertEquals("Dharok's platelegs +1 more", DropCaption.items(Arrays.asList("Dharok's platelegs", "Ahrim's robetop of doom"), null));
        assertEquals("Guthan's helm +2 more", DropCaption.items(Arrays.asList("Guthan's helm", "Karil's coif", "Verac's flail"), null));
        assertNull(DropCaption.items(Collections.emptyList(), null));
        assertNull(DropCaption.items(null, null));
    }

    @Test
    public void headlineAndWhereItCameFrom()
    {
        assertEquals("Abyssal whip", DropCaption.headline(GameEvent.NPC, "Abyssal demon", "Abyssal whip"));
        assertEquals("from Abyssal demon", DropCaption.from(GameEvent.NPC, "Abyssal demon", "Abyssal whip"));
        assertEquals("from a clue (elite)", DropCaption.from(GameEvent.CLUE, "elite", "Ranger boots"));
        // no board item: a pet, a kill count or a finished raid is named itself, and nothing is "from" it
        assertEquals("Pet kraken", DropCaption.headline(GameEvent.PET, "Pet kraken", null));
        assertEquals("Zulrah", DropCaption.headline(GameEvent.KC, " Zulrah ", ""));
        assertEquals("Theatre of Blood", DropCaption.headline(GameEvent.RAID_CHEST, "Theatre of Blood", null));
        assertNull(DropCaption.from(GameEvent.KC, "Zulrah", null));
        assertNull(DropCaption.headline(GameEvent.NPC, "Goblin", null));
        assertNull(DropCaption.headline(GameEvent.PET, null, null));
        assertNull(DropCaption.from(GameEvent.COLLECTION_LOG, "Zulrah", "Tanzanite fang"));
    }
}
