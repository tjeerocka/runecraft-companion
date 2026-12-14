package com.runecraftcompanion;

import java.time.Instant;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Counts what you craft: runes per type, XP, crafts, bonus runes, blood essence charges, trips,
 * the history per day and the rune goal. It only gets plain numbers from the plugin (inventory
 * counts, XP, where you are), so it can be tested without the game.
 *
 * Runes count when they land in your inventory on a tick where you also got Runecraft XP at an
 * altar, so all bonuses are already included and bank withdrawals never count.
 */
final class CraftCounter
{
	/** "Your blood essence has 940 charges remaining." */
	private static final Pattern ESSENCE_CHECK = Pattern.compile("Your blood essence has ([\\d,]+) charges? remaining");
	/** Warn about the blood essence at this many charges or less. */
	static final int LOW_CHARGES = 100;

	/** What you wear and carry at the moment of a craft (for the bonus of that craft). */
	static final class Gear
	{
		int raiments;
		BonusCalculator.Lantern lantern = BonusCalculator.Lantern.NONE;
		boolean bloodEssenceActive;
		boolean eliteDiary;
		/** Next to the Ourania altar (ZMI): the blood-only bonuses do not work there. */
		boolean atOurania;
	}

	private final RunecraftCompanionConfig config;
	private final WarningSink warnings;

	private final RuneSession session = new RuneSession();
	private final RuneTotals totals = new RuneTotals();
	private final DayLog history = new DayLog();
	private final TripTracker trips = new TripTracker();
	private final TripLocations places = new TripLocations();
	private final EssenceCharges essence = new EssenceCharges();
	// runes crafted towards the rune goal, per type; only "Clear goal" resets it
	private final Map<Integer, Integer> goalRunes = new LinkedHashMap<>();
	// level goal bar: starts at the start of the level you had when you set the goal
	private int goalStartLevel = -1;
	private int goalStartXp = -1;

	private int craftRegion = -1;      // map area of your last craft: another area = you left the altar
	private int lastEssence = -1;      // essence used in your last craft (highlighted in the bank)
	private int lastCraftedRune = RuneIds.BLOOD_RUNE;
	private boolean lastBloodAtArceuus = true;   // the diary bonus only works at the Arceuus blood altar
	private boolean zmiMode;           // Ourania: one craft gives several rune types
	private boolean paused;
	private boolean imbuedSinceCraft;  // blocks imbued at the Dark Altar since your last craft

	// what happened this tick; checked against the Runecraft XP at the game tick
	private final Map<Integer, Integer> pendingGains = new HashMap<>();
	private final Map<RunicExtract, Integer> extractsUsed = new EnumMap<>(RunicExtract.class);
	private boolean fragmentsUsed;     // dark essence fragments used (= Arceuus altar)
	private boolean guardianUsed;      // guardian essence used (= Guardians of the Rift)
	private boolean essenceEmptied;    // the inventory just ran out of essence (end of a trip)
	private int essenceDropped = -1;   // bank essence that went down this tick
	private boolean imbuedThisTick;

	private int lastRcXp = -1;
	private int lastXpTick = -100;
	private int lastWarnedCharges = -1;   // "almost empty" was shown at this many charges
	private boolean essenceUsedUp;        // the blood essence ran out: the next one is highlighted
	private boolean dirty;                // something to save
	private boolean saveNow;              // a craft or a trip end: save right away
	private long idleTimeoutMillis = 5 * 60_000L;

	CraftCounter(RunecraftCompanionConfig config, WarningSink warnings)
	{
		this.config = config;
		this.warnings = warnings;
	}

	void setIdleTimeoutMillis(long millis)
	{
		idleTimeoutMillis = millis;
		session.setIdleTimeoutMillis(millis);
	}

	// ---------- events ----------

	/**
	 * Runecraft XP is now 'xp'. Only a gain at an altar counts: XP elsewhere is a lamp, book or
	 * quest reward, so it must not start anything or count as crafted XP.
	 * @return true when this was Runecraft XP gained at an altar
	 */
	boolean onXp(int xp, boolean atAltar, int tick, long now)
	{
		int gain = lastRcXp >= 0 ? xp - lastRcXp : 0;
		lastRcXp = xp;
		if (gain <= 0 || !atAltar)
		{
			return false;
		}
		if (paused)
		{
			togglePause(now);   // Runecraft XP while paused: resume by itself, and count this XP
		}
		startNewSessionIfIdle(now);
		session.addXp(gain, now);
		history.addXp(day(now), gain);
		activity(now);
		lastXpTick = tick;
		return true;
	}

	/**
	 * The inventory changed from 'before' (null = first time after login) to 'after'.
	 * @param bankOpen the bank or a deposit box is open (things that go there are not used up)
	 */
	void onInventory(Map<Integer, Integer> before, Map<Integer, Integer> after, boolean bankOpen, long now)
	{
		if (before == null)
		{
			if (PlayerItems.essenceCount(after) == 0)
			{
				// logged in with no essence: the next trip is a full trip
				tripEvent(() -> trips.onStartEmpty(now));
			}
			return;
		}
		checkBloodEssence(before, after, bankOpen);

		if (PlayerItems.essenceCount(before) > 0 && PlayerItems.essenceCount(after) == 0)
		{
			essenceEmptied = true;
		}
		for (int ess : RuneIds.BANK_ESSENCE)
		{
			if (after.getOrDefault(ess, 0) < before.getOrDefault(ess, 0))
			{
				essenceDropped = ess;   // remembered (when it was a craft) for the bank highlight
			}
		}
		fragmentsUsed |= went(RuneIds.DARK_ESSENCE_FRAGMENTS, before, after) < 0;
		guardianUsed |= went(RuneIds.GUARDIAN_ESSENCE, before, after) < 0;
		for (RunicExtract e : RunicExtract.values())
		{
			int change = went(e.itemId, before, after);
			if (change < 0)
			{
				extractsUsed.merge(e, -change, Integer::sum);
			}
		}

		for (Map.Entry<Integer, Integer> e : after.entrySet())
		{
			int id = e.getKey();
			int gain = e.getValue() - before.getOrDefault(id, 0);
			if (gain <= 0)
			{
				continue;
			}
			if ((id == RuneIds.DENSE_ESSENCE_BLOCK || id == RuneIds.DARK_ESSENCE_BLOCK
				|| id == RuneIds.DARK_ESSENCE_FRAGMENTS) && !paused)
			{
				// mining, imbuing or chiselling: starts / keeps the active timer running
				startNewSessionIfIdle(now);
				session.addActivity(now);
				activity(now);
			}
			if (id != RuneIds.DENSE_ESSENCE_BLOCK && id != RuneIds.DARK_ESSENCE_FRAGMENTS)
			{
				pendingGains.merge(id, gain, Integer::sum);   // runes and dark blocks: checked at the tick
			}
		}
	}

	private static int went(int itemId, Map<Integer, Integer> before, Map<Integer, Integer> after)
	{
		return after.getOrDefault(itemId, 0) - before.getOrDefault(itemId, 0);
	}

	/** An inactive essence became active (1,000 charges), or the active one is gone (used up). */
	private void checkBloodEssence(Map<Integer, Integer> before, Map<Integer, Integer> after, boolean bankOpen)
	{
		int activeBefore = before.getOrDefault(RuneIds.BLOOD_ESSENCE_ACTIVE, 0);
		int activeNow = after.getOrDefault(RuneIds.BLOOD_ESSENCE_ACTIVE, 0);
		int inactiveNow = after.getOrDefault(RuneIds.BLOOD_ESSENCE, 0);
		if (activeNow > activeBefore && inactiveNow < before.getOrDefault(RuneIds.BLOOD_ESSENCE, 0))
		{
			essence.activated();
			dirty = true;
		}
		else if (activeNow < activeBefore && !bankOpen)
		{
			// gone, but not into the bank: its charges ran out
			essence.empty();
			dirty = true;
			essenceUsedUp = inactiveNow > 0;   // a new one to activate: highlight it
			if (config.warnLowCharges())
			{
				warnings.warn("charges-out", inactiveNow > 0
					? "Your blood essence is used up. Activate a new one (highlighted)."
					: "Your blood essence is used up.", 0L);
			}
		}
		if (activeNow > 0 || inactiveNow == 0)
		{
			essenceUsedUp = false;   // activated (or none left to activate): highlight off
		}
	}

	/** A game message: "Check" on the blood essence gives its exact charges. */
	void onGameMessage(String plain)
	{
		Matcher m = ESSENCE_CHECK.matcher(plain);
		if (m.find())
		{
			try
			{
				essence.setExact(Integer.parseInt(m.group(1).replace(",", "")));
				dirty = true;
			}
			catch (NumberFormatException ignored)
			{
				// not a number: ignore
			}
		}
	}

	/**
	 * Every game tick: count the runes that came with Runecraft XP, and end trips.
	 * @param region map area you stand in (-1 = unknown)
	 */
	void onTick(int tick, long now, int region, Gear gear)
	{
		imbuedThisTick = false;
		if (!paused)
		{
			// a trip that ended at the altar is counted when you leave it (another map area),
			// or 60 s after the last craft if you stay
			if (trips.isAtAltar() && craftRegion != -1 && region != -1 && region != craftRegion)
			{
				tripEvent(() -> trips.leaveAltar(now));
			}
			tripEvent(() -> trips.tick(now));
		}
		if (paused)
		{
			essenceEmptied = false;   // nothing is counted while paused (also no trip end)
		}
		else if (!pendingGains.isEmpty() && tick - lastXpTick <= 1)
		{
			// only gains that came with Runecraft XP (this tick or the one before):
			// bank withdrawals and picking up runes give no XP, so they are ignored
			countCraft(now, region, gear);
		}
		clearTick();
		endTripIfEmptied(now);
	}

	private void countCraft(long now, int region, Gear gear)
	{
		int runeTypes = 0;
		int mainRune = -1;
		int most = 0;
		for (Map.Entry<Integer, Integer> e : pendingGains.entrySet())
		{
			if (RuneIds.isRune(e.getKey()))
			{
				runeTypes++;
				if (e.getValue() > most)
				{
					most = e.getValue();
					mainRune = e.getKey();
				}
			}
		}
		boolean zmi = runeTypes >= 2 || (runeTypes == 1 && gear.atOurania);
		if (runeTypes >= 1)
		{
			zmiMode = zmi;   // several rune types from one craft = ZMI; one type = a normal altar
		}
		boolean arceuus = fragmentsUsed && pendingGains.containsKey(RuneIds.BLOOD_RUNE);
		// runic extracts give flat extra runes (no % bonus on them): they belong to the main rune
		int extractRunes = 0;
		long extractCoins = 0;
		for (Map.Entry<RunicExtract, Integer> e : extractsUsed.entrySet())
		{
			extractRunes += e.getKey().extraRunes * e.getValue();
			extractCoins += (long) e.getKey().coins * e.getValue();
		}

		int craftRunes = 0;
		boolean imbued = false;
		for (Map.Entry<Integer, Integer> e : pendingGains.entrySet())
		{
			int id = e.getKey();
			int amount = e.getValue();
			if (RuneIds.isRune(id))
			{
				session.addRunes(id, amount, now);
				lastCraftedRune = id;
				// at ZMI the blood-only bonuses (essence, diary, blisterwood) do not work
				boolean bloodAltar = id == RuneIds.BLOOD_RUNE && !zmi;
				int pct = BonusCalculator.totalPercent(BonusCalculator.activeBonuses(bloodAltar, gear.raiments,
					gear.lantern, gear.bloodEssenceActive, gear.eliteDiary && arceuus));
				int flat = id == mainRune ? Math.min(extractRunes, amount) : 0;
				totals.addCraft(id, amount, pct, flat);
				goalRunes.merge(id, amount, Integer::sum);
				craftRunes += amount;
				if (bloodAltar)
				{
					lastBloodAtArceuus = arceuus;
					if (gear.bloodEssenceActive)
					{
						double ess = EssenceCharges.expectedEssenceRunes(amount - flat, pct);
						essence.use(ess);
						session.addEssenceRunes(ess);
						checkCharges(gear);
					}
				}
				history.addRunes(day(now), id, amount);
				dirty = true;
			}
			else if (id == RuneIds.DARK_ESSENCE_BLOCK)
			{
				// dense -> dark at the Dark Altar (the XP for it is already in the XP total)
				session.addBlocksImbued(amount, now);
				imbued = true;
				dirty = true;
			}
		}

		if (craftRunes > 0)
		{
			session.addCraft(now);
			session.addExtractCoins(extractCoins);
			trips.onCraft(craftRunes);
			boolean soulAtZeah = fragmentsUsed && pendingGains.containsKey(RuneIds.SOUL_RUNE);
			places.onCraft(TripLocations.placeOf(mainRune, zmi, arceuus || soulAtZeah, guardianUsed, region));
			imbuedSinceCraft = false;
			craftRegion = region;
			if (essenceDropped != -1)
			{
				lastEssence = essenceDropped;   // the essence this craft used
			}
		}
		if (imbued)
		{
			imbuedSinceCraft = true;
			imbuedThisTick = true;
		}
		saveNow |= dirty;
	}

	private void clearTick()
	{
		pendingGains.clear();
		extractsUsed.clear();
		fragmentsUsed = false;
		guardianUsed = false;
		essenceDropped = -1;
	}

	/** After a blood craft: "almost empty" each time the charges went down (100 or less), at most once a minute. */
	private void checkCharges(Gear gear)
	{
		int left = essence.remaining();
		if (config.warnLowCharges() && gear.bloodEssenceActive && left >= 0 && left <= LOW_CHARGES
			&& left != lastWarnedCharges && warnings.warn("charges", "Blood essence almost empty.", 60_000L))
		{
			lastWarnedCharges = left;
		}
	}

	private void endTripIfEmptied(long now)
	{
		if (essenceEmptied)
		{
			essenceEmptied = false;
			tripEvent(() -> trips.onEssenceEmpty(now));
			saveNow = true;   // a finished trip is never lost
		}
	}

	/** Run a trip event; when it finished a trip, add that trip to its place too. */
	private void tripEvent(Runnable event)
	{
		int before = trips.getTrips();
		event.run();
		if (trips.getTrips() > before)
		{
			places.onTripDone(trips.getLastTripRunes(), trips.getLastTripMillis());
			dirty = true;
		}
	}

	/** RuneLite is closing: a trip whose last craft is still waiting for its XP ends now. */
	void finishBeforeClose(long now)
	{
		if (essenceEmptied)
		{
			int runes = 0;
			for (Map.Entry<Integer, Integer> e : pendingGains.entrySet())
			{
				if (RuneIds.isRune(e.getKey()))
				{
					runes += e.getValue();
				}
			}
			trips.onCraft(runes);
			essenceEmptied = false;
			tripEvent(() -> trips.onEssenceEmpty(now));
		}
	}

	/** Logged out or hopped: the inventory and XP are sent again and must not count. */
	void onLogout()
	{
		pendingGains.clear();
		clearTick();
		essenceEmptied = false;
		lastRcXp = -1;
		history.pause();
	}

	// ---------- pause and resets ----------

	/** Pause: the clocks stand still and nothing is counted until you resume. */
	void togglePause(long now)
	{
		if (!paused)
		{
			paused = true;
			session.pause(now);
			trips.pause(now);
			history.pause();
		}
		else
		{
			paused = false;
			trips.resume(now);
			session.addActivity(now);   // the clocks run again right away (not only after the next XP drop)
			activity(now);
		}
		dirty = true;
	}

	void resetRates()
	{
		session.reset();   // the trip in progress and the trip records are not touched
		saveNow = true;
	}

	void resetRuneCount()
	{
		totals.resetRunes();
		zmiMode = false;
		saveNow = true;
	}

	void resetBonusRunes()
	{
		totals.resetBonus();
		saveNow = true;
	}

	void resetTrips()
	{
		trips.reset();
		places.reset();
		saveNow = true;
	}

	/** Everything above; goals and history stay. */
	void resetAll()
	{
		session.reset();
		trips.reset();
		places.reset();
		totals.resetRunes();
		totals.resetBonus();
		zmiMode = false;
		saveNow = true;
	}

	/** Count the rune goal from 0 again (the resets never touch it). */
	void clearGoalProgress()
	{
		goalRunes.clear();
		saveNow = true;
	}

	/**
	 * The level goal bar runs from where you started this goal (not from level 1). A new goal
	 * level, or no start yet, starts the bar at the start of your current level.
	 */
	void updateLevelGoalStart(int goalLevel, int currentLevel, int xp)
	{
		if (xp > 0 && (goalStartLevel != goalLevel || goalStartXp < 0 || goalStartXp > xp))
		{
			goalStartLevel = goalLevel;
			goalStartXp = Goals.xpForLevel(Math.max(1, currentLevel));
			dirty = true;
		}
	}

	// ---------- saving ----------

	/** Copy everything that is saved into 'd' (made on the game thread). */
	void saveTo(CompanionStorage.Data d, long now)
	{
		d.session = session.save(now);
		d.totals = totals.save();
		d.history = history.save();
		d.trips = trips.save(now);
		d.tripPlaces = places.save();
		d.craftRegion = craftRegion;
		d.lastEssence = lastEssence;
		d.essence = essence.save();
		d.goalRunes = new LinkedHashMap<>(goalRunes);
		d.goalStartLevel = goalStartLevel;
		d.goalStartXp = goalStartXp;
		dirty = false;
		saveNow = false;
	}

	/**
	 * Load an account's saved numbers ('d' is never null).
	 * @param fresh "Remember after closing" is off and this is the first login since the client started
	 */
	void load(CompanionStorage.Data d, boolean fresh, long now)
	{
		paused = false;
		// history, essence charges, trip places and goal progress are always kept
		history.load(d.history);
		essence.load(d.essence);
		places.load(d.tripPlaces);
		craftRegion = d.craftRegion != null ? d.craftRegion : -1;
		lastEssence = d.lastEssence != null ? d.lastEssence : -1;
		goalStartLevel = d.goalStartLevel != null ? d.goalStartLevel : -1;
		goalStartXp = d.goalStartXp != null ? d.goalStartXp : -1;
		goalRunes.clear();
		if (d.goalRunes != null)
		{
			goalRunes.putAll(d.goalRunes);
		}
		else if (d.totals != null && d.totals.runes != null)
		{
			goalRunes.putAll(d.totals.runes);   // older files have no goal counter yet: start from the counts
		}
		if (fresh)
		{
			session.reset();
			totals.load(null);
			trips.reset();
		}
		else
		{
			session.load(d.session);
			totals.load(d.totals);
			trips.load(d.trips, now);
		}
		// ZMI mode follows your next craft (several rune types in one craft), not old counts
		zmiMode = false;
		dirty = fresh;
	}

	boolean isDirty()
	{
		return dirty;
	}

	/** True once after a craft, a trip end or a reset: save right away. */
	boolean takeSaveNow()
	{
		boolean s = saveNow;
		saveNow = false;
		return s;
	}

	// ---------- what the overlay and the panel show ----------

	/** Bonuses for the rune type you crafted last. */
	List<BonusCalculator.Bonus> currentBonuses(Gear gear)
	{
		// blood-only bonuses (diary, blisterwood) only count once blood runes were crafted this session
		boolean bloodCrafted = session.getRunes(RuneIds.BLOOD_RUNE) > 0;
		BonusCalculator.Lantern lantern = gear.lantern == BonusCalculator.Lantern.BLISTERWOOD && !bloodCrafted
			? BonusCalculator.Lantern.NONE : gear.lantern;
		return BonusCalculator.activeBonuses(lastCraftedRune == RuneIds.BLOOD_RUNE && !zmiMode,
			gear.raiments, lantern, gear.bloodEssenceActive, gear.eliteDiary && bloodCrafted && lastBloodAtArceuus);
	}

	/** At Zeah right now: your last craft was at the Arceuus blood or soul altar, or you just imbued blocks. */
	boolean isAtZeah()
	{
		String last = places.getLast();
		return imbuedSinceCraft || (last != null && last.endsWith("- Zeah"));
	}

	/** Blocks were imbued at the Dark Altar on this tick (check the setup before the blood altar). */
	boolean imbuedThisTick()
	{
		return imbuedThisTick;
	}

	boolean isPaused()
	{
		return paused;
	}

	boolean isZmiMode()
	{
		return zmiMode;
	}

	boolean isEssenceUsedUp()
	{
		return essenceUsedUp;
	}

	int getCraftRegion()
	{
		return craftRegion;
	}

	int getLastEssence()
	{
		return lastEssence;
	}

	int getLastCraftedRune()
	{
		return lastCraftedRune;
	}

	int getGoalStartXp()
	{
		return goalStartXp;
	}

	Map<Integer, Integer> getGoalRunes()
	{
		return goalRunes;
	}

	RuneSession getSession()
	{
		return session;
	}

	RuneTotals getTotals()
	{
		return totals;
	}

	DayLog getHistory()
	{
		return history;
	}

	TripTracker getTrips()
	{
		return trips;
	}

	TripLocations getPlaces()
	{
		return places;
	}

	EssenceCharges getEssence()
	{
		return essence;
	}

	long getIdleTimeoutMillis()
	{
		return idleTimeoutMillis;
	}

	// ---------- small helpers ----------

	private void startNewSessionIfIdle(long now)
	{
		if (config.resetOnIdle() && session.isIdle(now, idleTimeoutMillis))
		{
			session.reset();   // only the per-hour numbers start again; rune and bonus counts stay
		}
	}

	/** Something runecrafting-related happened (counts toward the time per day). */
	private void activity(long now)
	{
		history.activity(day(now), now, idleTimeoutMillis);
		dirty = true;
	}

	/** "2026-12-14": the day of this moment, in your own time zone. */
	static String day(long millis)
	{
		return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toString();
	}
}
