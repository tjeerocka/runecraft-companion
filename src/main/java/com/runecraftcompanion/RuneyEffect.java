package com.runecraftcompanion;

import java.awt.Color;
import net.runelite.api.gameval.ItemID;

/**
 * What Runey floats on: the element of the rune you craft now.
 * Combination runes use the closest element; runes without one get a glow in their colour.
 */
enum RuneyEffect
{
	BLOOD(new Color(200, 30, 40)),
	LAVA(new Color(255, 120, 30)),
	FIRE(new Color(255, 140, 40)),
	WATER(new Color(60, 140, 230)),
	AIR(new Color(220, 232, 245)),
	EARTH(new Color(150, 120, 90)),
	NATURE(new Color(90, 190, 80)),
	SOUL(new Color(170, 140, 255)),
	COSMIC(new Color(140, 110, 255)),
	SMOKE(new Color(110, 100, 120)),
	GLOW(new Color(255, 214, 120));

	/** The colour of the light under Runey. */
	final Color color;

	RuneyEffect(Color color)
	{
		this.color = color;
	}

	/** The effect for a rune item ID (0 or unknown: a glow). */
	static RuneyEffect of(int runeId)
	{
		switch (runeId)
		{
			case ItemID.BLOODRUNE:
				return BLOOD;
			case ItemID.LAVARUNE:
				return LAVA;
			case ItemID.FIRERUNE:
			case ItemID.SUNFIRERUNE:
				return FIRE;
			case ItemID.WATERRUNE:
			case ItemID.MISTRUNE:
			case ItemID.STEAMRUNE:
				return WATER;
			case ItemID.AIRRUNE:
			case ItemID.DUSTRUNE:
				return AIR;
			case ItemID.EARTHRUNE:
			case ItemID.MUDRUNE:
				return EARTH;
			case ItemID.NATURERUNE:
				return NATURE;
			case ItemID.SOULRUNE:
				return SOUL;
			case ItemID.COSMICRUNE:
			case ItemID.ASTRALRUNE:
				return COSMIC;
			case ItemID.DEATHRUNE:
			case ItemID.WRATHRUNE:
			case ItemID.SMOKERUNE:
				return SMOKE;
			default:
				return GLOW;
		}
	}

	/** The colour of the glow for runes without an element (law, mind, body, chaos, ...). */
	static Color glowColor(int runeId)
	{
		return runeId > 0 ? Ui.runeTint(runeId) : GLOW.color;
	}
}
