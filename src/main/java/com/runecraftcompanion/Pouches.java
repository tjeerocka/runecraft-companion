package com.runecraftcompanion;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.Skill;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.api.gameval.VarbitID;

/**
 * Your essence pouches: how much essence is in them and how worn they are, read from the game
 * every tick (the same varbits / varps RuneLite's own Runecraft plugin uses).
 */
final class Pouches
{
	/** The small pouch holds 3 and never wears out. */
	static final int SMALL_CAPACITY = 3;

	private final Client client;
	private final PlayerItems items;
	private final Map<PouchTracker.Pouch, Integer> fills = new EnumMap<>(PouchTracker.Pouch.class);
	// pouches we warned about (warn again only after a repair)
	private final Set<PouchTracker.Pouch> warned = EnumSet.noneOf(PouchTracker.Pouch.class);

	Pouches(Client client, PlayerItems items)
	{
		this.client = client;
		this.items = items;
	}

	/** Every tick: durability of every pouch; warn once when one you carry needs a repair. */
	void onTick(boolean warnOn, WarningSink warnings)
	{
		int rc = runecraftLevel();
		for (PouchTracker.Pouch p : PouchTracker.Pouch.values())
		{
			fills.put(p, PouchTracker.fillsLeft(p, wear(p), rc));
			if (!needsRepair(p))
			{
				warned.remove(p);    // repaired (or never worn): warn again next time
			}
			else if (warnOn && items.pouches().contains(p) && warned.add(p))
			{
				warnings.warn("pouch", p.getName() + " durability " + fillsLeft(p) + "/" + fullFills(p)
					+ ". Repair it with Astral Contact (Dark Mage).", Warnings.COOLDOWN_MILLIS);
			}
		}
	}

	/** Durability: fills left before the pouch decays (0 when it has decayed). */
	int fillsLeft(PouchTracker.Pouch p)
	{
		return items.isDecayed(p) ? 0 : fills.getOrDefault(p, fullFills(p));
	}

	/** Durability of a freshly repaired pouch at your level. */
	int fullFills(PouchTracker.Pouch p)
	{
		return PouchTracker.fullFills(p, runecraftLevel());
	}

	/**
	 * Time to repair: decayed, or 3 fills left while it can still wear out (a lit redwood lantern
	 * worn, or a Runecraft / max cape, stops the wear: then it does not need a repair yet).
	 */
	boolean needsRepair(PouchTracker.Pouch p)
	{
		return items.isDecayed(p)
			|| (!items.pouchesDoNotWear() && PouchTracker.needsRepair(fills.getOrDefault(p, 99), false));
	}

	/** A pouch you carry needs a repair. */
	boolean anyNeedsRepair()
	{
		for (PouchTracker.Pouch p : items.pouches())
		{
			if (needsRepair(p))
			{
				return true;
			}
		}
		return false;
	}

	/** Essence in a pouch you carry (by item ID, small pouch too), or -1 for other items. */
	int amount(int itemId)
	{
		if (itemId == ItemID.RCU_POUCH_SMALL)
		{
			return client.getVarbitValue(VarbitID.SMALL_ESSENCE_POUCH);
		}
		PouchTracker.Pouch p = PouchTracker.of(itemId);
		return p == null ? -1 : amount(p);
	}

	/** Essence a pouch holds when full (by item ID), or -1 for other items. */
	int capacity(int itemId)
	{
		if (itemId == ItemID.RCU_POUCH_SMALL)
		{
			return SMALL_CAPACITY;
		}
		PouchTracker.Pouch p = PouchTracker.of(itemId);
		return p == null ? -1 : PouchTracker.capacity(p, wear(p), runecraftLevel());
	}

	/** Every pouch you carry is empty. */
	boolean allEmpty()
	{
		for (PouchTracker.Pouch p : items.pouches())
		{
			if (amount(p) > 0)
			{
				return false;
			}
		}
		return !items.hasSmallPouch() || client.getVarbitValue(VarbitID.SMALL_ESSENCE_POUCH) == 0;
	}

	/** Every pouch you carry is full. */
	boolean allFull()
	{
		int rc = runecraftLevel();
		for (PouchTracker.Pouch p : items.pouches())
		{
			if (amount(p) < PouchTracker.capacity(p, wear(p), rc))
			{
				return false;
			}
		}
		return !items.hasSmallPouch() || client.getVarbitValue(VarbitID.SMALL_ESSENCE_POUCH) >= SMALL_CAPACITY;
	}

	private int amount(PouchTracker.Pouch p)
	{
		switch (p)
		{
			case MEDIUM:
				return client.getVarbitValue(VarbitID.MEDIUM_ESSENCE_POUCH);
			case LARGE:
				return client.getVarbitValue(VarbitID.LARGE_ESSENCE_POUCH);
			case GIANT:
				return client.getVarbitValue(VarbitID.GIANT_ESSENCE_POUCH);
			default:
				return client.getVarbitValue(VarbitID.COLOSSAL_ESSENCE_POUCH);
		}
	}

	/** The game's hidden wear counter of a pouch (0 = just repaired). */
	private int wear(PouchTracker.Pouch p)
	{
		switch (p)
		{
			case MEDIUM:
				return client.getVarpValue(VarPlayerID.RCU_POUCH_DEGRADATION_MED);
			case LARGE:
				return client.getVarpValue(VarPlayerID.RCU_POUCH_DEGRADATION_LARGE);
			case GIANT:
				return client.getVarpValue(VarPlayerID.RCU_POUCH_DEGRADATION_GIANT);
			default:
				return client.getVarbitValue(VarbitID.RCU_POUCH_DEGRADATION_COLOSSAL);
		}
	}

	private int runecraftLevel()
	{
		return client.getRealSkillLevel(Skill.RUNECRAFT);
	}
}
