package com.runecraftcompanion;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/**
 * "Game style": brown boxes with a bevel, orange titles, yellow labels and green-on-red bars,
 * like the boxes of the game itself.
 */
final class GameView implements PanelView
{
	private static final Color BACKGROUND = new Color(43, 36, 25);
	private static final Color BOX = new Color(62, 53, 41);
	private static final Color EDGE = new Color(18, 14, 9);
	private static final Color LIGHT = new Color(92, 79, 59);
	private static final Color SHADE = new Color(38, 31, 22);
	private static final Color ORANGE = new Color(255, 152, 31);
	private static final Color YELLOW = new Color(255, 255, 0);
	private static final Color TAN = new Color(200, 180, 140);
	private static final Color GREEN = new Color(0, 255, 0);
	private static final Color ALERT = new Color(255, 176, 0);
	private static final Color BAR_GREEN = new Color(25, 178, 25);
	private static final Color BAR_RED = new Color(122, 10, 10);
	private static final Color STONE = new Color(74, 63, 49);
	private static final Color STONE_LIGHT = new Color(107, 91, 69);
	private static final Color STONE_SHADE = new Color(46, 38, 27);

	private final PanelActions actions;
	private final JPanel root = Ui.column();

	private final Ui.PauseButton pause;
	private final JLabel status = Ui.label("", Ui.bold(), GREEN);
	private final JLabel timer = Ui.label("", Ui.bold(), Color.WHITE);
	private final Ui.Rows rates = rows();
	private final JLabel place = Ui.label("", Ui.regular(), YELLOW);
	private final JLabel tripTime = Ui.label("", Ui.bold(), Color.WHITE);
	private final Ui.Bar tripBar = bar();
	private final JLabel[] tripStats = new JLabel[4];
	private final JLabel levelName = Ui.label("", Ui.regular(), YELLOW);
	private final JLabel levelTime = Ui.label("", Ui.bold(), Color.WHITE);
	private final Ui.Bar levelBar = bar();
	private final JPanel runeGoal = Ui.column();
	private final JLabel runeGoalName = Ui.label("", Ui.regular(), YELLOW);
	private final JLabel runeGoalTime = Ui.label("", Ui.bold(), Color.WHITE);
	private final Ui.Bar runeGoalBar = bar();
	private final RuneList runes;
	private final GameBox suppliesBox = new GameBox();
	private final Ui.Rows supplies = rows();
	private final Ui.Rows history = rows();

	GameView(PanelActions actions)
	{
		this.actions = actions;
		pause = new Ui.PauseButton(actions, ORANGE, STONE, EDGE, false);
		runes = new RuneList(4, TAN, this::runeRow);

		GameBox title = new GameBox();
		title.setLayout(new BorderLayout());
		title.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 4));
		title.add(Ui.label("Runecraft Companion", Ui.bold(), ORANGE), BorderLayout.WEST);
		title.add(pause, BorderLayout.EAST);
		root.add(title);
		root.add(Ui.gap(6));

		GameBox ratesBox = new GameBox();
		ratesBox.add(Ui.pair(status, timer));
		ratesBox.add(Ui.gap(4));
		ratesBox.add(rates);
		root.add(ratesBox);
		root.add(Ui.gap(6));

		GameBox tripBox = new GameBox();
		tripBox.add(heading("Trip"));
		tripBox.add(Ui.pair(place, tripTime));
		tripBox.add(Ui.gap(4));
		tripBar.setToolTipText("This trip against your average trip");
		tripBox.add(tripBar);
		tripBox.add(Ui.gap(4));
		JPanel grid = Ui.grid(2, 2, 10, 2);
		String[] names = {"Trips:", "Avg:", "Fastest:", "Last:"};
		for (int i = 0; i < names.length; i++)
		{
			tripStats[i] = Ui.label("", Ui.bold(), Color.WHITE);
			grid.add(Ui.pair(Ui.label(names[i], Ui.small(), TAN), tripStats[i]));
		}
		tripBox.add(grid);
		root.add(tripBox);
		root.add(Ui.gap(6));

		GameBox goals = new GameBox();
		goals.add(heading("Goals"));
		goals.add(Ui.pair(levelName, levelTime));
		goals.add(Ui.gap(3));
		goals.add(levelBar);
		runeGoal.add(Ui.gap(6));
		runeGoal.add(Ui.pair(runeGoalName, runeGoalTime));
		runeGoal.add(Ui.gap(3));
		runeGoal.add(runeGoalBar);
		goals.add(runeGoal);
		root.add(goals);
		root.add(Ui.gap(6));

		GameBox runesBox = new GameBox();
		runesBox.add(heading("Runes crafted"));
		runesBox.add(runes);
		root.add(runesBox);
		root.add(Ui.gap(6));

		suppliesBox.add(heading("Supplies"));
		suppliesBox.add(supplies);
		root.add(suppliesBox);
		root.add(Ui.gap(6));

		GameBox historyBox = new GameBox();
		historyBox.add(heading("History"));
		historyBox.add(history);
		root.add(historyBox);
		root.add(Ui.gap(6));

		root.add(Ui.buttonRow(Ui.withResetMenu(new StoneButton("Reset ▾"), actions),
			Ui.withClearGoal(new StoneButton("Clear goal"), actions)));
	}

	@Override
	public JComponent component()
	{
		return root;
	}

	@Override
	public Color background()
	{
		return BACKGROUND;
	}

	private static Ui.Rows rows()
	{
		return new Ui.Rows(3, Ui.regular(), YELLOW, Ui.bold(), null, 0, 0);
	}

	private static Ui.Bar bar()
	{
		return new Ui.Bar(8, 8, BAR_RED, true);
	}

	private static JLabel heading(String text)
	{
		JLabel h = Ui.label(text, Ui.bold(), ORANGE);
		h.setBorder(BorderFactory.createEmptyBorder(0, 0, 3, 0));
		return h;
	}

	@Override
	public void update(PanelData d)
	{
		pause.setPaused(d.paused);
		Ui.set(status, Ui.statusText(d), d.paused ? ALERT : d.crafting ? GREEN : TAN);
		timer.setText(Ui.clock(d.activeMillis));

		rates.begin();
		String main = d.mainName == null ? "Runes/hr:" : (d.mainName.endsWith("runes") ? d.mainName : d.mainName + " runes") + "/hr:";
		rates.row(main, d.mainName == null ? "-" : Ui.rate(d.mainPerHour), Color.WHITE);
		rates.row("Experience/hr:", Ui.rate(d.xpPerHour), Color.WHITE);
		rates.row("Gold/hr:", GpFormat.shortGp(d.gpPerHour), Color.WHITE);
		if (d.hasCosts)
		{
			rates.row("Profit/hr:", GpFormat.shortGp(d.profitPerHour), Color.WHITE);
		}
		rates.row("Bonus:", GpFormat.multiplier(d.bonusPercent) + " (" + Ui.rate(d.bonusRunes) + " runes)", Color.WHITE);
		if (d.showBlocks)
		{
			rates.row("Blocks imbued:", Ui.count(d.blocksImbued), Color.WHITE);
		}
		rates.end();

		place.setText(d.currentPlace == null ? "No trip yet" : d.currentPlace);
		tripTime.setText(Ui.clock(d.currentTripMillis));
		tripBar.set(Ui.tripProgress(d), BAR_GREEN);
		tripStats[0].setText(Ui.count(d.trips));
		tripStats[1].setText(Ui.clock(d.avgTripMillis));
		tripStats[2].setText(Ui.clock(d.fastestTripMillis));
		tripStats[3].setText(Ui.clock(d.lastTripMillis));

		levelName.setText("Level " + d.goalLevel);
		levelTime.setText(Ui.levelTime(d));
		levelBar.set(Ui.levelReached(d) ? 1 : d.levelProgress, BAR_GREEN);
		runeGoal.setVisible(d.goalRunes > 0);
		if (d.goalRunes > 0)
		{
			runeGoalName.setText(Ui.runeGoalText(d));
			runeGoalTime.setText(Ui.runeGoalTime(d));
			runeGoalBar.set(d.runeGoalProgress, BAR_GREEN);
		}

		runes.update(d.rows);

		supplies.begin();
		if (d.essenceCharges >= 0)
		{
			supplies.row("Blood essence:", Ui.essenceText(d), Ui.essenceLow(d) ? ALERT : Color.WHITE);
		}
		for (int i = 0; i < d.pouchNames.size(); i++)
		{
			boolean repair = d.pouchRepair.get(i);
			supplies.row(d.pouchNames.get(i) + ":", repair ? "Repair! " + d.pouchUses.get(i) : d.pouchUses.get(i),
				repair ? ALERT : Color.WHITE);
		}
		supplies.end();
		suppliesBox.setVisible(d.essenceCharges >= 0 || !d.pouchNames.isEmpty());

		history.begin();
		history.row("Today:", Ui.rate(d.todayRunes) + (d.todayMillis < 0 ? "" : " (" + PanelData.formatTime(d.todayMillis) + ")"), Color.WHITE);
		history.row("Best day:", d.bestDate == null ? "-" : Ui.rate(d.bestRunes) + " (" + Ui.shortDate(d.bestDate) + ")", Color.WHITE);
		history.row("All time:", Ui.rate(d.allRunes) + (d.allMillis < 0 ? "" : " (" + PanelData.formatTime(d.allMillis) + ")"), Color.WHITE);
		history.end();
	}

	/** Icon, name in yellow, count and rate on the right. */
	private RuneList.Row runeRow(PanelData.Row first)
	{
		JPanel row = new JPanel(new BorderLayout(8, 0));
		row.setOpaque(false);
		JLabel icon = new JLabel();
		actions.icon(icon, first.itemId, 36, 32);
		row.add(icon, BorderLayout.WEST);
		JLabel name = Ui.label("", Ui.regular(), YELLOW);
		row.add(name, BorderLayout.CENTER);
		JLabel count = Ui.label("", Ui.bold(), Color.WHITE);
		count.setHorizontalAlignment(SwingConstants.RIGHT);
		JLabel perHour = Ui.label("", Ui.small(), TAN);
		perHour.setHorizontalAlignment(SwingConstants.RIGHT);
		JPanel right = new JPanel(new GridLayout(2, 1));
		right.setOpaque(false);
		right.add(count);
		right.add(perHour);
		row.add(right, BorderLayout.EAST);
		return new RuneList.Row()
		{
			@Override
			public JComponent component()
			{
				return row;
			}

			@Override
			public void update(PanelData.Row r, int most)
			{
				name.setText(r.name);
				count.setText(Ui.rate(r.count));
				perHour.setText(Ui.rate(r.perHour) + "/hr");
			}
		};
	}

	/** A brown box with a dark edge and a bevel (light on the top left, dark on the bottom right). */
	private static class GameBox extends JPanel
	{
		GameBox()
		{
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			setOpaque(false);
			setAlignmentX(LEFT_ALIGNMENT);
			setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			int w = getWidth();
			int h = getHeight();
			g.setColor(BOX);
			g.fillRect(0, 0, w, h);
			g.setColor(EDGE);
			g.drawRect(0, 0, w - 1, h - 1);
			g.setColor(LIGHT);
			g.drawLine(1, 1, w - 2, 1);
			g.drawLine(1, 1, 1, h - 2);
			g.setColor(SHADE);
			g.drawLine(1, h - 2, w - 2, h - 2);
			g.drawLine(w - 2, 1, w - 2, h - 2);
			super.paintComponent(g);
		}

		@Override
		public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	/** A stone button with orange text (drawn by hand, so every look shows it the same). */
	private static final class StoneButton extends JButton
	{
		StoneButton(String text)
		{
			super(text);
			setFont(Ui.bold());
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setOpaque(false);
			setMargin(new Insets(0, 0, 0, 0));
			setRolloverEnabled(true);
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			setPreferredSize(new Dimension(10, 26));
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			int w = getWidth();
			int h = getHeight();
			boolean down = getModel().isPressed();
			g2.setColor(getModel().isRollover() ? STONE_LIGHT : STONE);
			g2.fillRect(0, 0, w, h);
			g2.setColor(EDGE);
			g2.drawRect(0, 0, w - 1, h - 1);
			g2.setColor(down ? STONE_SHADE : STONE_LIGHT);
			g2.drawLine(1, 1, w - 2, 1);
			g2.drawLine(1, 1, 1, h - 2);
			g2.setColor(down ? STONE_LIGHT : STONE_SHADE);
			g2.drawLine(1, h - 2, w - 2, h - 2);
			g2.drawLine(w - 2, 1, w - 2, h - 2);
			FontMetrics fm = g2.getFontMetrics(getFont());
			g2.setFont(getFont());
			g2.setColor(ORANGE);
			String text = getText();
			g2.drawString(text, (w - fm.stringWidth(text)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
			g2.dispose();
		}
	}
}
