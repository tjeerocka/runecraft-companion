package com.runecraftcompanion;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import net.runelite.api.Item;
import net.runelite.api.gameval.ItemID;

/**
 * What you carry and wear: the counted items in your inventory, your essence pouches, the
 * Raiments of the Eye pieces and the lit abyssal lantern. Filled from the inventory and the
 * equipment; it makes no RuneLite calls, so it can be tested on its own.
 */
final class PlayerItems
{
	/** Raiments of the Eye set pieces, all colours (the amulet of the eye is not a set piece). */
	static final Set<Integer> RAIMENTS = new HashSet<>(Arrays.asList(
		ItemID.HAT_OF_THE_EYE, ItemID.HAT_OF_THE_EYE_RED, ItemID.HAT_OF_THE_EYE_GREEN, ItemID.HAT_OF_THE_EYE_BLUE,
		ItemID.ROBE_TOP_OF_THE_EYE, ItemID.ROBE_TOP_OF_THE_EYE_RED, ItemID.ROBE_TOP_OF_THE_EYE_GREEN,
		ItemID.ROBE_TOP_OF_THE_EYE_BLUE,
		ItemID.ROBE_BOTTOM_OF_THE_EYE, ItemID.ROBE_BOTTOM_OF_THE_EYE_RED, ItemID.ROBE_BOTTOM_OF_THE_EYE_GREEN,
		ItemID.ROBE_BOTTOM_OF_THE_EYE_BLUE,
		ItemID.BOOTS_OF_THE_EYE));

	private static final int INVENTORY_SIZE = 28;

	// counted items in the inventory (runes, essence, blood essence, extracts); null = not seen yet
	private Map<Integer, Integer> counts;
	private boolean full;
	private final Set<PouchTracker.Pouch> pouches = EnumSet.noneOf(PouchTracker.Pouch.class);
	private final Set<PouchTracker.Pouch> decayed = EnumSet.noneOf(PouchTracker.Pouch.class);
	private boolean smallPouch;
	private int blockNextToChisel = -1;
	private BonusCalculator.Lantern carriedLantern = BonusCalculator.Lantern.NONE;
	private BonusCalculator.Lantern wornLantern = BonusCalculator.Lantern.NONE;
	private boolean redwoodWorn;
	private boolean noWearCape;
	private int raiments;
	private int mostRaiments;

	/** The inventory changed. */
	void onInventory(Item[] items)
	{
		counts = countTracked(items);
		pouches.clear();
		decayed.clear();
		smallPouch = false;
		carriedLantern = BonusCalculator.Lantern.NONE;
		int used = 0;
		for (Item item : items)
		{
			int id = item == null ? -1 : item.getId();
			if (id <= 0)
			{
				continue;
			}
			used++;
			smallPouch |= id == ItemID.RCU_POUCH_SMALL;
			PouchTracker.Pouch p = PouchTracker.of(id);
			if (p != null)
			{
				pouches.add(p);
				if (PouchTracker.isDegraded(id))
				{
					decayed.add(p);
				}
			}
			BonusCalculator.Lantern l = BonusCalculator.Lantern.of(id);
			if (l != BonusCalculator.Lantern.NONE)
			{
				carriedLantern = l;
			}
		}
		full = used >= INVENTORY_SIZE;
		blockNextToChisel = closestToChisel(items);
	}

	/** The worn equipment changed; 'nameOf' gives an item's name (for colour variants and capes). */
	void onEquipment(Item[] items, IntFunction<String> nameOf)
	{
		int pieces = 0;
		BonusCalculator.Lantern lit = BonusCalculator.Lantern.NONE;
		boolean cape = false;
		for (Item item : items)
		{
			int id = item == null ? -1 : item.getId();
			if (id <= 0)
			{
				continue;
			}
			BonusCalculator.Lantern l = BonusCalculator.Lantern.of(id);
			if (l != BonusCalculator.Lantern.NONE)
			{
				lit = l;
				continue;
			}
			String name = nameOf.apply(id);
			String low = name == null ? "" : name.toLowerCase();
			// by ID, and by name for colour variants added later ("Hat of the Eye (red)")
			if (RAIMENTS.contains(id) || (low.contains("of the eye") && !low.startsWith("amulet")))
			{
				pieces++;
			}
			// the wiki: a Runecraft cape or any max cape stops essence pouches from wearing out
			cape |= low.startsWith("runecraft cape") || low.contains("max cape");
		}
		raiments = Math.min(4, pieces);
		mostRaiments = Math.max(mostRaiments, raiments);
		wornLantern = lit;
		redwoodWorn = lit == BonusCalculator.Lantern.REDWOOD;
		noWearCape = cape;
	}

	/** Forget the inventory (logged out or hopped): it is sent again and must not count as new. */
	void forgetInventory()
	{
		counts = null;
	}

	/** True once the inventory was seen since the last login. */
	boolean isKnown()
	{
		return counts != null;
	}

	/** Counted items in the inventory, empty when not known yet. */
	Map<Integer, Integer> counts()
	{
		return counts == null ? Collections.emptyMap() : counts;
	}

	/** Counted items, or null before the inventory was seen (login). */
	Map<Integer, Integer> countsOrNull()
	{
		return counts;
	}

	int count(int itemId)
	{
		return counts().getOrDefault(itemId, 0);
	}

	/** Essence of a trip in your inventory (all kinds). */
	int essence()
	{
		return essenceCount(counts());
	}

	boolean isFull()
	{
		return full;
	}

	Set<PouchTracker.Pouch> pouches()
	{
		return pouches;
	}

	boolean isDecayed(PouchTracker.Pouch p)
	{
		return decayed.contains(p);
	}

	boolean hasSmallPouch()
	{
		return smallPouch;
	}

	boolean hasAnyPouch()
	{
		return smallPouch || !pouches.isEmpty();
	}

	/** Inventory slot of the dark essence block closest to the chisel, or -1. */
	int blockNextToChisel()
	{
		return blockNextToChisel;
	}

	int raiments()
	{
		return raiments;
	}

	/** Most Raiments pieces seen worn (for the "piece missing" warning). */
	int mostRaiments()
	{
		return mostRaiments;
	}

	/** The lit lantern that gives a rune bonus: worn first, else one in the inventory (it works there too). */
	BonusCalculator.Lantern lantern()
	{
		return wornLantern != BonusCalculator.Lantern.NONE ? wornLantern : carriedLantern;
	}

	/** Essence pouches do not wear out now: a lit redwood lantern worn, or a Runecraft / max cape. */
	boolean pouchesDoNotWear()
	{
		return redwoodWorn || noWearCape;
	}

	boolean bloodEssenceActive()
	{
		return count(RuneIds.BLOOD_ESSENCE_ACTIVE) > 0;
	}

	int inactiveBloodEssence()
	{
		return count(RuneIds.BLOOD_ESSENCE);
	}

	/** Dressed to runecraft: full Raiments, a lit lantern and an essence pouch. */
	boolean dressedToRunecraft()
	{
		return raiments >= 4 && lantern() != BonusCalculator.Lantern.NONE && hasAnyPouch();
	}

	/** Runes, essence, blood essence and runic extracts in a container (the items the plugin counts). */
	static Map<Integer, Integer> countTracked(Item[] items)
	{
		Map<Integer, Integer> out = new HashMap<>();
		if (items == null)
		{
			return out;
		}
		for (Item item : items)
		{
			int id = item == null ? -1 : item.getId();
			if (RuneIds.isRune(id) || RuneIds.isTripEssence(id) || id == RuneIds.BLOOD_ESSENCE_ACTIVE
				|| id == RuneIds.BLOOD_ESSENCE || RunicExtract.of(id) != null)
			{
				out.merge(id, item.getQuantity(), Integer::sum);
			}
		}
		return out;
	}

	static int essenceCount(Map<Integer, Integer> inventory)
	{
		int n = 0;
		for (Map.Entry<Integer, Integer> e : inventory.entrySet())
		{
			if (RuneIds.isTripEssence(e.getKey()))
			{
				n += e.getValue();
			}
		}
		return n;
	}

	/** Inventory slot of the dark essence block closest to the chisel (4 per row), or -1. */
	static int closestToChisel(Item[] items)
	{
		int chisel = -1;
		for (int i = 0; i < items.length; i++)
		{
			if (items[i] != null && items[i].getId() == RuneIds.CHISEL)
			{
				chisel = i;
			}
		}
		int best = -1;
		double bestD = Double.MAX_VALUE;
		for (int i = 0; i < items.length; i++)
		{
			if (items[i] != null && items[i].getId() == RuneIds.DARK_ESSENCE_BLOCK)
			{
				// same row first (the block next to it), then the row above
				double d = chisel < 0 ? i : Math.hypot(i % 4 - chisel % 4, 1.5 * (i / 4 - chisel / 4));
				if (d < bestD)
				{
					bestD = d;
					best = i;
				}
			}
		}
		return best;
	}
}
