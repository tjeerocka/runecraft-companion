package com.runecraftcompanion;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.AsyncBufferedImage;

/**
 * "Runey", the cheerleader at the bottom of the side panel (drawn by RuneyPainter).
 * He floats on the element of the rune you craft. Headband colour per account type, a partyhat for mains.
 */
class BuddyPanel extends JPanel
{
	private static final Color BUBBLE = new Color(235, 230, 215);
	private static final Color BUBBLE_TEXT = new Color(40, 30, 30);

	private final Sprite sprite = new Sprite();
	private final JLabel text = new JLabel();
	private final Timer timer;
	// a message that must stay for a while (e.g. "*ptooey*"), normal messages wait
	private long pinnedUntil;

	/** Partyhats (red, yellow, blue, green, purple, white): mains get a random one each client start. */
	static final int[] PARTYHATS = {ItemID.RED_PARTYHAT, ItemID.YELLOW_PARTYHAT, ItemID.BLUE_PARTYHAT,
		ItemID.GREEN_PARTYHAT, ItemID.PURPLE_PARTYHAT, ItemID.WHITE_PARTYHAT};

	BuddyPanel(ItemManager itemManager)
	{
		super(new BorderLayout(2, 0));
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));

		add(sprite, BorderLayout.WEST);

		JPanel bubble = new JPanel(new BorderLayout())
		{
			@Override
			protected void paintComponent(Graphics g)
			{
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(BUBBLE);
				g2.fill(new RoundRectangle2D.Float(6, 0, getWidth() - 7, getHeight() - 1, 12, 12));
				// little tail pointing to Runey
				Path2D tail = new Path2D.Float();
				tail.moveTo(0, getHeight() * 0.62);
				tail.lineTo(8, getHeight() * 0.48);
				tail.lineTo(8, getHeight() * 0.76);
				tail.closePath();
				g2.fill(tail);
				g2.dispose();
			}
		};
		bubble.setOpaque(false);
		bubble.setBorder(BorderFactory.createEmptyBorder(6, 13, 6, 6));
		text.setForeground(BUBBLE_TEXT);
		bubble.add(text, BorderLayout.CENTER);
		add(bubble, BorderLayout.CENTER);

		setMessage("Hi! I'm Runey. Let's craft some runes!");

		// the real partyhat icon from the game, for mains
		AsyncBufferedImage hat = itemManager.getImage(PARTYHATS[new java.util.Random().nextInt(PARTYHATS.length)]);
		sprite.partyhat = hat;
		hat.onLoaded(sprite::repaint);

		// Animation: ~12 frames per second, only while the panel is on screen
		timer = new Timer(80, e ->
		{
			if (isShowing())
			{
				sprite.frame++;
				// mains: Runey spits on his own about every 8 seconds
				if (sprite.type == AccountType.MAIN && sprite.frame % 100 == 50)
				{
					sprite.spitStart = sprite.frame;
				}
				sprite.repaint();
			}
		});
		timer.start();
	}

	void setMessage(String message)
	{
		if (System.currentTimeMillis() < pinnedUntil)
		{
			return;
		}
		String html = "<html><div style='width:72px'>" + escape(message) + "</div></html>";
		if (!html.equals(text.getText()))
		{
			text.setText(html);
			sprite.cheerUntil = sprite.frame + 38; // cheer for 3 s on a new message
			if (message.contains("*spits*"))
			{
				sprite.spitStart = sprite.frame;
			}
		}
	}

	/** Show a message for a fixed time (other messages wait). */
	void say(String message, long millis)
	{
		pinnedUntil = 0;
		setMessage(message);
		pinnedUntil = System.currentTimeMillis() + millis;
	}

	/**
	 * Spit to the left, out of the panel towards the game screen (the game overlay
	 * continues the drop from the right edge of the game view). Ironmen get an apology.
	 */
	void spitAcross(boolean iron)
	{
		say("*ptooey*", 1500);
		sprite.spitLeftStart = sprite.frame;
		if (iron)
		{
			Timer sorry = new Timer(1900, e -> say("Sooorrry boss, my bad!", 2800));
			sorry.setRepeats(false);
			sorry.start();
		}
	}

	/** The rune you craft now: Runey floats on its element. */
	void setRune(int runeId)
	{
		if (runeId != sprite.runeId)
		{
			sprite.runeId = runeId;
			sprite.repaint();
		}
	}

	void setAccountType(AccountType type)
	{
		if (type != null && type != sprite.type)
		{
			sprite.type = type;
			sprite.repaint();
		}
	}

	void stop()
	{
		timer.stop();
	}

	private static String escape(String s)
	{
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	/** Runey the cheerleader: floats on the element of your rune, waves, cheers and spits. */
	private static class Sprite extends JComponent
	{
		private static final Color SPIT = new Color(175, 215, 245);
		private static final int W = 86;
		private static final int H = 100;
		private static final double SCALE = W / RuneyPainter.WIDTH;
		// Runey's picture stands on the bottom edge (room above for his partyhat when he jumps)
		private static final double TOP = H - RuneyPainter.HEIGHT * SCALE;
		private static final int GROUND = 96;
		private static final int SPIT_TICKS = 15;

		int frame;
		int cheerUntil;
		int spitStart = -100;
		int spitLeftStart = -100;
		int runeId;
		BufferedImage partyhat;
		AccountType type = AccountType.MAIN;
		// visible part of the partyhat icon, measured once (not on every frame)
		private BufferedImage hatMeasured;
		private Rectangle hatBounds;

		Sprite()
		{
			setPreferredSize(new Dimension(W, H));
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			int leftT = frame - spitLeftStart;
			int spitT = frame - spitStart;
			RuneyPainter.Pose pose;
			int t = 0;
			if (leftT >= 0 && leftT < SPIT_TICKS)
			{
				pose = RuneyPainter.Pose.SPIT_LEFT;
				t = leftT;
			}
			else if (spitT >= 0 && spitT < SPIT_TICKS)
			{
				pose = RuneyPainter.Pose.SPIT_RIGHT;
				t = spitT;
			}
			else
			{
				pose = frame < cheerUntil ? RuneyPainter.Pose.CHEER : RuneyPainter.Pose.IDLE;
			}

			// mains wear a real partyhat on top of the headband
			BufferedImage hat = type == AccountType.MAIN ? partyhat : null;
			if (hat != null && (hatMeasured != hat || hatBounds == null))
			{
				hatBounds = opaqueBounds(hat);   // null until the icon has loaded
				hatMeasured = hat;
			}
			Point2D mouth = RuneyPainter.paint(g2, 0, TOP, SCALE, type, runeId, pose, frame, t, hat, hatBounds);
			float mx = (float) mouth.getX();
			float my = (float) mouth.getY();

			// spit across: a big drop flies out to the left, out of the panel (towards the game)
			if (leftT >= 5 && leftT < 13)
			{
				float p = (leftT - 5) / 7f;
				float sx = mx + (-14 - mx) * p;
				float sy = my - 26 * (float) Math.sin(Math.PI * p * 0.8f);
				g2.setColor(alpha(SPIT, 230));
				g2.fill(new Ellipse2D.Float(sx - 7, sy - 6, 14, 12));
				g2.setColor(alpha(SPIT, 140));
				g2.fill(new Ellipse2D.Float(sx + 8, sy - 2, 6, 6));
			}

			// spit: a drop flies out in an arc and splats on the ground to the right
			float endX = W - 6;
			if (spitT >= 5 && spitT < 21)
			{
				float p = (spitT - 5) / 15f;
				float sx = mx + (endX - mx) * p;
				float sy = my + (GROUND - 2 - my) * p - 16 * (float) Math.sin(Math.PI * p);
				g2.setColor(alpha(SPIT, 230));
				g2.fill(new Ellipse2D.Float(sx - 4, sy - 4, 8, 8));
				g2.setColor(alpha(SPIT, 140));
				g2.fill(new Ellipse2D.Float(sx - 9, sy - 1, 4, 4));
				g2.fill(new Ellipse2D.Float(sx - 13, sy + 1, 3, 3));
			}
			else if (spitT >= 21 && spitT < 33)
			{
				float fade = 1f - (spitT - 21) / 12f;
				g2.setColor(alpha(SPIT, Math.round(200 * fade)));
				float y = GROUND - 1;
				g2.fill(new Ellipse2D.Float(endX - 8, y - 2, 16, 4));
				g2.fill(new Ellipse2D.Float(endX - 9, y - 4, 3, 3));
				g2.fill(new Ellipse2D.Float(endX + 5, y - 5, 3, 3));
				g2.fill(new Ellipse2D.Float(endX - 1, y - 6, 2, 2));
			}

			g2.dispose();
		}

		private static Color alpha(Color c, int a)
		{
			return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
		}

		/** Bounds of the visible pixels, or null if empty. */
		private static Rectangle opaqueBounds(BufferedImage img)
		{
			int minX = Integer.MAX_VALUE;
			int minY = Integer.MAX_VALUE;
			int maxX = -1;
			int maxY = -1;
			for (int y = 0; y < img.getHeight(); y++)
			{
				for (int x = 0; x < img.getWidth(); x++)
				{
					if ((img.getRGB(x, y) >>> 24) > 40)
					{
						minX = Math.min(minX, x);
						minY = Math.min(minY, y);
						maxX = Math.max(maxX, x);
						maxY = Math.max(maxY, y);
					}
				}
			}
			return maxX < 0 ? null : new Rectangle(minX, minY, maxX - minX + 1, maxY - minY + 1);
		}
	}
}
