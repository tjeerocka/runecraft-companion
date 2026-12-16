package com.runecraftcompanion;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.SwingConstants;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/** Colours, fonts, texts and small parts shared by the side panel layouts. */
final class Ui
{
	static final Color BACKGROUND = ColorScheme.DARK_GRAY_COLOR;
	static final Color CARD = ColorScheme.DARKER_GRAY_COLOR;
	static final Color INSET = new Color(22, 22, 22);
	static final Color LINE = new Color(60, 60, 60);
	static final Color TEXT = new Color(230, 230, 230);
	static final Color MUTED = new Color(165, 165, 165);
	static final Color TITLE = new Color(242, 100, 100);
	static final Color BLOOD = new Color(200, 40, 40);
	static final Color BONUS = new Color(120, 200, 120);
	static final Color GOLD = new Color(255, 210, 60);
	static final Color TIME = new Color(95, 215, 232);
	static final Color WARN = new Color(230, 150, 30);
	static final Color OTHER_RUNE = new Color(90, 160, 232);
	static final Color ACTIVE = new Color(55, 240, 70);
	static final Color IDLE = new Color(150, 150, 150);

	/** Bar colours per rune type, close to the sign on the rune (for bars with several runes). */
	private static final Map<Integer, Color> RUNE_TINTS = new HashMap<>();

	static
	{
		RUNE_TINTS.put(RuneIds.BLOOD_RUNE, new Color(210, 58, 58));
		RUNE_TINTS.put(RuneIds.SOUL_RUNE, new Color(185, 179, 230));
		RUNE_TINTS.put(ItemID.DEATHRUNE, new Color(225, 225, 225));
		RUNE_TINTS.put(ItemID.LAWRUNE, new Color(70, 100, 230));
		RUNE_TINTS.put(ItemID.NATURERUNE, new Color(87, 194, 90));
		RUNE_TINTS.put(ItemID.ASTRALRUNE, new Color(220, 210, 180));
		RUNE_TINTS.put(ItemID.CHAOSRUNE, new Color(230, 160, 50));
		RUNE_TINTS.put(ItemID.COSMICRUNE, new Color(230, 224, 74));
		RUNE_TINTS.put(ItemID.WRATHRUNE, new Color(160, 70, 180));
		RUNE_TINTS.put(ItemID.FIRERUNE, new Color(230, 80, 40));
		RUNE_TINTS.put(ItemID.WATERRUNE, new Color(80, 130, 230));
		RUNE_TINTS.put(ItemID.EARTHRUNE, new Color(150, 100, 50));
		RUNE_TINTS.put(ItemID.AIRRUNE, new Color(235, 235, 235));
		RUNE_TINTS.put(ItemID.MINDRUNE, new Color(230, 130, 50));
		RUNE_TINTS.put(ItemID.BODYRUNE, new Color(70, 100, 210));
		RUNE_TINTS.put(ItemID.AETHERRUNE, new Color(90, 200, 210));
	}

	private Ui()
	{
	}

	// ---------- fonts ----------

	static Font small()
	{
		return FontManager.getRunescapeSmallFont();
	}

	static Font regular()
	{
		return FontManager.getRunescapeFont();
	}

	static Font bold()
	{
		return FontManager.getRunescapeBoldFont();
	}

	/** The bold game font, 'times' as big (whole times keep the pixel font sharp). */
	static Font big(int times)
	{
		Font b = bold();
		return b.deriveFont(b.getSize2D() * times);
	}

	// ---------- texts ----------

	/** Status light: green while crafting, grey when idle, orange when paused. */
	static Color statusColor(PanelData d)
	{
		return d.paused ? WARN : d.crafting ? ACTIVE : IDLE;
	}

	static String statusText(PanelData d)
	{
		return d.paused ? "Paused" : d.crafting ? "Runecrafting" : "Idle";
	}

	/** "1:02:03" or "4:12", "-" when unknown. */
	static String clock(long millis)
	{
		return millis < 0 ? "-" : PanelData.formatClock(millis);
	}

	/** "1h 05m" or "4m 12s", "-" when unknown. */
	static String time(long millis)
	{
		return millis < 0 ? "-" : PanelData.formatTime(millis);
	}

	/** "2,450": the whole number, with the same commas as the short numbers. */
	static String count(long value)
	{
		return NumberFormat.getIntegerInstance(Locale.US).format(value);
	}

	/** "2,450" up to 9,999, then "12,3k" and "1,23m". */
	static String rate(long value)
	{
		return GpFormat.shortRate(value);
	}

	/** "blood runes", "all runes", or just "runes" before the first craft. */
	static String mainWhat(PanelData d)
	{
		if (d.mainName == null)
		{
			return "runes";
		}
		String name = d.mainName.toLowerCase(Locale.ROOT);
		return name.endsWith("runes") ? name : name + " runes";
	}

	static boolean levelReached(PanelData d)
	{
		return d.currentLevel > 0 && d.currentLevel >= d.goalLevel;
	}

	static boolean runeGoalReached(PanelData d)
	{
		return d.goalRunes > 0 && d.runesLeft <= 0;
	}

	/** "20,000 blood" */
	static String runeGoalText(PanelData d)
	{
		return count(d.goalRunes) + " " + d.goalRuneName;
	}

	/** Time left to the level goal, "Reached!" once there. */
	static String levelTime(PanelData d)
	{
		return levelReached(d) ? "Reached!" : time(d.goalLevelMillis);
	}

	/** Time left to the rune goal, "Reached!" once there. */
	static String runeGoalTime(PanelData d)
	{
		return runeGoalReached(d) ? "Reached!" : time(d.goalRunesMillis);
	}

	/** "254k xp left", or nothing when the level is reached. */
	static String xpLeft(PanelData d)
	{
		return levelReached(d) ? "" : GpFormat.shortGp(d.xpLeft) + " xp left";
	}

	/** The trip in progress against your average trip (0..1): a feel for "am I on time?". */
	static double tripProgress(PanelData d)
	{
		if (d.currentTripMillis < 0 || d.avgTripMillis <= 0)
		{
			return 0;
		}
		return Math.min(1, d.currentTripMillis / (double) d.avgTripMillis);
	}

	/** Essence pouch: fills left of the fills when repaired (0..1). */
	static double pouchFraction(PanelData d, int i)
	{
		int full = d.pouchFull.get(i);
		return full <= 0 ? 0 : d.pouchLeft.get(i) / (double) full;
	}

	/** Blood essence charges left (0..1). */
	static double essenceFraction(PanelData d)
	{
		return Math.max(0, d.essenceCharges) / (double) EssenceCharges.FULL;
	}

	/** "~640" when the charges are a guess. */
	static String essenceText(PanelData d)
	{
		return (d.essenceEstimate ? "~" : "") + count(d.essenceCharges);
	}

	/** Few charges left: time to get a new blood essence. */
	static boolean essenceLow(PanelData d)
	{
		return d.essenceCharges >= 0 && d.essenceCharges <= 100;
	}

	/** Bar colour of one rune: red for blood, blue for the others. */
	static Color runeColor(int itemId)
	{
		return itemId == RuneIds.BLOOD_RUNE ? BLOOD : OTHER_RUNE;
	}

	/** A colour per rune type, for a bar that shows several runes. */
	static Color runeTint(int itemId)
	{
		return RUNE_TINTS.getOrDefault(itemId, OTHER_RUNE);
	}

	// ---------- small parts ----------

	static JLabel label(String text, Font font, Color color)
	{
		JLabel l = new JLabel(text);
		l.setFont(font);
		l.setForeground(color);
		l.setAlignmentX(Component.LEFT_ALIGNMENT);
		return l;
	}

	/** A small grey title in capitals, like "TRIPS". */
	static JLabel caption(String text)
	{
		return label(text.toUpperCase(Locale.ROOT), small(), MUTED);
	}

	/** Set the text and colour of a label, only when they change (no needless repaints). */
	static void set(JLabel label, String text, Color color)
	{
		if (!text.equals(label.getText()))
		{
			label.setText(text);
		}
		if (!color.equals(label.getForeground()))
		{
			label.setForeground(color);
		}
	}

	/** Parts stacked from top to bottom. */
	static JPanel column()
	{
		JPanel p = new JPanel()
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
		p.setOpaque(false);
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		return p;
	}

	/** Parts side by side from the left, 'gap' apart (no space at the ends), centred in height. */
	static JPanel line(int gap, JComponent... parts)
	{
		JPanel p = new JPanel()
		{
			@Override
			public Dimension getMaximumSize()
			{
				return getPreferredSize();
			}
		};
		p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS));
		p.setOpaque(false);
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		for (int i = 0; i < parts.length; i++)
		{
			if (i > 0)
			{
				p.add(Box.createHorizontalStrut(gap));
			}
			parts[i].setAlignmentY(Component.CENTER_ALIGNMENT);
			p.add(parts[i]);
		}
		return p;
	}

	/** A grid of equal cells (rows 0 = as many as needed). */
	static JPanel grid(int rows, int cols, int hgap, int vgap)
	{
		JPanel p = new JPanel(new GridLayout(rows, cols, hgap, vgap))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		p.setOpaque(false);
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		return p;
	}

	/** "2026-11-28" -> "28 Nov", "-" when unknown. */
	static String shortDate(String isoDate)
	{
		if (isoDate == null)
		{
			return "-";
		}
		try
		{
			return LocalDate.parse(isoDate).format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH));
		}
		catch (RuntimeException e)
		{
			return isoDate;
		}
	}

	/** Always this wide (also in a row of parts), as high as it wants to be. */
	static <C extends JComponent> C fixedWidth(C c, int width)
	{
		Dimension size = new Dimension(width, c.getPreferredSize().height);
		c.setMinimumSize(size);
		c.setPreferredSize(size);
		c.setMaximumSize(size);
		return c;
	}

	/** Empty space of this height. */
	static JComponent gap(int height)
	{
		JPanel p = new JPanel();
		p.setOpaque(false);
		p.setPreferredSize(new Dimension(1, height));
		p.setMinimumSize(new Dimension(1, height));
		p.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		return p;
	}

	/** A line: something on the left, something on the right (either may be null). */
	static JPanel pair(JComponent left, JComponent right)
	{
		JPanel p = new JPanel(new BorderLayout(6, 0))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		p.setOpaque(false);
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		if (left != null)
		{
			p.add(left, BorderLayout.WEST);
		}
		if (right != null)
		{
			p.add(right, BorderLayout.EAST);
		}
		return p;
	}

	/** A thin line across, with some space above and below. */
	static JComponent rule(Color color, int above, int below)
	{
		JComponent c = new JComponent()
		{
			@Override
			protected void paintComponent(Graphics g)
			{
				g.setColor(color);
				g.fillRect(0, above, getWidth(), 1);
			}
		};
		Dimension size = new Dimension(1, above + 1 + below);
		c.setPreferredSize(size);
		c.setMinimumSize(size);
		c.setMaximumSize(new Dimension(Integer.MAX_VALUE, size.height));
		c.setAlignmentX(Component.LEFT_ALIGNMENT);
		return c;
	}

	static JButton button(String text)
	{
		JButton b = new JButton(text);
		b.setFocusPainted(false);
		return b;
	}

	/** Buttons side by side, all as wide. */
	static JPanel buttonRow(JComponent... buttons)
	{
		JPanel p = new JPanel(new GridLayout(1, buttons.length, 4, 0))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		p.setOpaque(false);
		p.setAlignmentX(Component.LEFT_ALIGNMENT);
		for (JComponent b : buttons)
		{
			p.add(b);
		}
		return p;
	}

	/** Adds the reset menu to a button. Goals and history are never reset. */
	static <B extends JButton> B withResetMenu(B button, PanelActions a)
	{
		JPopupMenu menu = new JPopupMenu();
		menu.add(menuItem("Reset per hour", "Per-hour numbers and active time (trips stay)", a::resetRates));
		menu.add(menuItem("Reset rune count", "The rune counts (Runes crafted)", a::resetRuneCount));
		menu.add(menuItem("Reset bonus runes", "The bonus rune count", a::resetBonusRunes));
		menu.add(menuItem("Reset trips", "All trip numbers, also the records per place (Blood - Zeah, Blood - Mory, ...)",
			a::resetTrips));
		menu.addSeparator();
		menu.add(menuItem("Reset all", "All of the above (goals and history stay)", a::resetAll));
		button.addActionListener(e -> menu.show(button, 0, button.getHeight()));
		button.setToolTipText("Reset numbers. Your goals and history are never reset.");
		return button;
	}

	/** Makes a button clear the rune goal progress. */
	static <B extends JButton> B withClearGoal(B button, PanelActions a)
	{
		button.setToolTipText("Count the rune goal from 0 again. The reset menu never touches your goals.");
		button.addActionListener(e -> a.clearGoal());
		return button;
	}

	private static JMenuItem menuItem(String text, String tip, Runnable action)
	{
		JMenuItem m = new JMenuItem(text);
		m.setToolTipText(tip);
		m.addActionListener(e -> action.run());
		return m;
	}

	// ---------- components ----------

	/** A box with rounded corners, with a coloured stripe on the left or none. */
	static class Card extends JPanel
	{
		private final Color fill;
		private final Color stripe;

		Card(Color fill)
		{
			this(fill, null);
		}

		Card(Color fill, Color stripe)
		{
			this.fill = fill;
			this.stripe = stripe;
			setOpaque(false);
			setAlignmentX(LEFT_ALIGNMENT);
		}

		/** A card that stacks its parts from top to bottom, with padding. */
		static Card stack(Color fill, int padTopBottom, int padSides)
		{
			Card c = new Card(fill);
			c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
			c.setBorder(BorderFactory.createEmptyBorder(padTopBottom, padSides, padTopBottom, padSides));
			return c;
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setColor(fill);
			g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
			if (stripe != null)
			{
				g2.setColor(stripe);
				g2.fillRoundRect(0, 0, 3, getHeight(), 3, 3);
			}
			g2.dispose();
			super.paintComponent(g);
		}

		@Override
		public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	/** A progress bar: rounded, or square with a black edge (game style). */
	static class Bar extends JComponent
	{
		private final int thickness;
		private final Color track;
		private final boolean square;
		private double fraction;
		private Color color = BONUS;

		Bar(int thickness, int height)
		{
			this(thickness, height, INSET, false);
		}

		Bar(int thickness, int height, Color track, boolean square)
		{
			this.thickness = thickness;
			this.track = track;
			this.square = square;
			setPreferredSize(new Dimension(10, height));
			setMinimumSize(new Dimension(10, height));
			setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
			setAlignmentX(LEFT_ALIGNMENT);
		}

		void set(double fraction, Color color)
		{
			double f = Double.isNaN(fraction) ? 0 : Math.max(0, Math.min(1, fraction));
			if (f != this.fraction || !color.equals(this.color))
			{
				this.fraction = f;
				this.color = color;
				repaint();
			}
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			int y = (getHeight() - thickness) / 2;
			int w = getWidth();
			int filled = (int) Math.round(w * fraction);
			if (square)
			{
				g2.setColor(track);
				g2.fillRect(0, y, w, thickness);
				g2.setColor(color);
				g2.fillRect(0, y, filled, thickness);
				g2.setColor(Color.BLACK);
				g2.drawRect(0, y, w - 1, thickness - 1);
			}
			else
			{
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(track);
				g2.fillRoundRect(0, y, w, thickness, thickness, thickness);
				if (filled > 0)
				{
					g2.setColor(color);
					g2.fillRoundRect(0, y, Math.max(thickness, filled), thickness, thickness, thickness);
				}
			}
			g2.dispose();
		}
	}

	/** The small status light. */
	static class Dot extends JComponent
	{
		private Color color = IDLE;

		Dot()
		{
			setPreferredSize(new Dimension(8, 8));
			setMinimumSize(new Dimension(8, 8));
			setMaximumSize(new Dimension(8, 8));
		}

		void setColor(Color c)
		{
			if (!c.equals(color))
			{
				color = c;
				repaint();
			}
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			int y = (getHeight() - 8) / 2;
			g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 70));
			g2.fillOval(0, y, 8, 8);
			g2.setColor(color);
			g2.fillOval(1, y + 1, 6, 6);
			g2.dispose();
		}
	}

	/** A small square button with a pause sign, or a play sign while paused. */
	static class PauseButton extends JButton
	{
		private final Color sign;
		private final Color fill;
		private final Color edge;
		private final boolean round;
		private Boolean paused;

		PauseButton(PanelActions actions, Color sign, Color fill, Color edge, boolean round)
		{
			this.sign = sign;
			this.fill = fill;
			this.edge = edge;
			this.round = round;
			Dimension size = new Dimension(22, 22);
			setPreferredSize(size);
			setMinimumSize(size);
			setMaximumSize(size);
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setOpaque(false);
			setRolloverEnabled(true);
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			addActionListener(e -> actions.togglePause());
			setPaused(false);
		}

		void setPaused(boolean paused)
		{
			if (this.paused != null && this.paused == paused)
			{
				return;
			}
			this.paused = paused;
			setToolTipText(paused ? "Resume"
				: "Pause: the timers stop and nothing is counted. Resumes by itself when you gain Runecraft xp.");
			getAccessibleContext().setAccessibleName(paused ? "Resume" : "Pause");
			repaint();
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			int w = getWidth();
			int h = getHeight();
			g2.setColor(getModel().isRollover() ? fill.brighter() : fill);
			if (round)
			{
				g2.fillRoundRect(0, 0, w - 1, h - 1, 6, 6);
				g2.setColor(edge);
				g2.drawRoundRect(0, 0, w - 1, h - 1, 6, 6);
			}
			else
			{
				g2.fillRect(0, 0, w - 1, h - 1);
				g2.setColor(edge);
				g2.drawRect(0, 0, w - 1, h - 1);
			}
			g2.setColor(sign);
			int cx = w / 2;
			int cy = h / 2;
			if (Boolean.TRUE.equals(paused))
			{
				g2.fillPolygon(new int[]{cx - 3, cx - 3, cx + 5}, new int[]{cy - 5, cy + 5, cy}, 3);
			}
			else
			{
				g2.fillRect(cx - 4, cy - 4, 3, 9);
				g2.fillRect(cx + 1, cy - 4, 3, 9);
			}
			g2.dispose();
		}
	}

	/** A round gauge with a number in the middle and a small text under it. */
	static class Ring extends JComponent
	{
		private static final int STROKE = 7;
		private final int size;
		private double fraction;
		private Color color = TIME;
		private String number = "-";
		private Color numberColor = Color.WHITE;
		private String under = "";

		Ring(int size)
		{
			this.size = size;
			Dimension d = new Dimension(size, size);
			setPreferredSize(d);
			setMinimumSize(d);
			setMaximumSize(d);
			setAlignmentX(CENTER_ALIGNMENT);
		}

		void set(double fraction, Color color, String number, Color numberColor, String under)
		{
			double f = Double.isNaN(fraction) ? 0 : Math.max(0, Math.min(1, fraction));
			if (f != this.fraction || !color.equals(this.color) || !number.equals(this.number)
				|| !numberColor.equals(this.numberColor) || !under.equals(this.under))
			{
				this.fraction = f;
				this.color = color;
				this.number = number;
				this.numberColor = numberColor;
				this.under = under;
				repaint();
			}
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			int x = (getWidth() - size) / 2 + STROKE / 2;
			int y = (getHeight() - size) / 2 + STROKE / 2;
			int d = size - STROKE;
			g2.setStroke(new BasicStroke(STROKE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g2.setColor(INSET);
			g2.drawOval(x, y, d, d);
			if (fraction > 0)
			{
				g2.setColor(color);
				// from the top, clockwise
				g2.drawArc(x, y, d, d, 90, -(int) Math.round(360 * fraction));
			}

			// the number in the middle, the small text under it
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
			Font top = bold();
			Font bottom = small();
			FontMetrics fmTop = g2.getFontMetrics(top);
			FontMetrics fmBottom = g2.getFontMetrics(bottom);
			boolean two = !under.isEmpty();
			int textHeight = fmTop.getAscent() + (two ? fmBottom.getAscent() + 1 : 0);
			int cx = getWidth() / 2;
			int base = getHeight() / 2 - textHeight / 2 + fmTop.getAscent();
			g2.setFont(top);
			g2.setColor(numberColor);
			g2.drawString(number, cx - fmTop.stringWidth(number) / 2, base);
			if (two)
			{
				g2.setFont(bottom);
				g2.setColor(MUTED);
				g2.drawString(under, cx - fmBottom.stringWidth(under) / 2, base + 1 + fmBottom.getAscent());
			}
			g2.dispose();
		}
	}

	/** A number with a small caption under it, on a darker box or on nothing (with a line on the left). */
	static class Stat extends JPanel
	{
		final JLabel value;
		final JLabel caption;
		private final Color fill;

		Stat(String captionText, Color fill, boolean centered, boolean lineLeft)
		{
			this.fill = fill;
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			setOpaque(false);
			value = label("-", bold(), Color.WHITE);
			caption = label(captionText, small(), MUTED);
			float align = centered ? CENTER_ALIGNMENT : LEFT_ALIGNMENT;
			value.setAlignmentX(align);
			caption.setAlignmentX(align);
			add(value);
			add(caption);
			if (fill != null)
			{
				setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 4));
			}
			else if (lineLeft)
			{
				setBorder(BorderFactory.createCompoundBorder(
					BorderFactory.createMatteBorder(0, 1, 0, 0, LINE),
					BorderFactory.createEmptyBorder(0, 7, 0, 0)));
			}
		}

		void set(String text, Color color)
		{
			Ui.set(value, text, color);
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			if (fill != null)
			{
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(fill);
				g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
				g2.dispose();
			}
			super.paintComponent(g);
		}
	}

	/**
	 * Lines with a label on the left and a value on the right. The labels are kept between
	 * updates (only their text changes); lines are only added or removed when their number changes.
	 */
	static final class Rows extends JPanel
	{
		private final Font labelFont;
		private final Color labelColor;
		private final Font valueFont;
		private final Color rowFill;
		private final int padTopBottom;
		private final int padSides;
		private final List<JLabel[]> lines = new ArrayList<>();
		private int used;

		/**
		 * @param gap space between lines
		 * @param rowFill a box behind each line, or null
		 */
		Rows(int gap, Font labelFont, Color labelColor, Font valueFont, Color rowFill, int padTopBottom, int padSides)
		{
			super(new GridLayout(0, 1, 0, gap));
			this.labelFont = labelFont;
			this.labelColor = labelColor;
			this.valueFont = valueFont;
			this.rowFill = rowFill;
			this.padTopBottom = padTopBottom;
			this.padSides = padSides;
			setOpaque(false);
			setAlignmentX(LEFT_ALIGNMENT);
		}

		/** Plain lines: grey label, bold value. */
		static Rows plain(int gap)
		{
			return new Rows(gap, small(), MUTED, bold(), null, 0, 0);
		}

		void begin()
		{
			used = 0;
		}

		/** One line; returns its value label (for another font). */
		JLabel row(String left, String right, Color valueColor)
		{
			JLabel[] pair;
			if (used < lines.size())
			{
				pair = lines.get(used);
			}
			else
			{
				JPanel line = new JPanel(new BorderLayout(6, 0));
				line.setOpaque(rowFill != null);
				if (rowFill != null)
				{
					line.setBackground(rowFill);
				}
				line.setBorder(BorderFactory.createEmptyBorder(padTopBottom, padSides, padTopBottom, padSides));
				pair = new JLabel[]{label("", labelFont, labelColor), label("", valueFont, valueColor)};
				pair[1].setHorizontalAlignment(SwingConstants.RIGHT);
				line.add(pair[0], BorderLayout.WEST);
				line.add(pair[1], BorderLayout.EAST);
				lines.add(pair);
			}
			JPanel line = (JPanel) pair[0].getParent();
			if (line.getParent() != this)
			{
				add(line);
				revalidate();
			}
			set(pair[0], left, pair[0].getForeground());
			set(pair[1], right, valueColor);
			used++;
			return pair[1];
		}

		/** The label of the line just added (for another colour). */
		JLabel lastLabel()
		{
			return lines.get(used - 1)[0];
		}

		void end()
		{
			if (getComponentCount() > used)
			{
				while (getComponentCount() > used)
				{
					remove(getComponentCount() - 1);
				}
				revalidate();
				repaint();
			}
		}

		@Override
		public Dimension getPreferredSize()
		{
			// no lines: no height (a grid without parts would count its gap as minus height)
			return getComponentCount() == 0 ? new Dimension(0, 0) : super.getPreferredSize();
		}

		@Override
		public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	/**
	 * A card with a title you can click to fold it away. Folded, it shows a short summary.
	 * Open or folded is remembered.
	 */
	static class Section extends Card
	{
		private final JComponent body;
		private final JLabel summary = label("", small(), MUTED);
		private final JLabel chevron = label("", regular(), MUTED);
		private boolean open;

		Section(PanelActions actions, String key, boolean openByDefault, JLabel title, JComponent body,
			int padTopBottom, int padSides)
		{
			super(CARD);
			this.body = body;
			setLayout(new BorderLayout(0, 6));
			setBorder(BorderFactory.createEmptyBorder(padTopBottom, padSides, padTopBottom, padSides));

			JPanel head = new JPanel(new BorderLayout(4, 0));
			head.setOpaque(false);
			head.add(title, BorderLayout.WEST);
			JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
			right.setOpaque(false);
			right.add(summary);
			right.add(chevron);
			head.add(right, BorderLayout.EAST);
			head.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			head.setToolTipText("Click to fold or unfold");
			head.addMouseListener(new MouseAdapter()
			{
				@Override
				public void mouseClicked(MouseEvent e)
				{
					setOpen(!open);
					actions.setOpen(key, open);
				}
			});
			add(head, BorderLayout.NORTH);
			add(body, BorderLayout.CENTER);
			setOpen(actions.isOpen(key, openByDefault));
		}

		void setOpen(boolean open)
		{
			this.open = open;
			body.setVisible(open);
			summary.setVisible(!open);
			chevron.setText(open ? "▾" : "▸");
			revalidate();
			repaint();
		}

		void setSummary(String text)
		{
			summary.setText(text);
		}
	}

	/** Draws a game icon (it may still be loading) at another size. */
	static final class ScaledIcon implements Icon
	{
		private final Image image;
		private final int width;
		private final int height;

		ScaledIcon(Image image, int width, int height)
		{
			this.image = image;
			this.width = width;
			this.height = height;
		}

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g2.drawImage(image, x, y, width, height, null);
			g2.dispose();
		}

		@Override
		public int getIconWidth()
		{
			return width;
		}

		@Override
		public int getIconHeight()
		{
			return height;
		}
	}
}
