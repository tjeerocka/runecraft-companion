package com.runecraftcompanion;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;

/**
 * Draws Runey: he floats on the element of the rune you craft, waves, cheers (shades up) and spits.
 * Everything is drawn in design units (Runey is 120 x 130 units, like art/runey/runey-layers.html).
 * Animation comes from a frame counter (12.5 frames a second), so the painter keeps no state.
 */
final class RuneyPainter
{
	static final double WIDTH = 120;
	static final double HEIGHT = 130;

	enum Pose
	{
		IDLE, CHEER, SPIT_RIGHT, SPIT_LEFT
	}

	private static final Color ARM_EDGE = new Color(69, 65, 62);
	private static final Color ARM = new Color(169, 165, 160);
	private static final BasicStroke ARM_EDGE_STROKE = new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
	private static final BasicStroke ARM_STROKE = new BasicStroke(4.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND,
		10f, new float[]{3.2f, 1.5f}, 0f);
	private static final Color BLOOD_DROP = new Color(194, 28, 36);
	private static final Color BUBBLE_EDGE = new Color(214, 238, 255);
	private static final Color WIND = new Color(232, 242, 255, 210);
	private static final Color STAR = new Color(255, 243, 196);
	private static final Path2D DROP = drop();
	private static final Path2D STAR_SHAPE = star();

	private RuneyPainter()
	{
	}

	/**
	 * Draw Runey with his top left corner at (x, y), 'scale' pixels per design unit.
	 * @param spitT frames since the spit started (spit poses only)
	 * @param hat a partyhat for mains (or null) and its visible part
	 * @return the mouth, in the same pixels as (x, y): where a spit drop starts
	 */
	static Point2D paint(Graphics2D g, double x, double y, double scale, AccountType type, int runeId,
		Pose pose, int frame, int spitT, BufferedImage hat, Rectangle hatBounds)
	{
		Point2D mouth = new Point2D.Double(x + 67.4 * scale, y + 81.2 * scale);
		if (!RuneyArt.ready())
		{
			return mouth;
		}
		Graphics2D d = (Graphics2D) g.create();
		double ppu = Math.abs(g.getTransform().getScaleX()) * scale;   // device pixels per unit
		d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		d.translate(x, y);
		d.scale(scale, scale);

		RuneyEffect effect = RuneyEffect.of(runeId);
		boolean cheer = pose == Pose.CHEER;
		double lift = cheer ? -10 - Math.abs(Math.sin(frame / 4.0)) * 5 : -6 + Math.sin(frame * 2 * Math.PI / 30) * 2;

		glowUnder(d, effect == RuneyEffect.GLOW ? RuneyEffect.glowColor(runeId) : effect.color, lift);

		// the body floats; the spit poses lean back and snap forward
		AffineTransform body = AffineTransform.getTranslateInstance(0, lift);
		double lean = lean(pose, spitT);
		if (lean != 0)
		{
			body.rotate(Math.toRadians(lean), 60, 96);
		}
		Graphics2D b = (Graphics2D) d.create();
		b.transform(body);
		effect(b, effect, runeId, frame, ppu);
		arms(b, pose, frame);
		layer(b, "stone", 0, 0, WIDTH, HEIGHT, ppu);
		drawImage(b, RuneyArt.band(type, ppu), 0, 0, WIDTH, HEIGHT);
		layer(b, "face", 0, 0, WIDTH, HEIGHT, ppu);
		if (cheer)
		{
			// he pushes his shades up and you see his eyes
			layer(b, "eyes", 0, 0, WIDTH, HEIGHT, ppu);
			Graphics2D s = (Graphics2D) b.create();
			s.translate(0, -16);
			s.rotate(Math.toRadians(-5), 60, 50);
			layer(s, "shades", 0, 0, WIDTH, HEIGHT, ppu);
			s.dispose();
		}
		else
		{
			layer(b, "shades", 0, 0, WIDTH, HEIGHT, ppu);
		}
		mouth(b, pose, spitT, ppu);
		gloves(b, pose, frame, ppu);
		if (hat != null && hatBounds != null)
		{
			drawHat(b, 60, 31, hat, hatBounds, 36, -10);
		}
		b.dispose();
		d.dispose();

		// where the spit leaves the mouth (the left spit uses the mirrored mouth)
		Point2D m = new Point2D.Double(pose == Pose.SPIT_LEFT ? 52.6 : 67.4, 81.2);
		body.transform(m, m);
		return new Point2D.Double(x + m.getX() * scale, y + m.getY() * scale);
	}

	/** Spit: lean back, snap forward, hold, back up (degrees; the left spit leans the other way). */
	static double lean(Pose pose, int t)
	{
		if ((pose != Pose.SPIT_RIGHT && pose != Pose.SPIT_LEFT) || t < 0 || t >= 15)
		{
			return 0;
		}
		double a = t < 4 ? -8 : t < 7 ? 5 : t < 11 ? 3 : 0;
		return pose == Pose.SPIT_LEFT ? -a : a;
	}

	private static void glowUnder(Graphics2D d, Color c, double lift)
	{
		// a light on the ground in the effect's colour, smaller when he floats higher
		double size = 20 + lift;
		Graphics2D s = (Graphics2D) d.create();
		s.translate(60, 125);
		s.scale(1, 0.2);
		s.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), (float) Math.max(6, size),
			new float[]{0f, 1f}, new Color[]{alpha(c, 120), alpha(c, 0)}));
		s.fill(new Ellipse2D.Double(-size, -size, size * 2, size * 2));
		s.dispose();
	}

	private static void arms(Graphics2D b, Pose pose, int frame)
	{
		switch (pose)
		{
			case CHEER:
			{
				double pump = 3 * Math.sin(frame * 1.3);
				arm(b, 29, 64, 15, 52, 20, 38 + pump);
				arm(b, 91, 64, 105, 52, 100, 38 - pump);
				break;
			}
			case SPIT_RIGHT:
			case SPIT_LEFT:
				arm(b, 29, 67, 17, 71, 16, 80);
				arm(b, 91, 67, 103, 71, 104, 80);
				break;
			default:
			{
				double w = wave(frame);
				arm(b, 29, 69, 17, 79, 21, 90);
				arm(b, 91, 65, 103, 57, 101 + 1.5 * w, 42 - Math.abs(w));
			}
		}
	}

	private static void gloves(Graphics2D b, Pose pose, int frame, double ppu)
	{
		switch (pose)
		{
			case CHEER:
			{
				double pump = 3 * Math.sin(frame * 1.3);
				glove(b, "hand", 20, 34 + pump, -16, ppu);
				glove(b, "hand", 100, 34 - pump, 16, ppu);
				break;
			}
			case SPIT_RIGHT:
			case SPIT_LEFT:
				glove(b, "fist", 16, 83, 0, ppu);
				glove(b, "fist", 104, 83, 0, ppu);
				break;
			default:
			{
				double w = wave(frame);
				glove(b, "fist", 21, 93, -20, ppu);
				glove(b, "hand", 101 + 1.5 * w, 38 - Math.abs(w), 12 + 16 * w, ppu);
			}
		}
	}

	/** Waving: two seconds of waving every eight seconds, else the hand stays up. */
	static double wave(int frame)
	{
		int t = Math.floorMod(frame, 100);
		return t < 25 ? Math.sin(t * 0.5) : 0;
	}

	/** An arm: a dark edge with light segments on top (like a bendy straw). */
	private static void arm(Graphics2D b, double x1, double y1, double cx, double cy, double x2, double y2)
	{
		QuadCurve2D curve = new QuadCurve2D.Double(x1, y1, cx, cy, x2, y2);
		b.setColor(ARM_EDGE);
		b.setStroke(ARM_EDGE_STROKE);
		b.draw(curve);
		b.setColor(ARM);
		b.setStroke(ARM_STROKE);
		b.draw(curve);
	}

	private static void glove(Graphics2D b, String name, double x, double y, double degrees, double ppu)
	{
		Graphics2D h = (Graphics2D) b.create();
		h.translate(x, y);
		h.rotate(Math.toRadians(degrees));
		if (name.equals("hand"))
		{
			layer(h, name, -10, -15, 20, 24, ppu);
		}
		else
		{
			layer(h, name, -8, -8, 16, 18, ppu);
		}
		h.dispose();
	}

	private static void mouth(Graphics2D b, Pose pose, int spitT, double ppu)
	{
		boolean spitting = (pose == Pose.SPIT_RIGHT || pose == Pose.SPIT_LEFT) && spitT >= 0 && spitT < 11;
		if (pose == Pose.CHEER)
		{
			layer(b, "mouth_open", 0, 0, WIDTH, HEIGHT, ppu);
		}
		else if (spitting && pose == Pose.SPIT_LEFT)
		{
			// the same pout, on the other side of his face
			Graphics2D m = (Graphics2D) b.create();
			m.translate(120, 0);
			m.scale(-1, 1);
			layer(m, "mouth_spit", 0, 0, WIDTH, HEIGHT, ppu);
			m.dispose();
		}
		else
		{
			layer(b, spitting ? "mouth_spit" : "mouth_smile", 0, 0, WIDTH, HEIGHT, ppu);
		}
	}

	// ---------- what he floats on ----------

	private static void effect(Graphics2D b, RuneyEffect effect, int runeId, int f, double ppu)
	{
		switch (effect)
		{
			case BLOOD:
				layer(b, "fx_blood", 0, 0, WIDTH, HEIGHT, ppu);
				drips(b, f);
				break;
			case LAVA:
				layer(b, "fx_lava", 0, 0, WIDTH, HEIGHT, ppu);
				lavaBlobs(b, f, ppu);
				embers(b, f, new Color(255, 200, 110));
				break;
			case FIRE:
				flicker(b, "fx_fire", f, ppu);
				embers(b, f, new Color(255, 190, 80));
				break;
			case WATER:
				layer(b, "fx_water", 0, 0, WIDTH, HEIGHT, ppu);
				bubbles(b, f);
				break;
			case AIR:
				wind(b, f);
				layer(b, "fx_cloud", 0, 0, WIDTH, HEIGHT, ppu);
				break;
			case EARTH:
				rocks(b, f, ppu, true);
				layer(b, "fx_earth", 0, 0, WIDTH, HEIGHT, ppu);
				rocks(b, f, ppu, false);
				break;
			case NATURE:
				layer(b, "fx_vines", 0, 0, WIDTH, HEIGHT, ppu);
				leaves(b, f, ppu);
				break;
			case SOUL:
				flicker(b, "fx_soul", f, ppu);
				embers(b, f, new Color(217, 204, 255));
				break;
			case COSMIC:
				layer(b, "fx_nebula", 0, 0, WIDTH, HEIGHT, ppu);
				stars(b, f, STAR);
				break;
			case SMOKE:
				flicker(b, "fx_smoke", f, ppu);
				puffs(b, f);
				break;
			default:
				glow(b, f, RuneyEffect.glowColor(runeId));
		}
	}

	/** Flames move: they stretch and sway a little from where they touch Runey. */
	private static void flicker(Graphics2D b, String name, int f, double ppu)
	{
		Graphics2D s = (Graphics2D) b.create();
		double sy = 1 + 0.05 * Math.sin(f * 0.9) + 0.03 * Math.sin(f * 2.1);
		double sx = 1 + 0.02 * Math.sin(f * 1.3);
		s.translate(60, 80);
		s.scale(sx, sy);
		s.shear(0.03 * Math.sin(f * 0.7), 0);
		s.translate(-60, -80);
		layer(s, name, 0, 0, WIDTH, HEIGHT, ppu);
		s.dispose();
	}

	/** Blood drips off the tips and falls. */
	private static void drips(Graphics2D b, int f)
	{
		double[][] tips = {{48.4, 113, 17, 0}, {64.4, 120, 21, 7}, {79.4, 107.6, 19, 12}};
		for (double[] tip : tips)
		{
			double p = Math.floorMod((int) (f + tip[3]), (int) tip[2]) / tip[2];
			double y = tip[1] + p * p * 16;
			dropAt(b, tip[0], y, 0.6 + 0.3 * p, 1 - p * p, BLOOD_DROP);
		}
	}

	private static void dropAt(Graphics2D b, double x, double y, double size, double alpha, Color c)
	{
		Graphics2D s = (Graphics2D) b.create();
		s.translate(x, y);
		s.scale(size, size);
		s.setColor(alpha(c, (int) (255 * Math.max(0, Math.min(1, alpha)))));
		s.fill(DROP);
		s.setColor(new Color(255, 255, 255, (int) (150 * Math.max(0, alpha))));
		s.fill(new Ellipse2D.Double(-1.4, -0.4, 1.2, 1.6));
		s.dispose();
	}

	private static void lavaBlobs(Graphics2D b, int f, double ppu)
	{
		double[][] at = {{18.8, 89.9}, {100.8, 84.2}, {89.2, 113.4}, {30.6, 115.6}};
		for (int i = 0; i < at.length; i++)
		{
			double bob = Math.sin(f * 0.25 + i * 1.7) * 2;
			layer(b, "lava_blob", at[i][0] - 6.8, at[i][1] - 5.9 + bob, 14, 14, ppu);
		}
	}

	/** Sparks that rise and fade. */
	private static void embers(Graphics2D b, int f, Color c)
	{
		double[] xs = {22, 98, 62, 40};
		for (int i = 0; i < xs.length; i++)
		{
			double p = Math.floorMod(f * 2 + i * 23, 60) / 60.0;
			double y = 112 - p * 50;
			double x = xs[i] + Math.sin(f * 0.2 + i) * 3;
			b.setColor(alpha(c, (int) (220 * (1 - p))));
			b.fill(new Ellipse2D.Double(x - 1.1, y - 1.1, 2.2, 2.2));
		}
	}

	private static void bubbles(Graphics2D b, int f)
	{
		double[][] bub = {{20, 3}, {99, 2.4}, {93, 2}, {28, 1.6}, {104, 1.2}};
		b.setStroke(new BasicStroke(0.9f));
		for (int i = 0; i < bub.length; i++)
		{
			double p = Math.floorMod(f + i * 13, 50) / 50.0;
			double y = 112 - p * 44;
			double x = bub[i][0] + Math.sin(f * 0.3 + i) * 2;
			double r = bub[i][1];
			int a = (int) (255 * Math.min(1, (1 - p) * 1.6));
			b.setColor(new Color(255, 255, 255, (int) (a * 0.15)));
			b.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
			b.setColor(alpha(BUBBLE_EDGE, a));
			b.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
		}
	}

	/** Wind lines that blow past. */
	private static void wind(Graphics2D b, int f)
	{
		b.setColor(WIND);
		// the dashes move along the lines (a dash phase must not be negative)
		b.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10f,
			new float[]{14f, 40f}, (float) (54 - (f * 2.2) % 54)));
		Path2D p = new Path2D.Double();
		p.moveTo(6, 80);
		p.curveTo(16, 72, 28, 78, 22, 84);
		p.moveTo(114, 70);
		p.curveTo(102, 62, 92, 70, 98, 76);
		p.moveTo(10, 112);
		p.curveTo(30, 106, 40, 116, 54, 113);
		p.moveTo(110, 114);
		p.curveTo(94, 108, 84, 118, 70, 116);
		b.draw(p);
	}

	/** Pebbles that circle under him: the ones behind the rock first, then the ones in front. */
	private static void rocks(Graphics2D b, int f, double ppu, boolean behind)
	{
		for (int i = 0; i < 4; i++)
		{
			double a = f * 0.05 + i * Math.PI / 2;
			if ((Math.sin(a) < 0) != behind)
			{
				continue;
			}
			double x = 60 + Math.cos(a) * 40;
			double y = 104 + Math.sin(a) * 9;
			double s = 0.8 + 0.25 * Math.sin(a);
			layer(b, "rock", x - 5.5 * s, y - 4.5 * s, 11 * s, 9 * s, ppu);
		}
	}

	/** Leaves that drift around him. */
	private static void leaves(Graphics2D b, int f, double ppu)
	{
		double[][] at = {{16, 82, -30}, {96, 76, 30}, {98, 110, 140}, {22, 112, -150}};
		for (int i = 0; i < at.length; i++)
		{
			Graphics2D s = (Graphics2D) b.create();
			s.translate(at[i][0] + Math.sin(f * 0.15 + i) * 3, at[i][1] + Math.cos(f * 0.12 + i * 2) * 2);
			s.rotate(Math.toRadians(at[i][2] + Math.sin(f * 0.2 + i) * 20));
			layer(s, "leaf", -8, -6, 16, 12, ppu);
			s.dispose();
		}
	}

	/** Stars that twinkle. */
	private static void stars(Graphics2D b, int f, Color c)
	{
		double[][] at = {{18, 80}, {102, 76}, {84, 112}, {36, 114}, {60, 120}};
		for (int i = 0; i < at.length; i++)
		{
			double s = 0.4 + 0.6 * Math.abs(Math.sin(f * 0.25 + i * 1.3));
			Graphics2D g = (Graphics2D) b.create();
			g.translate(at[i][0], at[i][1]);
			g.scale(s, s);
			g.setColor(c);
			g.fill(STAR_SHAPE);
			g.dispose();
		}
	}

	/** Smoke puffs that grow and fade as they rise. */
	private static void puffs(Graphics2D b, int f)
	{
		double[] xs = {30, 90, 60};
		for (int i = 0; i < xs.length; i++)
		{
			double p = Math.floorMod(f + i * 17, 52) / 52.0;
			double r = 3 + p * 5;
			double y = 108 - p * 36;
			b.setColor(new Color(160, 150, 175, (int) (150 * (1 - p))));
			b.fill(new Ellipse2D.Double(xs[i] - r, y - r, r * 2, r * 2));
		}
	}

	/** Runes without an element: a soft glow in the rune's colour, and a few sparkles. */
	private static void glow(Graphics2D b, int f, Color c)
	{
		Graphics2D s = (Graphics2D) b.create();
		s.setPaint(new RadialGradientPaint(new Point2D.Double(60, 96), 34f,
			new float[]{0f, 1f}, new Color[]{alpha(c, 150), alpha(c, 0)}));
		s.fill(new Ellipse2D.Double(26, 74, 68, 44));
		s.dispose();
		stars(b, f, c.brighter());
	}

	// ---------- small parts ----------

	private static void layer(Graphics2D g, String name, double x, double y, double w, double h, double ppu)
	{
		drawImage(g, RuneyArt.get(name, ppu), x, y, w, h);
	}

	private static void drawImage(Graphics2D g, BufferedImage img, double x, double y, double w, double h)
	{
		if (img == null)
		{
			return;
		}
		AffineTransform at = AffineTransform.getTranslateInstance(x, y);
		at.scale(w / img.getWidth(), h / img.getHeight());
		g.drawImage(img, at, null);
	}

	/** An item icon (the partyhat), its visible bottom-centre at (x, y), 'width' units wide, tilted. */
	private static void drawHat(Graphics2D g, double x, double y, BufferedImage img, Rectangle bounds, double width, double tilt)
	{
		double scale = width / bounds.width;
		Graphics2D h = (Graphics2D) g.create();
		h.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		h.rotate(Math.toRadians(tilt), x, y);
		h.translate(x - (bounds.x + bounds.width / 2.0) * scale, y - (bounds.y + bounds.height) * scale);
		h.scale(scale, scale);
		h.drawImage(img, 0, 0, null);
		h.dispose();
	}

	private static Color alpha(Color c, int a)
	{
		return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
	}

	private static Path2D drop()
	{
		Path2D p = new Path2D.Double();
		p.moveTo(0, -3.6);
		p.curveTo(1.6, -1.2, 2.6, 0, 2.6, 1.2);
		p.curveTo(2.6, 2.64, 1.44, 3.8, 0, 3.8);
		p.curveTo(-1.44, 3.8, -2.6, 2.64, -2.6, 1.2);
		p.curveTo(-2.6, 0, -1.6, -1.2, 0, -3.6);
		p.closePath();
		return p;
	}

	private static Path2D star()
	{
		Path2D p = new Path2D.Double();
		p.moveTo(0, -4);
		p.lineTo(1, -1);
		p.lineTo(4, 0);
		p.lineTo(1, 1);
		p.lineTo(0, 4);
		p.lineTo(-1, 1);
		p.lineTo(-4, 0);
		p.lineTo(-1, -1);
		p.closePath();
		return p;
	}
}
