package com.runecraftcompanion;

import net.runelite.api.gameval.ItemID;

/**
 * Runic extracts from the Scar essence mine (OSRS Wiki). Each extract used gives a flat number of
 * extra runes. Those runes do not get the Raiments / lantern / blood essence bonus, so they are left
 * out when the plugin works out the bonus runes and the blood essence charges used.
 */
enum RunicExtract
{
	// item, extra runes per extract, coins paid to Hagus per extract
	WARPED(ItemID.SCAR_EXTRACT_WARPED, 250, 1_250),      // air, mind, water, earth, fire, body
	TWISTED(ItemID.SCAR_EXTRACT_TWISTED, 60, 6_000),     // combination runes, cosmic, chaos, sunfire
	MANGLED(ItemID.SCAR_EXTRACT_MANGLED, 60, 12_000),    // nature, law, astral, death
	SCARRED(ItemID.SCAR_EXTRACT_SCARRED, 60, 24_000);    // blood, soul, aether, wrath

	final int itemId;
	final int extraRunes;
	final int coins;

	RunicExtract(int itemId, int extraRunes, int coins)
	{
		this.itemId = itemId;
		this.extraRunes = extraRunes;
		this.coins = coins;
	}

	/** The extract with this item ID, or null. */
	static RunicExtract of(int itemId)
	{
		for (RunicExtract e : values())
		{
			if (e.itemId == itemId)
			{
				return e;
			}
		}
		return null;
	}
}
