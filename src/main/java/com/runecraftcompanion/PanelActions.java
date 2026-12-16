package com.runecraftcompanion;

import javax.swing.JLabel;

/**
 * What the side panel's buttons and dropdowns do, and what it remembers.
 * The plugin's side panel does the real work; previews and tests can do nothing.
 */
interface PanelActions
{
	void togglePause();

	void resetRates();

	void resetRuneCount();

	void resetBonusRunes();

	void resetTrips();

	void resetAll();

	/** Count the rune goal from 0 again. */
	void clearGoal();

	/** Trips dropdown: "" = where you craft now, "*" = all trips, else a place. */
	String tripFilter();

	void setTripFilter(String key);

	/** History dropdown: 0 = all runes, else a rune item ID. */
	int historyFilter();

	void setHistoryFilter(int itemId);

	/** A part you can fold: open or not (remembered). */
	boolean isOpen(String key, boolean byDefault);

	void setOpen(String key, boolean open);

	/** A remembered choice, like the open tab. Null when never chosen. */
	String choice(String key);

	void setChoice(String key, String value);

	/** Show the game icon of an item in the label, drawn at this size (36 x 32 is the real size). */
	void icon(JLabel label, int itemId, int width, int height);
}
