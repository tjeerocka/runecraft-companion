package com.runecraftcompanion;

/** Teleport items for the bank / altar highlight (setting). Matched by item name, so all charges and variants work. */
public enum TeleportItem
{
	NONE("None"),
	SAILORS_AMULET("Sailors' amulet", "sailors' amulet", "sailor's amulet"),
	QUEST_CAPE("Quest point cape", "quest point cape"),
	CRAFTING_CAPE("Crafting cape", "crafting cape"),
	RUNECRAFT_CAPE("Runecraft cape", "runecraft cape"),
	CONSTRUCTION_CAPE("Construction cape", "construction cape"),
	MAX_CAPE("Max cape", "max cape"),
	ARDOUGNE_CLOAK("Ardougne cloak", "ardougne cloak"),
	RING_OF_DUELING("Ring of dueling", "ring of dueling"),
	RING_OF_WEALTH("Ring of wealth", "ring of wealth"),
	AMULET_OF_GLORY("Amulet of glory", "amulet of glory", "amulet of eternal glory"),
	DRAKANS_MEDALLION("Drakan's medallion", "drakan's medallion"),
	ECTOPHIAL("Ectophial", "ectophial"),
	XERICS_TALISMAN("Xeric's talisman", "xeric's talisman"),
	BOOK_OF_THE_DEAD("Book of the dead", "book of the dead"),
	KHAREDSTS_MEMOIRS("Kharedst's memoirs", "kharedst's memoirs"),
	// more teleports the OSRS Wiki uses for runecrafting
	RING_OF_THE_ELEMENTS("Ring of the elements", "ring of the elements"),   // the four elemental altars
	MYTHICAL_CAPE("Mythical cape", "mythical cape"),                        // Myths' Guild: the wrath altar
	PENDANT_OF_ATES("Pendant of ates", "pendant of ates"),                  // Varlamore
	AMULET_OF_THE_EYE("Amulet of the eye", "amulet of the eye"),            // Temple of the Eye (GOTR)
	NECKLACE_OF_PASSAGE("Necklace of passage", "necklace of passage"),      // Wizards' Tower
	SKILLS_NECKLACE("Skills necklace", "skills necklace");                  // Crafting Guild bank

	private final String label;
	private final String[] names;
	/** Where this teleport lands {x, y, plane}; empty = not known (any teleport counts). */
	private int[][] landings = new int[0][];

	/** Within this many tiles of a landing spot counts as landed there. */
	static final int LANDING_RANGE = 5;

	static
	{
		SAILORS_AMULET.landings = new int[][]{{1942, 2757, 0}};   // the bank
		QUEST_CAPE.landings = new int[][]{{2729, 3348, 0}};       // Legends' Guild
	}

	/** You landed where this teleport takes you (or its landing is not known: any teleport counts). */
	public boolean landedAt(int x, int y, int plane)
	{
		if (landings.length == 0)
		{
			return true;
		}
		for (int[] l : landings)
		{
			if (l[2] == plane && Math.abs(l[0] - x) <= LANDING_RANGE && Math.abs(l[1] - y) <= LANDING_RANGE)
			{
				return true;
			}
		}
		return false;
	}

	TeleportItem(String label, String... names)
	{
		this.label = label;
		this.names = names;
	}

	/** Does this item name belong to this teleport (any charges / variant)? */
	public boolean matches(String itemName)
	{
		if (itemName == null)
		{
			return false;
		}
		String n = itemName.toLowerCase();
		for (String s : names)
		{
			if (n.startsWith(s))
			{
				return true;
			}
		}
		return false;
	}

	@Override
	public String toString()
	{
		return label;
	}
}
