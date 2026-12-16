package com.runecraftcompanion;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.Skill;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.game.ItemManager;

/** Makes the snapshot of numbers for the side panel and the overlay (on the game thread). */
final class PanelDataBuilder
{
	private final Client client;
	private final RunecraftCompanionConfig config;
	private final ItemManager itemManager;

	PanelDataBuilder(Client client, RunecraftCompanionConfig config, ItemManager itemManager)
	{
		this.client = client;
		this.config = config;
		this.itemManager = itemManager;
	}

	/**
	 * @param tripFilter Trips dropdown: "" = where you craft now, "*" = all trips, else a place
	 * @param historyFilter History dropdown: 0 = all runes, else a rune item ID
	 */
	PanelData build(CraftCounter counter, CraftCounter.Gear gear, PlayerItems items, Pouches pouches,
		String tripFilter, int historyFilter, long now)
	{
		RuneSession session = counter.getSession();
		RuneTotals totals = counter.getTotals();
		long timeout = counter.getIdleTimeoutMillis();
		long elapsed = session.elapsedMillis(now, timeout);

		PanelData d = new PanelData();
		d.paused = counter.isPaused();
		d.crafting = session.isStarted() && !session.isIdle(now, timeout) && !session.getRunesCrafted().isEmpty();
		d.activeMillis = elapsed;
		d.xpPerHour = RuneSession.perHour(session.getXpGained(), elapsed);
		d.allRunesPerHour = RuneSession.perHour(session.getTotalRunes(), elapsed);
		d.crafts = session.getCrafts();
		d.blocksImbued = session.getBlocksImbued();
		d.bonusPercent = BonusCalculator.totalPercent(counter.currentBonuses(gear));
		d.bonusRunes = totals.getBonusRunes();

		long gp = 0;
		for (Map.Entry<Integer, Integer> e : session.getRunesCrafted().entrySet())
		{
			gp += itemManager.getItemPrice(e.getKey()) * e.getValue();
		}
		d.gpPerHour = RuneSession.perHourLong(gp, elapsed);
		// profit: GP minus the blood essence (1,000 charges each) and the runic extracts used
		d.essenceUsed = session.getEssenceRunes();
		long costs = Math.round(d.essenceUsed / EssenceCharges.FULL * itemManager.getItemPrice(RuneIds.BLOOD_ESSENCE))
			+ session.getExtractCoins();
		d.hasCosts = costs > 0;
		d.profitPerHour = RuneSession.perHourLong(gp - costs, elapsed);
		EssenceCharges essence = counter.getEssence();
		d.essenceCharges = gear.bloodEssenceActive ? essence.remaining() : -1;
		d.essenceEstimate = essence.isEstimate();

		addTrips(d, counter, tripFilter, now);
		d.showBlocks = counter.isAtZeah();
		// essence pouches you carry: durability (fills left) / durability when repaired
		for (PouchTracker.Pouch p : items.pouches())
		{
			d.pouchNames.add(p.getName());
			d.pouchUses.add(pouches.fillsLeft(p) + "/" + pouches.fullFills(p));
			d.pouchRepair.add(pouches.needsRepair(p));
			d.pouchLeft.add(pouches.fillsLeft(p));
			d.pouchFull.add(pouches.fullFills(p));
		}

		addGoals(d, counter, elapsed);

		Set<Integer> types = new LinkedHashSet<>(totals.getRunes().keySet());
		types.addAll(session.getRunesCrafted().keySet());
		for (int id : types)
		{
			d.rows.add(new PanelData.Row(id, RuneIds.RUNES.get(id), totals.getRunes(id),
				RuneSession.perHour(session.getRunes(id), elapsed)));
		}
		PanelData.sortRows(d.rows);

		addHistory(d, counter, historyFilter, now);
		addTopCard(d, counter, elapsed, now);
		d.showBuddy = config.showBuddy();
		d.layout = config.panelLayout() == null ? PanelLayout.OVERVIEW : config.panelLayout();
		d.accountType = AccountType.fromVarbit(client.getVarbitValue(VarbitID.IRONMAN));
		return d;
	}

	/** Trips: all trips, or one place (dropdown in the side panel; "" = where you craft now). */
	private static void addTrips(PanelData d, CraftCounter counter, String filter, long now)
	{
		TripLocations places = counter.getPlaces();
		d.tripPlaces = places.names();
		d.currentPlace = places.getCurrentOrLast();
		String place = "".equals(filter) ? places.getLast() : filter;
		// "All trips": every place added up (the same long-term records as each place)
		boolean all = place == null || "*".equals(place);
		TripLocations.Stats p = all ? places.total() : places.get(place);
		d.tripPlace = all ? null : place;
		d.trips = p.getTrips();
		d.avgTripRunes = p.getAvgRunes();
		d.avgTripMillis = p.getAvgMillis();
		d.fastestTripMillis = p.getFastestMillis();
		d.lastTripMillis = p.getLastMillis();
		d.currentTripMillis = counter.getTrips().getCurrentMillis(now);
		d.currentTripRunes = counter.getTrips().getCurrentRunes();
	}

	private void addGoals(PanelData d, CraftCounter counter, long elapsed)
	{
		RuneSession session = counter.getSession();
		int xp = client.getSkillExperience(Skill.RUNECRAFT);
		d.goalLevel = config.goalLevel();
		d.currentLevel = client.getRealSkillLevel(Skill.RUNECRAFT);
		d.xpLeft = Math.max(0, Goals.xpForLevel(d.goalLevel) - xp);
		d.goalLevelMillis = Goals.millisToGoal(d.xpLeft, d.xpPerHour);
		GoalRune goalType = config.goalRuneType() == null ? GoalRune.BLOOD : config.goalRuneType();
		d.goalRunes = config.goalRunes();
		d.goalRuneName = goalType.shortName();
		int done = 0;
		for (Map.Entry<Integer, Integer> e : counter.getGoalRunes().entrySet())
		{
			if (goalType == GoalRune.ANY || e.getKey() == goalType.getItemId())
			{
				done += e.getValue();
			}
		}
		d.runesLeft = Math.max(0, d.goalRunes - done);
		d.runeGoalProgress = d.goalRunes <= 0 ? 0 : Math.min(1.0, done / (double) d.goalRunes);
		counter.updateLevelGoalStart(d.goalLevel, d.currentLevel, xp);
		d.levelProgress = Goals.progress(xp, counter.getGoalStartXp(), Goals.xpForLevel(d.goalLevel));
		long goalRate = goalType == GoalRune.ANY ? session.getTotalRunes() : session.getRunes(goalType.getItemId());
		d.goalRunesMillis = Goals.millisToGoal(d.runesLeft, RuneSession.perHour(goalRate, elapsed));
	}

	/** History filter: 0 = all runes, else one rune type. Time is only kept per day, so it shows for "All" only. */
	private static void addHistory(PanelData d, CraftCounter counter, int filter, long now)
	{
		DayLog history = counter.getHistory();
		String today = CraftCounter.day(now);
		long live = history.liveMillis(now, counter.getIdleTimeoutMillis());   // time since the last action
		d.historyFilter = filter;
		DayLog.Day t = history.get(today);
		d.todayRunes = t.runesOf(filter);
		d.todayMillis = filter == 0 ? t.getActiveMillis() + live : -1;
		String best = history.bestDate(filter);
		if (best != null)
		{
			DayLog.Day b = history.get(best);
			d.bestDate = best;
			d.bestRunes = b.runesOf(filter);
			d.bestMillis = filter == 0 ? b.getActiveMillis() + (best.equals(today) ? live : 0) : -1;
		}
		DayLog.Day all = history.total();
		d.allRunes = all.runesOf(filter);
		d.allMillis = filter == 0 ? all.getActiveMillis() + live : -1;
		d.days = history.dayCount(filter);
		// history per rune type: rune list order, older untyped runes last
		Map<Integer, Integer> todayTypes = t.getTypes();
		for (int id : RuneIds.RUNES.keySet())
		{
			int n = all.getTypes().getOrDefault(id, 0);
			if (n > 0)
			{
				d.historyTypes.add(new PanelData.TypeRow(id, RuneIds.RUNES.get(id), n, todayTypes.getOrDefault(id, 0)));
			}
		}
		int other = all.getTypes().getOrDefault(DayLog.OTHER, 0);
		if (other > 0)
		{
			d.historyTypes.add(new PanelData.TypeRow(DayLog.OTHER, "Other (older)", other, todayTypes.getOrDefault(DayLog.OTHER, 0)));
		}
	}

	/**
	 * Top card: the rune you craft now. Blood when you craft blood, else your most crafted rune
	 * this session, else the last rune you crafted. ZMI: all runes together.
	 */
	private static void addTopCard(PanelData d, CraftCounter counter, long elapsed, long now)
	{
		RuneSession session = counter.getSession();
		RuneTotals totals = counter.getTotals();
		DayLog.Day today = counter.getHistory().get(CraftCounter.day(now));
		if (counter.isZmiMode())
		{
			d.mainName = "All runes";
			d.mainPerHour = d.allRunesPerHour;
			int count = 0;
			for (int v : totals.getRunes().values())
			{
				count += v;
			}
			d.mainCount = count;
			d.mainToday = today.getRunes();
			return;
		}
		int main = -1;
		if (session.getRunes(RuneIds.BLOOD_RUNE) > 0)
		{
			main = RuneIds.BLOOD_RUNE;
		}
		else
		{
			int most = 0;
			for (Map.Entry<Integer, Integer> e : session.getRunesCrafted().entrySet())
			{
				if (e.getValue() > most)
				{
					most = e.getValue();
					main = e.getKey();
				}
			}
		}
		if (main < 0 && totals.getRunes(counter.getLastCraftedRune()) > 0)
		{
			main = counter.getLastCraftedRune();
		}
		// Runey: the rune you crafted last this session (before your first craft: the top card's rune)
		d.runeyRuneId = session.getRunesCrafted().isEmpty() ? Math.max(0, main) : counter.getLastCraftedRune();
		if (main > 0)
		{
			d.mainRuneId = main;
			d.mainName = RuneIds.RUNES.get(main);
			d.mainPerHour = RuneSession.perHour(session.getRunes(main), elapsed);
			d.mainCount = totals.getRunes(main);
			d.mainToday = today.runesOf(main);
		}
	}
}
