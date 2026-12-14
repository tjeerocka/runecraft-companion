package com.runecraftcompanion;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.util.Filepath;

/**
 * Record path (Developer setting): every new tile you stand on. When it is turned off the walk is
 * written to the plugin's data folder (paths/...txt), off the game thread, with the corners per
 * piece, so they can be built in (CompanionPaths) and the line follows the real way.
 */
final class PathRecorder
{
	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

	private final List<int[]> recording = new ArrayList<>();

	/** Every tick: add your tile while recording; save the walk once recording is turned off. */
	void onTick(boolean on, WorldPoint at, RecordPiece piece, Filepath dir, Executor io, Warnings warnings)
	{
		if (!on)
		{
			save(piece, dir, io, warnings);
			return;
		}
		if (at == null)
		{
			return;
		}
		int[] last = recording.isEmpty() ? null : recording.get(recording.size() - 1);
		if (last == null || last[0] != at.getX() || last[1] != at.getY() || last[2] != at.getPlane())
		{
			recording.add(new int[]{at.getX(), at.getY(), at.getPlane()});
		}
	}

	/** The tiles walked while recording (for the yellow trail). */
	List<int[]> walk()
	{
		return recording;
	}

	/** Write the recorded walk (if any) and start empty again. */
	void save(RecordPiece piece, Filepath dir, Executor io, Warnings warnings)
	{
		if (recording.isEmpty())
		{
			return;
		}
		String name = (piece == null ? RecordPiece.OTHER : piece).file + "-" + LocalDateTime.now().format(STAMP) + ".txt";
		String text = text(piece, recording);
		recording.clear();
		if (dir == null)
		{
			warnings.chatLine("<col=ff3030>RC Companion:</col> could not save the path (no data folder)");
			return;
		}
		io.execute(() ->
		{
			try
			{
				Filepath folder = dir.joinSegment("paths");
				folder.createDirectories();
				folder.joinSegment(name).write(text);
				warnings.chatLine("<col=00dcff>RC Companion:</col> path saved: plugin-data/runecraft-companion/paths/" + name);
			}
			catch (IOException | RuntimeException e)
			{
				warnings.chatLine("<col=ff3030>RC Companion:</col> could not save the path");
			}
		});
	}

	/** The file: the corners per piece (a cave or climb starts a new piece), then every tile. */
	static String text(RecordPiece piece, List<int[]> walk)
	{
		StringBuilder sb = new StringBuilder("# Runecraft Companion recorded path: " + piece + "\n# x, y, plane\n"
			+ "# corners per piece (a cave / climb starts a new piece)\n");
		for (List<int[]> part : CompanionPaths.pieces(walk))
		{
			sb.append("piece\n");
			for (int[] pt : part)
			{
				sb.append(pt[0]).append(", ").append(pt[1]).append(", ").append(pt[2]).append('\n');
			}
		}
		sb.append("# every tile\n");
		for (int[] pt : walk)
		{
			sb.append(pt[0]).append(", ").append(pt[1]).append(", ").append(pt[2]).append('\n');
		}
		return sb.toString();
	}
}
