package com.runecraftcompanion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Item;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

/** The counting core, driven like the game drives it (inventory, XP, ticks). */
public class CraftCounterTest
{
	/** Plays the game for the counter: inventory changes, XP drops and game ticks. */
	static final class Game
	{
		final List<String> warnings = new ArrayList<>();
		final CraftCounter counter = new CraftCounter(new RunecraftCompanionConfig()
		{
		}, (key, message, cooldown) ->
		{
			warnings.add(key);
			return true;
		});
		final CraftCounter.Gear gear = new CraftCounter.Gear();
		Map<Integer, Integer> inv = new HashMap<>();
		boolean known;
		boolean atAltar = true;
		boolean bankOpen;
		int region = 12875;
		int xp = 1_000_000;
		int tick;
		long now = 1_700_000_000_000L;

		Game()
		{
			counter.onXp(xp, atAltar, tick, now);   // login: the first XP is only the starting point
		}

		/** The inventory is now exactly this (item, amount, item, amount, ...). */
		Game inventory(int... idAmount)
		{
			Map<Integer, Integer> next = new HashMap<>();
			for (int i = 0; i < idAmount.length; i += 2)
			{
				next.merge(idAmount[i], idAmount[i + 1], Integer::sum);
			}
			Map<Integer, Integer> before = known ? inv : null;
			inv = next;
			known = true;
			counter.onInventory(before, new HashMap<>(inv), bankOpen, now);
			return this;
		}

		boolean xp(int gain)
		{
			xp += gain;
			return counter.onXp(xp, atAltar, tick, now);
		}

		Game tick()
		{
			tick++;
			now += 600;
			counter.onTick(tick, now, region, gear);
			return this;
		}

		Game waitFor(long millis)
		{
			for (long t = 0; t < millis; t += 600)
			{
				tick();
			}
			return this;
		}
	}

	@Test
	public void runesThatComeWithXpAreCounted()
	{
		Game g = new Game();
		g.gear.raiments = 4;   // +60%
		g.inventory(RuneIds.PURE_ESSENCE, 26).tick();
		g.inventory(RuneIds.BLOOD_RUNE, 42);
		assertTrue(g.xp(273));
		g.tick();
		RuneSession s = g.counter.getSession();
		assertEquals(42, s.getRunes(RuneIds.BLOOD_RUNE));
		assertEquals(1, s.getCrafts());
		assertEquals(273, s.getXpGained());
		assertEquals(42, g.counter.getTotals().getRunes(RuneIds.BLOOD_RUNE));
		// 42 runes with +60%: about 26 base and 16 bonus
		assertEquals(16, g.counter.getTotals().getBonusRunes());
		assertEquals(RuneIds.PURE_ESSENCE, g.counter.getLastEssence());
		assertEquals(12875, g.counter.getCraftRegion());
	}

	@Test
	public void bankWithdrawalsAreNotCounted()
	{
		Game g = new Game();
		g.inventory().tick();
		g.bankOpen = true;
		g.inventory(RuneIds.BLOOD_RUNE, 5000).tick().tick();   // no XP: from the bank
		assertEquals(0, g.counter.getSession().getTotalRunes());
		assertEquals(0, g.counter.getTotals().getRunes(RuneIds.BLOOD_RUNE));
	}

	@Test
	public void lampXpAwayFromAnAltarCountsNothing()
	{
		Game g = new Game();
		g.atAltar = false;
		assertFalse(g.xp(30_000));   // a lamp: the plugin does not start
		g.tick();
		assertEquals(0, g.counter.getSession().getXpGained());
		assertFalse(g.counter.getSession().isStarted());
		// back at an altar, the next XP counts from the new total (the lamp XP is not added later)
		g.atAltar = true;
		assertTrue(g.xp(100));
		assertEquals(100, g.counter.getSession().getXpGained());
	}

	@Test
	public void zeahBindAtTheBloodAltarIsCounted()
	{
		// regression: the blood altar at Zeah has "Bind" (not "Craft-rune"); its XP must count
		Game g = new Game();
		g.region = 6715;
		g.inventory(RuneIds.DARK_ESSENCE_FRAGMENTS, 104, RuneIds.DARK_ESSENCE_BLOCK, 20).tick();
		g.inventory(RuneIds.DARK_ESSENCE_BLOCK, 20, RuneIds.BLOOD_RUNE, 104);
		assertTrue(g.xp(2475));
		g.tick();
		assertEquals(104, g.counter.getSession().getRunes(RuneIds.BLOOD_RUNE));
		assertEquals("Blood - Zeah", g.counter.getPlaces().getCurrentOrLast());
		assertTrue(g.counter.isAtZeah());
	}

	@Test
	public void ouraniaIsZmiAlsoWithOneRuneType()
	{
		Game g = new Game();
		g.gear.atOurania = true;
		g.gear.bloodEssenceActive = true;
		g.inventory(RuneIds.PURE_ESSENCE, 2, RuneIds.BLOOD_ESSENCE_ACTIVE, 1).tick();
		g.inventory(RuneIds.BLOOD_RUNE, 2, RuneIds.BLOOD_ESSENCE_ACTIVE, 1);
		g.xp(40);
		g.tick();
		assertTrue(g.counter.isZmiMode());
		assertEquals("ZMI (Ourania)", g.counter.getPlaces().getCurrentOrLast());
		// the blood essence does nothing at the Ourania altar
		assertEquals(0, g.counter.getSession().getEssenceRunes(), 0.0);
	}

	@Test
	public void severalRuneTypesInOneCraftIsZmi()
	{
		Game g = new Game();
		g.inventory(RuneIds.PURE_ESSENCE, 26).tick();
		g.inventory(ItemID.AIRRUNE, 10, ItemID.NATURERUNE, 9, ItemID.DEATHRUNE, 7);
		g.xp(600);
		g.tick();
		assertTrue(g.counter.isZmiMode());
		assertEquals(26, g.counter.getSession().getTotalRunes());
	}

	@Test
	public void runicExtractsDoNotCountAsBonusOrUseBloodEssence()
	{
		Game g = new Game();
		g.gear.raiments = 4;
		g.gear.bloodEssenceActive = true;
		g.inventory(RuneIds.BLOOD_ESSENCE, 1).tick();
		g.inventory(RuneIds.BLOOD_ESSENCE_ACTIVE, 1).tick();   // activated: 1,000 charges
		assertEquals(1000, g.counter.getEssence().remaining());
		g.inventory(RuneIds.PURE_ESSENCE, 25, ItemID.SCAR_EXTRACT_SCARRED, 25, RuneIds.BLOOD_ESSENCE_ACTIVE, 1).tick();
		// 25 base runes, +60% raiments +50% essence = 52, plus 25 x 60 from the extracts = 1552
		g.inventory(RuneIds.BLOOD_RUNE, 1552, RuneIds.BLOOD_ESSENCE_ACTIVE, 1);
		g.xp(263);
		g.tick();
		assertEquals(1552, g.counter.getTotals().getRunes(RuneIds.BLOOD_RUNE));
		assertEquals(27, g.counter.getTotals().getBonusRunes());          // 52 - 25, not 1527
		assertEquals(988, g.counter.getEssence().remaining());           // about 12.5 charges, not 700
		assertEquals(25L * 24_000, g.counter.getSession().getExtractCoins());
	}

	@Test
	public void pausedCountsNothingAndXpResumes()
	{
		Game g = new Game();
		g.counter.togglePause(g.now);
		assertTrue(g.counter.isPaused());
		g.inventory(RuneIds.PURE_ESSENCE, 26).tick();
		g.inventory(RuneIds.BLOOD_RUNE, 26);
		g.tick();
		assertEquals(0, g.counter.getSession().getTotalRunes());
		// Runecraft XP at an altar resumes by itself, and that craft counts
		g.inventory(RuneIds.BLOOD_RUNE, 26, RuneIds.PURE_ESSENCE, 26).tick();
		g.inventory(RuneIds.BLOOD_RUNE, 52);
		assertTrue(g.xp(273));
		assertFalse(g.counter.isPaused());
		g.tick();
		assertEquals(26, g.counter.getSession().getTotalRunes());
	}

	@Test
	public void aTripEndsAMinuteAfterTheLastCraftOrWhenYouLeave()
	{
		Game g = new Game();
		g.inventory().tick();                          // logged in empty: the first trip is timed
		g.waitFor(120_000);
		g.region = 13000;
		g.inventory(RuneIds.PURE_ESSENCE, 26).tick();
		g.waitFor(60_000);
		g.region = 12875;
		g.inventory(RuneIds.BLOOD_RUNE, 26);
		g.xp(273);
		g.tick();
		assertEquals(0, g.counter.getTrips().getTrips());   // waits for pouch crafts
		g.region = 13000;                                  // teleported away from the altar
		g.tick();
		assertEquals(1, g.counter.getTrips().getTrips());
		assertEquals(1, g.counter.getPlaces().get("Blood - Mory").getTrips());
		assertTrue(g.counter.getPlaces().get("Blood - Mory").getLastMillis() > 180_000);
	}

	@Test
	public void bloodEssenceActivatedThenUsedUp()
	{
		Game g = new Game();
		g.inventory(RuneIds.BLOOD_ESSENCE, 2).tick();
		g.inventory(RuneIds.BLOOD_ESSENCE, 1, RuneIds.BLOOD_ESSENCE_ACTIVE, 1).tick();
		assertEquals(1000, g.counter.getEssence().remaining());
		g.counter.onGameMessage("Your blood essence has 4 charges remaining.");
		assertEquals(4, g.counter.getEssence().remaining());
		// the active one is gone (not into the bank): used up, the next one lights up
		g.inventory(RuneIds.BLOOD_ESSENCE, 1).tick();
		assertEquals(0, g.counter.getEssence().remaining());
		assertTrue(g.counter.isEssenceUsedUp());
		assertTrue(g.warnings.contains("charges-out"));
		g.inventory(RuneIds.BLOOD_ESSENCE_ACTIVE, 1).tick();
		assertFalse(g.counter.isEssenceUsedUp());
		// put in the bank: not used up
		g.bankOpen = true;
		g.inventory().tick();
		assertEquals(1000, g.counter.getEssence().remaining());
	}

	@Test
	public void lowChargesWarnOnlyWhenTheyGoDown()
	{
		Game g = new Game();
		g.gear.bloodEssenceActive = true;
		g.inventory(RuneIds.BLOOD_ESSENCE_ACTIVE, 1).tick();
		g.counter.onGameMessage("Your blood essence has 60 charges remaining.");
		g.inventory(RuneIds.BLOOD_ESSENCE_ACTIVE, 1, RuneIds.PURE_ESSENCE, 20).tick();
		g.inventory(RuneIds.BLOOD_ESSENCE_ACTIVE, 1, RuneIds.BLOOD_RUNE, 30);
		g.xp(210);
		g.tick();
		assertEquals(1, g.warnings.stream().filter("charges"::equals).count());
	}

	@Test
	public void saveFormatKeepsItsNamesAndLoadsBack()
	{
		Game g = new Game();
		g.inventory(RuneIds.PURE_ESSENCE, 26).tick();
		g.inventory(RuneIds.BLOOD_RUNE, 40);
		g.xp(273);
		g.tick();
		g.counter.updateLevelGoalStart(99, 85, 3_300_000);
		CompanionStorage.Data d = new CompanionStorage.Data();
		g.counter.saveTo(d, g.now);
		Gson gson = new Gson();
		String json = gson.toJson(d);

		// the JSON names are in the users' files: they must never change
		JsonObject o = gson.fromJson(json, JsonObject.class);
		Set<String> keys = new HashSet<>(o.keySet());
		assertEquals(new HashSet<>(java.util.Arrays.asList("session", "totals", "history", "trips", "essence",
			"goalRunes", "tripPlaces", "craftRegion", "lastEssence", "goalStartLevel", "goalStartXp")), keys);
		assertTrue(o.getAsJsonObject("session").has("runes"));
		assertTrue(o.getAsJsonObject("session").has("activeMillis"));
		assertTrue(o.getAsJsonObject("totals").has("bonusRunes"));
		assertTrue(o.getAsJsonObject("history").has("days"));

		CraftCounter loaded = new Game().counter;
		loaded.load(gson.fromJson(json, CompanionStorage.Data.class), false, g.now);
		assertEquals(40, loaded.getTotals().getRunes(RuneIds.BLOOD_RUNE));
		assertEquals(40, loaded.getSession().getRunes(RuneIds.BLOOD_RUNE));
		assertEquals(273, loaded.getSession().getXpGained());
		assertEquals(40, (int) loaded.getGoalRunes().get(RuneIds.BLOOD_RUNE));
		assertEquals(12875, loaded.getCraftRegion());
		// "Remember after closing" off: the per-hour numbers start fresh, history and goals stay
		CraftCounter fresh = new Game().counter;
		fresh.load(gson.fromJson(json, CompanionStorage.Data.class), true, g.now);
		assertEquals(0, fresh.getSession().getTotalRunes());
		assertEquals(40, fresh.getHistory().total().getRunes());
		assertTrue(fresh.isDirty());
	}

	@Test
	public void aFileFromTheOldVersionLoads()
	{
		// written by the version before this one (no extract coins, no goal start)
		String old = "{\"session\":{\"runes\":{\"565\":1200},\"xp\":31000,\"blocks\":52,\"crafts\":12,"
			+ "\"activeMillis\":3600000,\"essenceRunes\":120.5},\"totals\":{\"runes\":{\"565\":5000,\"555\":30},"
			+ "\"bonusRunes\":1800.2},\"history\":{\"days\":{\"2026-11-30\":{\"runes\":5030,\"bloodRunes\":5000,"
			+ "\"xp\":120000,\"activeMillis\":7200000,\"types\":{\"565\":5000,\"555\":30}}}},"
			+ "\"trips\":{\"trips\":9,\"tripRunes\":4000,\"timedTrips\":8,\"tripMillis\":2400000,\"fastestMillis\":250000,"
			+ "\"lastTripRunes\":450,\"lastTripMillis\":280000,\"tripStart\":-1,\"currentRunes\":0,\"currentMillis\":0,"
			+ "\"pending\":false,\"pendingTripMillis\":-1},\"essence\":{\"charges\":1000,\"used\":42.0},"
			+ "\"tripPlaces\":{\"places\":{\"Blood - Zeah\":{\"trips\":9,\"runes\":4000,\"timedTrips\":8,\"millis\":2400000,"
			+ "\"fastestMillis\":250000,\"lastMillis\":280000,\"lastRunes\":450}},\"last\":\"Blood - Zeah\"},"
			+ "\"craftRegion\":6715,\"lastEssence\":7936}";
		CraftCounter c = new Game().counter;
		CompanionStorage.Data d = new Gson().fromJson(old, CompanionStorage.Data.class);
		assertNotNull(d);
		c.load(d, false, 1_700_000_000_000L);
		assertEquals(5000, c.getTotals().getRunes(RuneIds.BLOOD_RUNE));
		assertEquals(1800, c.getTotals().getBonusRunes());
		assertEquals(1200, c.getSession().getRunes(RuneIds.BLOOD_RUNE));
		assertEquals(0, c.getSession().getExtractCoins());
		assertEquals(958, c.getEssence().remaining());
		assertEquals(9, c.getPlaces().get("Blood - Zeah").getTrips());
		assertEquals(5030, c.getHistory().total().getRunes());
		assertEquals(5000, (int) c.getGoalRunes().get(RuneIds.BLOOD_RUNE));   // no goal counter yet: from the counts
		assertEquals(6715, c.getCraftRegion());
	}

	@Test
	public void helpersStartOnAltarXpOrWhenDressedAtLogin()
	{
		HelperWindow h = new HelperWindow();
		assertFalse(h.isOn(0));
		h.onLoggedIn();
		h.onTick(false, 0);
		assertFalse(h.isOn(0));
		h.onTick(true, 1000);   // the gear arrived a tick later
		assertTrue(h.isOn(1000));
		assertTrue(h.isOn(1000 + HelperWindow.GEAR_START_MILLIS));
		assertFalse(h.isOn(1001 + HelperWindow.GEAR_START_MILLIS));
		assertFalse(h.runecraftedThisLogin());
		h.onRunecraftXp(10_000);
		assertTrue(h.runecraftedThisLogin());
		assertTrue(h.isOn(10_000 + HelperWindow.HELPERS_MILLIS));
		h.onLoggedOut();
		assertFalse(h.isOn(10_001));
		// after the gear check ticks the gear no longer starts anything
		h.onLoggedIn();
		for (int i = 0; i < HelperWindow.GEAR_CHECK_TICKS; i++)
		{
			h.onTick(false, 20_000);
		}
		h.onTick(true, 20_000);
		assertFalse(h.isOn(20_000));
	}

	@Test
	public void raimentsAndLanternsFromGearAndInventory()
	{
		PlayerItems items = new PlayerItems();
		Map<Integer, String> names = new HashMap<>();
		names.put(ItemID.HAT_OF_THE_EYE_RED, "Hat of the Eye (red)");
		names.put(ItemID.GOTR_AMULET_OF_THE_EYE, "Amulet of the Eye");
		names.put(99_999, "Robe top of the Eye (purple)");   // a colour added later: by name
		items.onEquipment(new Item[]{new Item(ItemID.HAT_OF_THE_EYE_RED, 1), new Item(ItemID.GOTR_AMULET_OF_THE_EYE, 1),
			new Item(99_999, 1), new Item(ItemID.BOOTS_OF_THE_EYE, 1)}, names::get);
		assertEquals(3, items.raiments());
		assertEquals(BonusCalculator.Lantern.NONE, items.lantern());
		// the lantern works from the inventory too (wiki)
		items.onInventory(new Item[]{new Item(ItemID.ABYSSAL_LANTERN_BLISTERWOOD, 1)});
		assertEquals(BonusCalculator.Lantern.BLISTERWOOD, items.lantern());
		assertFalse(items.pouchesDoNotWear());
		// worn beats the inventory; a worn redwood lantern stops the pouches from wearing out
		items.onEquipment(new Item[]{new Item(ItemID.ABYSSAL_LANTERN_REDWOOD, 1)}, id -> "Abyssal lantern");
		assertEquals(BonusCalculator.Lantern.REDWOOD, items.lantern());
		assertTrue(items.pouchesDoNotWear());
		assertEquals(3, items.mostRaiments());
		// so does any max cape
		items.onEquipment(new Item[]{new Item(1, 1)}, id -> "Infernal max cape");
		assertTrue(items.pouchesDoNotWear());
		items.onEquipment(new Item[]{new Item(1, 1)}, id -> "Fire cape");
		assertFalse(items.pouchesDoNotWear());
		// lanterns with no rune bonus (oak, yew, ...) count as none
		assertEquals(BonusCalculator.Lantern.NONE, BonusCalculator.Lantern.of(ItemID.ABYSSAL_LANTERN_OAK));
	}

	@Test
	public void dressedToRunecraftNeedsAPouch()
	{
		PlayerItems items = new PlayerItems();
		items.onEquipment(new Item[]{new Item(ItemID.HAT_OF_THE_EYE, 1), new Item(ItemID.ROBE_TOP_OF_THE_EYE, 1),
			new Item(ItemID.ROBE_BOTTOM_OF_THE_EYE, 1), new Item(ItemID.BOOTS_OF_THE_EYE, 1),
			new Item(ItemID.ABYSSAL_LANTERN_MAGIC, 1)}, id -> "");
		items.onInventory(new Item[]{new Item(RuneIds.PURE_ESSENCE, 1)});
		assertFalse(items.dressedToRunecraft());
		items.onInventory(new Item[]{new Item(ItemID.RCU_POUCH_SMALL, 1)});
		assertTrue(items.dressedToRunecraft());
	}

	@Test
	public void extractCountsAndCombinationRunes()
	{
		assertEquals(RunicExtract.SCARRED, RunicExtract.of(ItemID.SCAR_EXTRACT_SCARRED));
		assertEquals(250, RunicExtract.WARPED.extraRunes);
		assertEquals(null, RunicExtract.of(RuneIds.BLOOD_RUNE));
		assertTrue(RuneIds.isCombinationRune(ItemID.LAVARUNE));
		assertFalse(RuneIds.isCombinationRune(ItemID.FIRERUNE));
		// extracts are counted items, so their use is seen
		assertEquals(5, (int) PlayerItems.countTracked(new Item[]{new Item(ItemID.SCAR_EXTRACT_TWISTED, 5)})
			.get(ItemID.SCAR_EXTRACT_TWISTED));
	}

	@Test
	public void perHourNeverWrapsAround()
	{
		// a big XP drop 0.6 s after the start used to show a negative or silly rate
		assertEquals(Integer.MAX_VALUE, RuneSession.perHour(2_000_000, 600));
		assertTrue(RuneSession.perHour(2380, 600) > 0);
		assertEquals(14_280_000, RuneSession.perHour(2380, 600));
	}

	@Test
	public void altarsBanksAndFairyRingsAreKnownByTheirOptions()
	{
		// the Arceuus blood and soul altars have "Bind", the Dark Altar "Venerate": Runecraft XP there counts
		assertEquals(SceneTracker.ALTAR, SceneTracker.kind(1, "Blood Altar", new String[]{"Bind", null, null}));
		assertEquals(SceneTracker.ALTAR, SceneTracker.kind(2, "Dark Altar", new String[]{"Venerate"}));
		assertEquals(SceneTracker.ALTAR, SceneTracker.kind(3, "Altar", new String[]{"Craft-rune", null}));
		assertEquals(SceneTracker.ALTAR, SceneTracker.kind(SceneTracker.RALOS_SHRINE, "Shrine of Ralos", new String[]{"Bask"}));
		// most bank chests only have "Use" (the wiki); booths and bankers have "Bank"
		assertEquals(SceneTracker.BANK, SceneTracker.kind(4, "Bank chest", new String[]{"Use", "Collect"}));
		assertEquals(SceneTracker.BANK, SceneTracker.kind(5, "Bank booth", new String[]{"Bank", "Collect"}));
		assertEquals(0, SceneTracker.kind(6, "Chest", new String[]{"Open", "Use"}));
		assertEquals(0, SceneTracker.kind(7, "Bank deposit box", new String[]{"Deposit"}));
		assertEquals(SceneTracker.FAIRY_RING, SceneTracker.kind(8, "Fairy ring", new String[]{"Zanaris", "Configure"}));
		assertEquals(0, SceneTracker.kind(9, null, null));
	}
}
