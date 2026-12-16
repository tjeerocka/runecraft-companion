package com.runecraftcompanion;

import net.runelite.api.gameval.InterfaceID;

/**
 * Teleports for the bank / altar highlight (setting). Items are matched by name, so all charges and
 * variants work ("*" in front: the name may be anywhere, for the max cape variants). Tablets that have
 * a spell too also light up the spell in your spellbook. The enum names are saved in the settings:
 * never rename them, only add new ones at the end.
 */
public enum TeleportItem
{
	NONE("None"),
	SAILORS_AMULET("Sailors' amulet", "sailors' amulet", "sailor's amulet"),
	QUEST_CAPE("Quest point cape", "quest point cape"),
	CRAFTING_CAPE("Crafting cape", "crafting cape"),
	RUNECRAFT_CAPE("Runecraft cape", "runecraft cape"),
	CONSTRUCTION_CAPE("Construction cape", "construct. cape"),
	MAX_CAPE("Max cape", "*max cape"),
	ARDOUGNE_CLOAK("Ardougne cloak", "ardougne cloak", "ardougne max cape"),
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
	MYTHICAL_CAPE("Mythical cape", "mythical cape", "mythical max cape"),  // Myths' Guild: the wrath altar
	PENDANT_OF_ATES("Pendant of ates", "pendant of ates"),                  // Varlamore
	AMULET_OF_THE_EYE("Amulet of the eye", "amulet of the eye"),            // Temple of the Eye (GOTR)
	NECKLACE_OF_PASSAGE("Necklace of passage", "necklace of passage"),      // Wizards' Tower
	SKILLS_NECKLACE("Skills necklace", "skills necklace"),                  // Crafting Guild bank
	// tablets and spells (the spell lights up in your spellbook)
	HOUSE("House teleport (tab or spell)", "teleport to house"),            // your house: pool, jewellery box, portals
	VARROCK("Varrock teleport (tab or spell)", "varrock teleport"),         // Varrock bank, earth altar
	LUMBRIDGE("Lumbridge teleport (tab or spell)", "lumbridge teleport"),   // water altar
	FALADOR("Falador teleport (tab or spell)", "falador teleport"),         // Falador bank, air and mind altars
	CAMELOT("Camelot teleport (tab or spell)", "camelot teleport"),         // Seers' Village bank
	ARDOUGNE("Ardougne teleport (tab or spell)", "ardougne teleport"),      // Ardougne bank
	WEST_ARDOUGNE("West Ardougne teleport (tab or spell)", "west ardougne teleport"),   // death altar
	KOUREND("Kourend Castle teleport (tab or spell)", "kourend castle teleport"),       // Zeah
	CIVITAS("Civitas illa Fortis teleport (tab or spell)", "civitas illa fortis teleport"),   // Varlamore
	ARCEUUS_LIBRARY("Arceuus Library teleport (tab or spell)", "arceuus library teleport"),   // Arceuus bank
	MIND_ALTAR("Mind Altar teleport (tab or spell)", "mind altar teleport"),            // the mind altar
	OURANIA("Ourania teleport (tab or spell)", "ourania teleport"),         // ZMI
	MOONCLAN("Moonclan / Lunar Isle teleport (tab or spell)", "moonclan teleport", "lunar isle teleport"),   // astral altar
	BURNING_AMULET("Burning amulet", "burning amulet");                     // chaos altar (Chaos Temple)

	private final String label;
	private final String[] names;
	/** Where this teleport lands {x, y, plane}; empty = not known (any teleport counts). */
	private int[][] landings = new int[0][];
	/** The spell in the spellbook (0 = no spell). */
	private int spell;

	/** Within this many tiles of a landing spot counts as landed there. */
	static final int LANDING_RANGE = 5;

	static
	{
		SAILORS_AMULET.landings = new int[][]{{1942, 2757, 0}};   // the bank
		QUEST_CAPE.landings = new int[][]{{2729, 3348, 0}};       // Legends' Guild

		HOUSE.spell = InterfaceID.MagicSpellbook.TELEPORT_TO_YOUR_HOUSE;
		VARROCK.spell = InterfaceID.MagicSpellbook.VARROCK_TELEPORT;
		LUMBRIDGE.spell = InterfaceID.MagicSpellbook.LUMBRIDGE_TELEPORT;
		FALADOR.spell = InterfaceID.MagicSpellbook.FALADOR_TELEPORT;
		CAMELOT.spell = InterfaceID.MagicSpellbook.CAMELOT_TELEPORT;
		ARDOUGNE.spell = InterfaceID.MagicSpellbook.ARDOUGNE_TELEPORT;
		WEST_ARDOUGNE.spell = InterfaceID.MagicSpellbook.TELEPORT_WEST_ARDOUGNE;
		KOUREND.spell = InterfaceID.MagicSpellbook.KOUREND_TELEPORT;
		CIVITAS.spell = InterfaceID.MagicSpellbook.FORTIS_TELEPORT;
		ARCEUUS_LIBRARY.spell = InterfaceID.MagicSpellbook.TELEPORT_ARCEUUS_LIBRARY;
		MIND_ALTAR.spell = InterfaceID.MagicSpellbook.TELEPORT_MIND_ALTAR;
		OURANIA.spell = InterfaceID.MagicSpellbook.OURANIA_TELEPORT;
		MOONCLAN.spell = InterfaceID.MagicSpellbook.TELE_MOONCLAN;
	}

	/** The spellbook button of this teleport, or 0 when it has no spell. */
	public int spell()
	{
		return spell;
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
			if (s.startsWith("*") ? n.contains(s.substring(1)) : n.startsWith(s))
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
