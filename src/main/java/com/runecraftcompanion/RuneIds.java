package com.runecraftcompanion;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.api.gameval.ItemID;

/**
 * Item IDs the plugin counts, from RuneLite's gameval constants (the hub guide asks for these
 * instead of plain numbers).
 */
public final class RuneIds
{
	private RuneIds()
	{
	}

	public static final int BLOOD_RUNE = ItemID.BLOODRUNE;
	public static final int SOUL_RUNE = ItemID.SOULRUNE;

	// Essence. Dark essence fragments are one stackable item (the game calls it "big blank rune").
	public static final int DENSE_ESSENCE_BLOCK = ItemID.ARCEUUS_ESSENCE_BLOCK;
	public static final int DARK_ESSENCE_BLOCK = ItemID.ARCEUUS_ESSENCE_BLOCK_DARK;
	public static final int DARK_ESSENCE_FRAGMENTS = ItemID.BIGBLANKRUNE;
	public static final int RUNE_ESSENCE = ItemID.BLANKRUNE;
	public static final int PURE_ESSENCE = ItemID.BLANKRUNE_HIGH;
	public static final int DAEYALT_ESSENCE = ItemID.BLANKRUNE_DAEYALT;
	public static final int GUARDIAN_ESSENCE = ItemID.GOTR_GUARDIAN_ESSENCE;   // Guardians of the Rift

	/** Essence you take from the bank (highlighted in the bank). */
	static final int[] BANK_ESSENCE = {PURE_ESSENCE, RUNE_ESSENCE, DAEYALT_ESSENCE};

	/** Essence that is used up at an altar. None left = end of a trip. */
	public static boolean isTripEssence(int itemId)
	{
		return itemId == DENSE_ESSENCE_BLOCK || itemId == DARK_ESSENCE_BLOCK
			|| itemId == DARK_ESSENCE_FRAGMENTS || itemId == RUNE_ESSENCE
			|| itemId == PURE_ESSENCE || itemId == DAEYALT_ESSENCE
			|| itemId == GUARDIAN_ESSENCE;
	}

	public static final int BLOOD_ESSENCE = ItemID.BLOOD_ESSENCE_INACTIVE;
	public static final int BLOOD_ESSENCE_ACTIVE = ItemID.BLOOD_ESSENCE_ACTIVE;

	public static final int CHISEL = ItemID.CHISEL;

	/** All rune types the plugin counts, in display order. */
	public static final Map<Integer, String> RUNES;

	static
	{
		Map<Integer, String> m = new LinkedHashMap<>();
		m.put(BLOOD_RUNE, "Blood");
		m.put(SOUL_RUNE, "Soul");
		m.put(ItemID.DEATHRUNE, "Death");
		m.put(ItemID.LAWRUNE, "Law");
		m.put(ItemID.NATURERUNE, "Nature");
		m.put(ItemID.ASTRALRUNE, "Astral");
		m.put(ItemID.CHAOSRUNE, "Chaos");
		m.put(ItemID.COSMICRUNE, "Cosmic");
		m.put(ItemID.WRATHRUNE, "Wrath");
		m.put(ItemID.BODYRUNE, "Body");
		m.put(ItemID.MINDRUNE, "Mind");
		m.put(ItemID.AIRRUNE, "Air");
		m.put(ItemID.WATERRUNE, "Water");
		m.put(ItemID.EARTHRUNE, "Earth");
		m.put(ItemID.FIRERUNE, "Fire");
		m.put(ItemID.MISTRUNE, "Mist");
		m.put(ItemID.DUSTRUNE, "Dust");
		m.put(ItemID.MUDRUNE, "Mud");
		m.put(ItemID.SMOKERUNE, "Smoke");
		m.put(ItemID.STEAMRUNE, "Steam");
		m.put(ItemID.LAVARUNE, "Lava");
		m.put(ItemID.SUNFIRERUNE, "Sunfire");   // Shrine of Ralos (Varlamore)
		m.put(ItemID.AETHERRUNE, "Aether");     // Cosmic altar with soul runes and aether catalysts
		RUNES = Collections.unmodifiableMap(m);
	}

	public static boolean isRune(int itemId)
	{
		return RUNES.containsKey(itemId);
	}

	/** Combination runes: made at the air, water, earth or fire altar. */
	static boolean isCombinationRune(int itemId)
	{
		return itemId == ItemID.MISTRUNE || itemId == ItemID.DUSTRUNE || itemId == ItemID.MUDRUNE
			|| itemId == ItemID.SMOKERUNE || itemId == ItemID.STEAMRUNE || itemId == ItemID.LAVARUNE;
	}
}
