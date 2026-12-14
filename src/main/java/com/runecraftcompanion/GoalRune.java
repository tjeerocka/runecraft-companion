package com.runecraftcompanion;

import net.runelite.api.gameval.ItemID;

/** Rune type for the rune goal (setting). ANY = all rune types together. */
public enum GoalRune
{
	ANY("Any rune", 0),
	BLOOD("Blood", RuneIds.BLOOD_RUNE),
	SOUL("Soul", RuneIds.SOUL_RUNE),
	DEATH("Death", ItemID.DEATHRUNE),
	LAW("Law", ItemID.LAWRUNE),
	NATURE("Nature", ItemID.NATURERUNE),
	ASTRAL("Astral", ItemID.ASTRALRUNE),
	CHAOS("Chaos", ItemID.CHAOSRUNE),
	COSMIC("Cosmic", ItemID.COSMICRUNE),
	WRATH("Wrath", ItemID.WRATHRUNE),
	BODY("Body", ItemID.BODYRUNE),
	MIND("Mind", ItemID.MINDRUNE),
	AIR("Air", ItemID.AIRRUNE),
	WATER("Water", ItemID.WATERRUNE),
	EARTH("Earth", ItemID.EARTHRUNE),
	FIRE("Fire", ItemID.FIRERUNE),
	MIST("Mist", ItemID.MISTRUNE),
	DUST("Dust", ItemID.DUSTRUNE),
	MUD("Mud", ItemID.MUDRUNE),
	SMOKE("Smoke", ItemID.SMOKERUNE),
	STEAM("Steam", ItemID.STEAMRUNE),
	LAVA("Lava", ItemID.LAVARUNE),
	SUNFIRE("Sunfire", ItemID.SUNFIRERUNE),
	AETHER("Aether", ItemID.AETHERRUNE);

	private final String name;
	private final int itemId;

	GoalRune(String name, int itemId)
	{
		this.name = name;
		this.itemId = itemId;
	}

	/** Item ID of the rune, 0 for any rune. */
	public int getItemId()
	{
		return itemId;
	}

	/** Short text for the panel: "blood", "water", or "runes" for any rune. */
	public String shortName()
	{
		return this == ANY ? "runes" : name.toLowerCase();
	}

	@Override
	public String toString()
	{
		return name;
	}
}
