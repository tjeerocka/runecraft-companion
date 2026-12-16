# Runecraft Companion

A RuneLite plugin for runecrafting. It counts every rune
you craft and shows it per hour (all runes, combination runes, ZMI, Guardians of the Rift, sunfire and
aether runes), and guides your runs: the next object to click, teleports, pouches and pouch repair.

## Overlay

- Runes crafted and runes per hour (blood runes only show when you craft blood)
- Runecraft XP per hour (includes the 2.5 XP per block at the Dark Altar)
- Blocks imbued (only at Zeah), crafts, GP per hour, profit per hour
- Bonus multiplier, bonus runes, blood essence charges, time to your level goal
- Right-click: reset per hour, rune count, bonus runes or all

## Side panel

Setting **Panel layout** picks how the side panel looks (Runey stays under every layout):

- **Overview** (new default): cards with everything on one scroll. The trip bar shows this trip against your average trip.
- **Tabs**: a small top card, then one part at a time: Session, Trips, Goals or History (the open tab is remembered).
- **Compact**: short rows in groups, like the XP tracker.
- **Big numbers**: only runes per hour, the trip timer and the time to your goals, very big. Warnings show only when needed.
- **Gauges**: rings for the level goal, the rune goal, the trip and the blood essence; one bar split per rune type.
- **Game style**: brown boxes, orange titles, yellow labels and green-on-red bars, like the game.
- **Classic**: the first panel, described below.

Every layout shows the game's own rune icons (by item ID) and has the same buttons.

- **Top card**: status (runecrafting / idle / paused), runes per hour of the rune you craft now, XP / GP / bonus
- **Pause / Resume** (resumes by itself when you gain Runecraft XP)
- **Session**: profit, all runes per hour, crafts, bonus runes, blood essence, essence pouch wear
- **Trips** per place (Blood - Zeah, Blood - Mory, Lava - Fire altar, ...): current trip, trips, average, fastest, last.
  A trip ends when you leave the altar (or 60 s after your last craft), so pouch crafts belong to the same trip.
  "All trips" adds up every place. A trip under 20 s is counted but not timed.
- **Goals** with progress bars: Runecraft level and a rune goal (any rune type)
- **History**: today, best day, all time, per rune type (dropdown and table)
- **Runes crafted**: every rune type with count and per hour
- **Reset ▾** menu and **Clear goal** (resets never touch goals or history)
- **Runey**, the hype buddy: he floats on the rune you craft (blood drips, lava blobs, fire, water, a cloud for
  air, rocks for earth, vines for nature, soul and smoke flames, stars for cosmic and astral, a glow in the rune's
  colour for the others and at ZMI). He waves, pushes his shades up and cheers on news, and spits now and then.
  Headband in your account type's colour, a partyhat for mains.

Sections can be folded (Classic, and History in Overview); the plugin remembers which.

## Warnings

- Blisterwood lantern not lit, blood essence not active, Raiments piece missing (checked at the Dark Altar)
- Blood essence almost empty (each time the charges go down, at most once a minute) and used up: a new
  blood essence in your inventory is highlighted until you activate it
- Low run energy (while you runecraft): the boot on the run orb flashes yellow at 30%, red with "Restore run energy
  before you go on" next to it at 20%, and "RESTORE STAMINA ASAP!" above you at 10%
- Essence pouch at durability 3 (read from the game): the pouch and NPC Contact are highlighted,
  and while you talk to the Dark Mage the text to click is coloured (colour in the settings)

## Highlights (setting group "Teleport highlights")

All helpers below (highlights, the line and arrow) only start once you gain
Runecraft XP at an altar (Craft-rune, Bind, Venerate, the Shrine of Ralos) or inside Guardians of the Rift
(lamps, books and quest rewards elsewhere are ignored), and stop again after 10 minutes without any. Log in wearing full Raiments of the Eye and
a lit lantern (worn or in your inventory) with an essence pouch in your inventory, and they start right away (off again after 5 minutes
without Runecraft XP). The overlay box only shows after Runecraft XP at an altar; counting and the panel always run.

- **Teleports**: the bank teleport (when you are done at the altar) and the altar teleport (when you are
  full) light up in your inventory / equipment. A teleport counts as used when you land where it takes you,
  so a misclicked other teleport keeps the highlight. Items: jewellery, capes (all max capes), the Burning amulet and
  more. Tablets with a spell (house, Varrock, Lumbridge, Falador, Camelot, Ardougne, West Ardougne, Kourend Castle,
  Civitas illa Fortis, Arceuus Library, Mind Altar, Ourania, Moonclan / Lunar Isle) also light up the spell in
  your spellbook.
- **Routes**, built in, the next thing to click lights up (outline, the game's yellow arrow and a line
  along recorded paths):
  - **Blood - Mory**: fairy ring, the caves (the 93 or 74 Agility shortcuts, or the long way) and the ruins.
    The cave back the wrong way is never highlighted.
  - **Blood - Zeah**: runestone, the 69 / 52 shortcut, dark altar, chisel + dark block, blood altar
    (bind, chisel all, bind again), the 73 climb back. Boosted Agility counts for the shortcuts.
- **Bank**: the bank chests / booths / bankers, the essence you used last and the pouch to fill next,
  until inventory and pouches are full.
- **Altar**: the pouch to empty next.

The plugin never hides or swaps menu options (RuneLite / Jagex rules). Want Empty as the pouch
left-click? Set it yourself with RuneLite's Menu Entry Swapper (shift + right-click the pouch).

## Developer (folded settings group)

- **Route debug**: a box with your position, the route or Zeah state and what happened last, labels above
  the route objects and the object ID + spot in the right-click menu.
- **Record path**: record a walk (pick what you record in "Recording"); the file goes to
  `.runelite/plugin-data/runecraft-companion/paths`, its corners can be built in so the line follows the real way.

## How counting works

Runes count when they land in your inventory on a tick where you also got Runecraft XP,
so all bonuses are already included and bank withdrawals never count.
The elite Kourend diary bonus only counts at the Arceuus blood altar (dark essence fragments used).
Runes from runic extracts (Scar essence mine) are a flat extra: they are left out of the bonus runes and the
blood essence charges, and their coin cost is taken off the profit. The abyssal lantern works worn or in your
inventory. A worn redwood lantern or a Runecraft / max cape stops pouch wear, so no repair warning then.

| Bonus (OSRS Wiki) | | Runes |
|---|---|---|
| Raiments of the Eye | 1/2/3 pieces +10/20/30%, full set +60% | all |
| Abyssal lantern willow / redwood / magic | +5% / +5% / +10% | all |
| Abyssal lantern blisterwood | +20% | blood |
| Blood essence (active) | +50% | blood |
| Elite Kourend & Kebos diary | +10% | blood (Arceuus) |

Data is saved per account in `.runelite/plugin-data/runecraft-companion/<account>.json` (RuneLite moves the
old `.runelite/runecraft-companion` folder there once). Saving happens off the game thread.

## Build and run

Needs Java 11 or newer. Open the folder in IntelliJ IDEA and run the **Runecraft Companion** run configuration
(or `src/test/java/com/runecraftcompanion/RunecraftCompanionPluginTest.java`). RuneLite starts with the plugin loaded.

## Code

The plugin class only connects game events to the parts: `CraftCounter` (counting, trips, history),
`PlayerItems` (inventory and gear), `Pouches`, `SceneTracker` (objects around you), `ZeahGuide`,
`RouteGuide` (teleports, highlights, line, arrow), `RepairDialog`, `PathRecorder`, `PanelDataBuilder`,
`Warnings` and `SidebarButton`. Overlays only draw what was worked out once per game tick.
The side panel (`CompanionPanel`) shows one `PanelView` per layout (`OverviewView`, `TabsView`, `CompactView`,
`BigNumbersView`, `GaugesView`, `GameView`, `ClassicView`). They share small parts in `Ui`, `RuneList`,
`HistoryTable`, `TripChoice` and `HistoryChoice`, and only call the plugin through `PanelActions`.
Runey is drawn by `RuneyPainter` (side panel and the spit overlay) from the pictures in `runey/`
(`RuneyArt`; `RuneyEffect` picks what he floats on). The pictures come from `art/runey/runey-layers.html`:
change the drawing there, then run `node art/runey/render.js` (needs Playwright) to make the PNGs again.

Tests: `LogicTest`, `CraftCounterTest`, `StressTest` (long sessions, random events, save file under load) and
`PanelViewTest` (every layout with every kind of numbers, the saved layout names, the dropdowns and tabs) and
`RuneyTest` (every pose and effect draws, the effect per rune, the headband colours).
