package com.runecraftcompanion;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import net.runelite.client.util.Filepath;

/**
 * Saves Runecraft Companion data in its own file per account, in the plugin's data folder
 * (.runelite/plugin-data/runecraft-companion/&lt;account&gt;.json). Written straight to disk (no
 * RuneLite config sync), so nothing gets lost or overwritten. File access goes through RuneLite's
 * Filepath (the Plugin Hub rule). Call read / write off the game thread.
 */
public class CompanionStorage
{
	/**
	 * Everything we save for one account. The field names are the JSON names in the saved files:
	 * never rename them without a migration.
	 */
	public static class Data
	{
		RuneSession.Saved session;
		RuneTotals.Saved totals;
		DayLog.Saved history;
		TripTracker.Saved trips;
		EssenceCharges.Saved essence;
		// runes counted for the rune goal, per rune type (own counter, not cleared by the resets)
		java.util.Map<Integer, Integer> goalRunes;
		TripLocations.Saved tripPlaces;
		Integer craftRegion;   // map area of your last craft (the altar)
		// essence used in your last craft
		Integer lastEssence;
		// level goal bar: the goal level and the XP the bar starts from
		Integer goalStartLevel;
		Integer goalStartXp;
	}

	private final Filepath dir;

	/** @param dir the plugin's data folder */
	public CompanionStorage(Filepath dir)
	{
		this.dir = dir;
	}

	Filepath file(long accountHash)
	{
		return dir.joinSegment(accountHash + ".json");
	}

	/** null when there is no file yet. */
	public String read(long accountHash) throws IOException
	{
		Filepath f = file(accountHash);
		if (!f.exists())
		{
			return null;
		}
		StringBuilder sb = new StringBuilder();
		try (Reader r = f.openBufferedReader())
		{
			char[] buf = new char[8192];
			for (int n; (n = r.read(buf)) > 0; )
			{
				sb.append(buf, 0, n);
			}
		}
		return sb.toString();
	}

	/** Write to a temp file first, then replace, so a crash never leaves a broken file. */
	public void write(long accountHash, String json) throws IOException
	{
		dir.createDirectories();
		Filepath target = file(accountHash);
		Filepath tmp = dir.joinSegment(accountHash + ".json.tmp");
		tmp.write(json);
		try
		{
			tmp.moveTo(target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		}
		catch (AtomicMoveNotSupportedException e)
		{
			tmp.moveTo(target, StandardCopyOption.REPLACE_EXISTING);
		}
	}
}
