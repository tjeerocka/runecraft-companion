package com.runecraftcompanion;

/**
 * When the helpers (highlights, line, arrow, energy warning) run: after Runecraft XP at an altar
 * this login, until 10 minutes without any; or at login when you are dressed to runecraft
 * (full Raiments, a lit lantern and an essence pouch), for 5 minutes. Counting and the panel
 * always run. Time is passed in, so this is easy to test.
 */
final class HelperWindow
{
	/** Logged in dressed to runecraft but no Runecraft XP: the helpers stop after this. */
	static final long GEAR_START_MILLIS = 5 * 60_000L;
	/** The helpers stay on this long after Runecraft XP. */
	static final long HELPERS_MILLIS = 10 * 60_000L;
	/** Ticks after login to look at your gear (it arrives a moment after the login). */
	static final int GEAR_CHECK_TICKS = 10;

	private long lastXpMillis = -1;
	private long gearStartMillis = -1;
	private int gearCheckTicks;
	private boolean loggedOut = true;

	void onLoggedIn()
	{
		if (loggedOut)
		{
			loggedOut = false;
			gearCheckTicks = GEAR_CHECK_TICKS;
		}
	}

	/** Logged out: the helpers and the overlay wait for the next login / Runecraft XP. */
	void onLoggedOut()
	{
		lastXpMillis = -1;
		gearStartMillis = -1;
		gearCheckTicks = 0;
		loggedOut = true;
	}

	/** Runecraft XP at an altar (not a lamp or a quest reward). */
	void onRunecraftXp(long now)
	{
		lastXpMillis = now;
	}

	/** Every tick: in the first ticks after login, see if you are dressed to runecraft. */
	void onTick(boolean dressedToRunecraft, long now)
	{
		if (gearCheckTicks > 0)
		{
			gearCheckTicks--;
			if (dressedToRunecraft)
			{
				gearStartMillis = now;
				gearCheckTicks = 0;
			}
		}
	}

	boolean isOn(long now)
	{
		return (lastXpMillis >= 0 && now - lastXpMillis <= HELPERS_MILLIS)
			|| (gearStartMillis >= 0 && now - gearStartMillis <= GEAR_START_MILLIS);
	}

	/** You gained Runecraft XP at an altar this login (the overlay only shows after that). */
	boolean runecraftedThisLogin()
	{
		return lastXpMillis >= 0;
	}
}
