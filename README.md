# ForgeBingo

Clan bingo tracking for [ForgeBingo](https://forgebingo.vercel.app) events. Your drops, raid and clue loot, pets and kill
counts count for your team automatically, so you don't have to screenshot everything. Your team's board
shows in a sidebar panel and, with **Ctrl+B**, on top of the game.

## Getting started

1. Join your team on the website with the invite link your organizer sent you.
2. On your team board, click **ForgeBingo plugin: make your API key** and copy the key (shown once).
   One key covers every bingo you play with a ForgeBingo account.
3. In RuneLite, open the ForgeBingo settings and paste the key into **API key**. Leave **API base URL** as it is.
4. Open the ForgeBingo panel and click **Refresh**. Your bingo, team and board appear.

## What it tracks

| In game | How |
| --- | --- |
| Monster drops | RuneLite's loot events (the drop counts when it lands, you don't have to pick it up) |
| Raid, Barrows, minigame and clue rewards | RuneLite's loot tracker events |
| Pickpocketing | only when the loot holds an item on your board |
| Collection log slots, pets | the game's chat messages |
| Kill and completion counts, clue completions | the game's chat messages |
| Reward-shop buys and opened containers (activity uniques) | new items in your backpack, except trades, bank withdrawals, Grand Exchange collects, ground pickups and anything in the Wilderness or on PvP worlds |

The ForgeBingo server decides what counts for your board. Items picked up off the ground and loot from other players
never count.

## Data sent to ForgeBingo

This plugin sends data to the ForgeBingo server (a third-party service, not run by RuneLite or Jagex):

- your API key, RuneScape name and account hash (to link you to your team and stop name changes from being abused)
- the drops, loot, collection log slots, pets, kill counts and levels listed above, with the time they happened
- with a raid's reward chest: your team size, in the Chambers of Xeric your points and the team's points and whether it was challenge mode, and in the Tombs of Amascut the raid level (numbers only, no other players' names)
- while you are logged in to the game, a short "still logged in" message every two minutes (RuneScape name and account hash), so the bingo's stats page can show time logged in; turn off **Time logged in** and it is not sent
- a screenshot of the game window as proof, only after the server confirms a drop counts for your team, while
  **Screenshot on matched drop** is on (it is on by default; turn it off and no automatic screenshots are taken or
  sent). The screenshot may show your chat box. A small copy of the same screenshot is sent with it, so lists on the website load a
  preview instead of the full picture.
  Screenshots are never taken while the bank PIN keypad is open or while you are logged out, and while the ForgeBingo panel
  is open the sidebar is included too, unless you turn off **Include sidebar in screenshots** (other plugins' panels
  are never captured)

It never sees your password, bank PIN or authenticator, and it never reads private messages or what you type.
Turn off any event type under **Events to send**. Revoke your key on the website at any time.
Full details: [ForgeBingo privacy page](https://forgebingo.vercel.app/privacy).

## Board on screen

Press **Ctrl+B** (or **Show board on screen** in the panel) to open your board over the game. Click a tile for its
details. Click anywhere off the board or press Esc to close it. While it is open it takes your mouse clicks, so
you don't walk where you click; it closes by itself when a monster attacks you (**Close when attacked**).

## Settings

- **Connection:** API base URL (leave as default), API key
- **Events to send:** NPC drops; raids, chests and clues; collection log slots; pets; kill counts
- **Screenshots:** screenshot on matched drop (on), include sidebar in screenshots (on)
- **Theme effects:** Full, Calm (lighter on a slow PC) or Off (colours only). The theme and its effects can also be picked at the top of the side panel
- **Theme:** Classic, Theatre of Blood, Chambers of Xeric, Tombs of Amascut, Barrows, Inferno or Skilling (all 72 pets). Each has its own
  colours, little creatures that wander over the side panel, and things that fall down it
- **Celebrations** and **chat notices**
- **Board overlay:** hotkey, close when attacked, animations
- **Side panel:** font (clean or RuneScape), animations (on), imps that wander over the panel (on),
  item rain: famous drops that fall down the panel now and then, which you can catch with the mouse (on)

## Building

```bash
./gradlew build
./gradlew run   # RuneLite in developer mode with the plugin loaded
```

## License

BSD 2-Clause, see [LICENSE](LICENSE).

The side panel's heading font is Cinzel, used under the SIL Open Font License 1.1
(see `src/main/resources/com/forgebingo/fonts/Cinzel-OFL.txt`). The imps are ForgeBingo's own pixel art.
