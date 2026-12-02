package com.forgebingo;

import java.awt.Color;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(ForgeBingoConfig.GROUP)
public interface ForgeBingoConfig extends Config
{
    String GROUP = "forgebingo";
    /**
     * The live ForgeBingo plugin API (later the front domain, e.g.
     * https://api.forgebingo.com/v1 base, once it exists). Players never need to change it.
     */
    String DEFAULT_BASE_URL = "https://bkdhejyrltialyqjjnko.supabase.co/functions/v1/plugin-api";

    @ConfigSection(name = "Connection", description = "Server and key", position = 0)
    String connection = "connection";

    @ConfigSection(name = "Events to send", description = "Which in-game events are reported", position = 1)
    String events = "events";

    @ConfigItem(
        keyName = "apiBaseUrl",
        name = "API base URL",
        description = "ForgeBingo plugin API address. Must be https (http only for localhost). Leave as default unless your organizer told you otherwise.",
        warning = "This sends your API key, RuneScape name, account hash, drops, collection log, pets, kill counts and levels to the server you enter. Only use an address you trust.",
        section = connection,
        position = 0
    )
    default String apiBaseUrl()
    {
        return DEFAULT_BASE_URL;
    }

    @ConfigItem(
        keyName = "apiKey",
        name = "API key",
        description = "Create a key on the ForgeBingo website (Account settings).",
        secret = true,
        section = connection,
        position = 1
    )
    default String apiKey()
    {
        return "";
    }

    @ConfigItem(
        keyName = "sendNpcLoot", name = "NPC drops", description = "Report monster drops",
        section = events, position = 0)
    default boolean sendNpcLoot()
    {
        return true;
    }

    @ConfigItem(
        keyName = "sendChestLoot", name = "Raids, chests and clues",
        description = "Report raid/Barrows/minigame rewards and clue caskets. Needs the core Loot Tracker plugin enabled.",
        section = events, position = 1)
    default boolean sendChestLoot()
    {
        return true;
    }

    @ConfigItem(
        keyName = "sendCollectionLog", name = "Collection log slots",
        description = "Report new collection log entries. Needs the in-game 'Collection log - New addition notification' setting on.",
        section = events, position = 2)
    default boolean sendCollectionLog()
    {
        return true;
    }

    @ConfigItem(keyName = "sendPets", name = "Pets", description = "Report pet drops",
        section = events, position = 3)
    default boolean sendPets()
    {
        return true;
    }

    @ConfigItem(keyName = "sendKc", name = "Kill counts", description = "Report kill/completion counts shown in chat",
        section = events, position = 4)
    default boolean sendKc()
    {
        return true;
    }

    /**
     * Level-ups as bingo progress: hidden and off for now (owner, 2026-11-22: not a good way to track). Built and kept
     * (with its proof picture); a new key so players who had the old "Level-ups" box ticked stop sending too.
     */
    @ConfigItem(keyName = "sendLevelUps", name = "", description = "", hidden = true)
    default boolean sendLevels()
    {
        return false;
    }

    // Restored 2026-11-22 at the RuneLite reviewer's request: players who turned proof screenshots off keep that
    // choice (same key, so their saved setting still applies). Off: no automatic proof screenshots are taken or sent;
    // the side panel's "Send screenshot" button still works because the player presses it themselves.
    @ConfigItem(
        keyName = "screenshotOnMatch",
        name = "Screenshot on matched drop",
        description = "After the server confirms a drop counts for your team, upload a game-window screenshot as proof. On by default.",
        warning = "Screenshots of your game window (which may show chat) are sent to the ForgeBingo server, only after a drop is confirmed as counting.",
        position = 2
    )
    default boolean screenshotOnMatch()
    {
        return true;
    }

    @ConfigItem(
        keyName = "screenshotSidebar",
        name = "Include sidebar in screenshots",
        description = "Proof screenshots show the whole RuneLite window (game, sidebar and the ForgeBingo panel) while the ForgeBingo panel is open in the sidebar. Other plugin panels are never captured. Organizers and reviewers of your event can see these screenshots. On by default; turn off to send the game picture only.",
        position = 3
    )
    // on by default (owner, 2026-11-14); the confirm-before-turning-on prompt went with it
    default boolean screenshotSidebar()
    {
        return true;
    }

    @ConfigItem(
        keyName = "markDrops",
        name = "Ring drops on the ground",
        description = "Draws a gold ring round a drop lying on the ground in its proof screenshot, so it is easy to find. Only the picture is marked; nothing is drawn in your game.",
        position = 4
    )
    default boolean markDrops()
    {
        return false; // off until it has been checked in the game (stretched and GPU modes)
    }

    @ConfigItem(
        keyName = "screenshotKey",
        name = "Screenshot key",
        description = "Takes a screenshot now and sends it as proof for the tile you marked as working on in the ForgeBingo panel. Not set by default.",
        position = 5
    )
    default Keybind screenshotKey()
    {
        return Keybind.NOT_SET;
    }

    /** A server address other than the ForgeBingo one that the player approved in the warning dialog. */
    @ConfigItem(keyName = "trustedApiHost", name = "", description = "", hidden = true)
    default String trustedApiHost()
    {
        return "";
    }

    @ConfigItem(keyName = "effects", name = "Celebrations", description = "Fireworks and banners over the game when a tile, a line or the whole board is finished (same as the website)",
        position = 4)
    default boolean effects()
    {
        return true;
    }

    @ConfigItem(keyName = "chatNotices", name = "Chat notices", description = "Show a game message when an event counts or is dropped",
        position = 5)
    default boolean chatNotices()
    {
        return true;
    }

    @ConfigItem(keyName = "chatColor", name = "Chat text colour", description = "Colour of ForgeBingo's game messages",
        position = 6)
    default Color chatColor()
    {
        return DEFAULT_CHAT_COLOR;
    }

    Color DEFAULT_CHAT_COLOR = new Color(0x0dc10d);

    /** How much moves in the side panel (owner, 2026-11-14). */
    enum PanelEffects
    {
        FULL("Effects: Full"),
        CALM("Effects: Calm"),
        OFF("Effects: Off");

        private final String label;

        PanelEffects(String label)
        {
            this.label = label;
        }

        @Override
        public String toString()
        {
            return label;
        }
    }

    enum PanelFont
    {
        CLEAN("Clean"),
        RUNESCAPE("RuneScape");

        private final String label;

        PanelFont(String label)
        {
            this.label = label;
        }

        @Override
        public String toString()
        {
            return label;
        }
    }

    @ConfigItem(keyName = "womUpdateOnLogout", name = "Update Wise Old Man on logout",
        description = "When you log out or hop worlds, ask ForgeBingo to refresh your Wise Old Man stats for bingos that track them (XP, boss KC, EHP/EHB tiles)",
        position = 8)
    default boolean womUpdateOnLogout()
    {
        return true;
    }

    @ConfigItem(keyName = "panelTheme", name = "Theme",
        description = "The plugin's look: its colours, the little creatures that wander over the side panel and what falls down it. Classic is the original stone and gold with imps.",
        position = 5)
    default PanelTheme panelTheme()
    {
        return PanelTheme.CLASSIC;
    }

    @ConfigItem(keyName = "panelEffects", name = "Theme effects",
        description = "Full: everything the theme has. Calm: the creatures and still decorations only, drawn at half speed (lighter on a slow PC). Off: the theme's colours and nothing else.",
        position = 5)
    default PanelEffects panelEffects()
    {
        return PanelEffects.FULL;
    }

    @ConfigItem(keyName = "panelFont", name = "Side panel font",
        description = "Clean: smooth, easy-to-read text. RuneScape: the game's own pixel font.",
        position = 6)
    default PanelFont panelFont()
    {
        return PanelFont.CLEAN;
    }

    @ConfigItem(keyName = "panelAnimations", name = "Side panel animations",
        description = "Gentle motion in the side panel: bars that fill, cards that fade in, a soft glow on the open tile",
        position = 6)
    default boolean panelAnimations()
    {
        return true;
    }

    @ConfigItem(keyName = "panelImps", name = "Side panel imps",
        description = "Little imps wander over the side panel, like on the website. Click one to make it jump.",
        position = 6)
    default boolean panelImps()
    {
        return true;
    }

    @ConfigItem(keyName = "panelRain", name = "Side panel item rain",
        description = "Now and then a famous drop falls down the side panel. Catch one with your mouse and let it go.",
        position = 6)
    default boolean panelRain()
    {
        return true;
    }

    @ConfigItem(
        keyName = "sendPlayTime", name = "Time logged in",
        description = "Report how long each of your accounts is logged in, for the bingo's stats page.",
        section = events, position = 9)
    default boolean sendPlayTime()
    {
        return true;
    }

    @ConfigSection(name = "Board overlay", description = "The bingo board drawn over the game", position = 7)
    String boardOverlay = "boardOverlay";

    @ConfigItem(keyName = "boardOverlayKey", name = "Show board on screen",
        description = "Opens or closes the bingo board over the game. Click a tile to see it bigger; click off the board or press Esc to close.",
        section = boardOverlay, position = 0)
    default Keybind boardOverlayKey()
    {
        return new Keybind(KeyEvent.VK_B, InputEvent.CTRL_DOWN_MASK);
    }

    @ConfigItem(keyName = "boardOverlayCloseOnHit", name = "Close when attacked",
        description = "Close the board overlay as soon as you take damage",
        section = boardOverlay, position = 1)
    default boolean boardOverlayCloseOnHit()
    {
        return true;
    }

    @ConfigItem(keyName = "boardOverlayAnimations", name = "Overlay animations",
        description = "Fade the board in and out and pop tiles open. Turn off to reduce motion.",
        section = boardOverlay, position = 2)
    default boolean boardOverlayAnimations()
    {
        return true;
    }

    /** Tile ids this player marked "I'm working on this" in the side panel (comma separated, at most 10). */
    @ConfigItem(keyName = "workingOn", name = "", description = "", hidden = true)
    default String workingOn()
    {
        return "";
    }

    /** Combat Achievement tasks as bingo tasks (owner, 2026-11-11): built, kept hidden and off until the server is ready. */
    @ConfigItem(keyName = "sendCombatTasks", name = "", description = "", hidden = true)
    default boolean sendCombatTasks()
    {
        return false;
    }

    /** The side panel's connection details are folded away. */
    @ConfigItem(keyName = "panelHeaderCollapsed", name = "", description = "", hidden = true)
    default boolean panelHeaderCollapsed()
    {
        return false;
    }

    @ConfigItem(keyName = "activeBoardId", name = "", description = "", hidden = true)
    default String activeBoardId()
    {
        return "";
    }
}
