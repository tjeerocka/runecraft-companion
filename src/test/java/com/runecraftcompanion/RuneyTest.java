package com.runecraftcompanion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;

/** Runey: what he floats on, and that every pose and effect draws. */
public class RuneyTest
{
	// one rune for every effect
	private static final int[] RUNES = {ItemID.BLOODRUNE, ItemID.LAVARUNE, ItemID.FIRERUNE, ItemID.WATERRUNE,
		ItemID.AIRRUNE, ItemID.EARTHRUNE, ItemID.NATURERUNE, ItemID.SOULRUNE, ItemID.COSMICRUNE, ItemID.DEATHRUNE,
		ItemID.LAWRUNE, 0};

	@Test
	public void theEffectFollowsTheRune()
	{
		assertEquals(RuneyEffect.BLOOD, RuneyEffect.of(ItemID.BLOODRUNE));
		assertEquals(RuneyEffect.LAVA, RuneyEffect.of(ItemID.LAVARUNE));
		assertEquals(RuneyEffect.FIRE, RuneyEffect.of(ItemID.SUNFIRERUNE));
		assertEquals(RuneyEffect.WATER, RuneyEffect.of(ItemID.STEAMRUNE));
		assertEquals(RuneyEffect.AIR, RuneyEffect.of(ItemID.DUSTRUNE));
		assertEquals(RuneyEffect.EARTH, RuneyEffect.of(ItemID.MUDRUNE));
		assertEquals(RuneyEffect.NATURE, RuneyEffect.of(ItemID.NATURERUNE));
		assertEquals(RuneyEffect.SOUL, RuneyEffect.of(ItemID.SOULRUNE));
		assertEquals(RuneyEffect.COSMIC, RuneyEffect.of(ItemID.ASTRALRUNE));
		assertEquals(RuneyEffect.SMOKE, RuneyEffect.of(ItemID.WRATHRUNE));
		// no element: a glow in the rune's colour; ZMI or nothing crafted yet (0): a golden glow
		assertEquals(RuneyEffect.GLOW, RuneyEffect.of(ItemID.LAWRUNE));
		assertEquals(Ui.runeTint(ItemID.LAWRUNE), RuneyEffect.glowColor(ItemID.LAWRUNE));
		assertEquals(RuneyEffect.GLOW, RuneyEffect.of(0));
		assertEquals(RuneyEffect.GLOW.color, RuneyEffect.glowColor(0));
	}

	@Test
	public void everyPoseAndEffectDraws()
	{
		assertTrue("Runey's pictures are missing", RuneyArt.ready());
		for (int rune : RUNES)
		{
			for (RuneyPainter.Pose pose : RuneyPainter.Pose.values())
			{
				for (int frame : new int[]{0, 13, 26, 77, 1_000_003})
				{
					for (int spitT : new int[]{0, 5, 9, 14})
					{
						BufferedImage img = new BufferedImage(120, 130, BufferedImage.TYPE_INT_ARGB);
						Graphics2D g = img.createGraphics();
						Point2D mouth = RuneyPainter.paint(g, 0, 0, 1, AccountType.MAIN, rune, pose, frame, spitT, null, null);
						g.dispose();
						String what = rune + " " + pose + " " + frame + " " + spitT;
						// his stone face is always there, and the mouth is on it
						assertTrue(what, alpha(img, 60, 50) > 200);
						assertTrue(what, mouth.getX() > 40 && mouth.getX() < 80 && mouth.getY() > 60 && mouth.getY() < 95);
					}
				}
			}
		}
	}

	@Test
	public void somethingFloatsUnderHim()
	{
		for (int rune : RUNES)
		{
			BufferedImage img = draw(AccountType.MAIN, rune, RuneyPainter.Pose.IDLE, 1);
			int seen = 0;
			for (int y = 98; y < 130; y++)
			{
				for (int x = 0; x < 120; x++)
				{
					seen += alpha(img, x, y) > 60 ? 1 : 0;
				}
			}
			assertTrue("nothing under Runey for rune " + rune, seen > 40);
		}
	}

	@Test
	public void headbandTakesTheAccountColour()
	{
		// a point on the band, left of the middle (the white stripes are elsewhere)
		int main = draw(AccountType.MAIN, 0, RuneyPainter.Pose.IDLE, 1).getRGB(45, 34);
		int hardcore = draw(AccountType.HARDCORE, 0, RuneyPainter.Pose.IDLE, 1).getRGB(45, 34);
		int group = draw(AccountType.GROUP, 0, RuneyPainter.Pose.IDLE, 1).getRGB(45, 34);
		assertNotEquals(main, hardcore);
		assertNotEquals(hardcore, group);
		for (AccountType type : AccountType.values())
		{
			assertNotNull(RuneyArt.band(type, 1.5));
		}
	}

	@Test
	public void spitLeansBackThenForward()
	{
		assertEquals(-8, RuneyPainter.lean(RuneyPainter.Pose.SPIT_RIGHT, 0), 0);
		assertEquals(5, RuneyPainter.lean(RuneyPainter.Pose.SPIT_RIGHT, 5), 0);
		assertEquals(8, RuneyPainter.lean(RuneyPainter.Pose.SPIT_LEFT, 0), 0);
		assertEquals(0, RuneyPainter.lean(RuneyPainter.Pose.SPIT_RIGHT, 15), 0);
		assertEquals(0, RuneyPainter.lean(RuneyPainter.Pose.CHEER, 2), 0);

		// the drop leaves from the side he spits to
		BufferedImage img = new BufferedImage(120, 130, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		Point2D right = RuneyPainter.paint(g, 0, 0, 1, AccountType.MAIN, 0, RuneyPainter.Pose.SPIT_RIGHT, 0, 5, null, null);
		Point2D left = RuneyPainter.paint(g, 0, 0, 1, AccountType.MAIN, 0, RuneyPainter.Pose.SPIT_LEFT, 0, 5, null, null);
		g.dispose();
		assertTrue(right.getX() > 60);
		assertTrue(left.getX() < 60);
	}

	@Test
	public void smallPicturesForSmallRuney()
	{
		// drawn small, Runey uses smaller copies (smooth edges); drawn big, the pictures themselves
		assertEquals(180, RuneyArt.get("stone", 1.5).getWidth());
		assertEquals(180, RuneyArt.get("stone", 3).getWidth());
		BufferedImage small = RuneyArt.get("stone", 0.6);
		assertEquals(72, small.getWidth());
		assertTrue(small == RuneyArt.get("stone", 0.6));   // made once
	}

	private static BufferedImage draw(AccountType type, int rune, RuneyPainter.Pose pose, double scale)
	{
		BufferedImage img = new BufferedImage((int) (120 * scale), (int) (130 * scale), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		RuneyPainter.paint(g, 0, 0, scale, type, rune, pose, 0, 0, null, null);
		g.dispose();
		return img;
	}

	private static int alpha(BufferedImage img, int x, int y)
	{
		return img.getRGB(x, y) >>> 24;
	}
}
