package com.runecraftcompanion;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.util.Arrays;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * "Tabs": a small top card with the main numbers, then one part at a time:
 * Session, Trips, Goals or History (the open tab is remembered).
 */
final class TabsView implements PanelView
{
	private static final String[] TABS = {"Session", "Trips", "Goals", "History"};
	private static final String TAB_KEY = "tab";

	private final PanelActions actions;
	private final JPanel root = Ui.column();

	// top card
	private final Ui.Dot dot = new Ui.Dot();
	private final JLabel status = Ui.label("", Ui.bold(), Color.WHITE);
	private final JLabel timer = Ui.label("", Ui.bold(), Ui.TIME);
	private final Ui.PauseButton pause;
	private final JLabel runeIcon = new JLabel();
	private int runeIconId = -1;
	private final JLabel bigNumber = Ui.label("-", Ui.big(2), Color.WHITE);
	private final JLabel bigUnit = Ui.label("", Ui.small(), Ui.MUTED);
	private final Ui.Stat xp = new Ui.Stat("xp / hr", null, false, false);
	private final Ui.Stat gp = new Ui.Stat("gp / hr", null, false, true);
	private final Ui.Stat bonus = new Ui.Stat("bonus", null, false, true);

	// tabs
	private final TabButton[] tabButtons = new TabButton[TABS.length];
	private final JComponent[] pages = new JComponent[TABS.length];
	private final Ui.Card page = Ui.Card.stack(Ui.CARD, 10, 10);
	private int shown = -1;

	// Session
	private final Ui.Rows sessionRows = Ui.Rows.plain(6);
	private final RuneList runes;
	private final JComponent suppliesRule = Ui.rule(Ui.LINE, 6, 6);
	private final JPanel essence = Ui.column();
	private final JLabel essenceValue = Ui.label("", Ui.small(), Ui.TEXT);
	private final Ui.Bar essenceBar = new Ui.Bar(4, 4);
	private final Ui.Rows pouches = Ui.Rows.plain(6);

	// Trips
	private final TripChoice tripChoice;
	private final JLabel place = Ui.label("", Ui.bold(), Color.WHITE);
	private final JLabel tripTime = Ui.label("", Ui.bold(), Ui.TIME);
	private final Ui.Bar tripBar = new Ui.Bar(6, 6);
	private final Ui.Rows tripRows = Ui.Rows.plain(6);

	// Goals
	private final JLabel levelName = Ui.label("", Ui.bold(), Color.WHITE);
	private final JLabel levelTime = Ui.label("", Ui.regular(), Ui.TIME);
	private final Ui.Bar levelBar = new Ui.Bar(6, 6);
	private final JLabel levelSub = Ui.label("", Ui.small(), Ui.MUTED);
	private final JPanel runeGoal = Ui.column();
	private final JLabel runeGoalName = Ui.label("", Ui.bold(), Color.WHITE);
	private final JLabel runeGoalTime = Ui.label("", Ui.regular(), Ui.TIME);
	private final Ui.Bar runeGoalBar = new Ui.Bar(6, 6);
	private final JLabel runeGoalSub = Ui.label("", Ui.small(), Ui.MUTED);

	// History
	private final HistoryChoice historyChoice;
	private final Ui.Rows historyRows = Ui.Rows.plain(6);
	private final HistoryTable historyTable = new HistoryTable(Color.LIGHT_GRAY, Ui.MUTED, Ui.LINE);

	TabsView(PanelActions actions)
	{
		this.actions = actions;
		pause = new Ui.PauseButton(actions, Ui.TEXT, Ui.BACKGROUND, Ui.LINE, true);
		tripChoice = new TripChoice(actions, true);
		historyChoice = new HistoryChoice(actions);
		runes = new RuneList(6, Ui.MUTED, r -> RuneList.smallRow(actions, r, null, 0));

		root.add(Ui.label("Runecraft Companion", Ui.bold(), Ui.TITLE));
		root.add(Ui.gap(6));
		root.add(buildHero());
		root.add(Ui.gap(6));

		JPanel strip = Ui.grid(1, TABS.length, 0, 0);
		for (int i = 0; i < TABS.length; i++)
		{
			int index = i;
			tabButtons[i] = new TabButton(TABS[i]);
			tabButtons[i].addActionListener(e ->
			{
				show(index);
				actions.setChoice(TAB_KEY, TABS[index]);
			});
			strip.add(tabButtons[i]);
		}
		root.add(strip);
		root.add(Ui.rule(Ui.LINE, 0, 6));

		pages[0] = buildSession();
		pages[1] = buildTrips();
		pages[2] = buildGoals();
		pages[3] = buildHistory();
		root.add(page);
		root.add(Ui.gap(6));
		JButton reset = Ui.withResetMenu(Ui.button("Reset ▾"), actions);
		root.add(Ui.buttonRow(reset));

		int saved = Arrays.asList(TABS).indexOf(actions.choice(TAB_KEY));
		show(Math.max(0, saved));
	}

	@Override
	public JComponent component()
	{
		return root;
	}

	private void show(int index)
	{
		if (index == shown)
		{
			return;
		}
		shown = index;
		for (int i = 0; i < TABS.length; i++)
		{
			tabButtons[i].setSelectedTab(i == index);
		}
		page.removeAll();
		page.add(pages[index]);
		page.revalidate();
		page.repaint();
	}

	private JComponent buildHero()
	{
		Ui.Card hero = Ui.Card.stack(Ui.CARD, 10, 10);
		hero.add(Ui.pair(Ui.line(6, dot, status), Ui.line(6, timer, pause)));
		hero.add(Ui.gap(8));
		hero.add(Ui.line(8, runeIcon, bigNumber, bigUnit));
		hero.add(Ui.gap(8));

		JPanel stats = Ui.grid(1, 3, 4, 0);
		stats.add(xp);
		stats.add(gp);
		stats.add(bonus);
		hero.add(stats);
		return hero;
	}

	private JComponent buildSession()
	{
		JPanel p = Ui.column();
		p.add(sessionRows);
		p.add(Ui.rule(Ui.LINE, 6, 6));
		p.add(runes);
		p.add(suppliesRule);
		essence.add(Ui.pair(Ui.label("Blood essence", Ui.small(), Ui.MUTED), essenceValue));
		essence.add(Ui.gap(4));
		essence.add(essenceBar);
		essence.add(Ui.gap(6));
		p.add(essence);
		p.add(pouches);
		return p;
	}

	private JComponent buildTrips()
	{
		JPanel p = Ui.column();
		p.add(tripChoice);
		p.add(Ui.gap(8));
		p.add(Ui.pair(place, tripTime));
		p.add(Ui.gap(4));
		tripBar.setToolTipText("This trip against your average trip");
		p.add(tripBar);
		p.add(Ui.gap(8));
		p.add(tripRows);
		return p;
	}

	private JComponent buildGoals()
	{
		JPanel p = Ui.column();
		p.add(Ui.pair(levelName, levelTime));
		p.add(Ui.gap(4));
		p.add(levelBar);
		p.add(Ui.gap(4));
		p.add(levelSub);
		runeGoal.add(Ui.gap(10));
		runeGoal.add(Ui.pair(runeGoalName, runeGoalTime));
		runeGoal.add(Ui.gap(4));
		runeGoal.add(runeGoalBar);
		runeGoal.add(Ui.gap(4));
		runeGoal.add(runeGoalSub);
		p.add(runeGoal);
		p.add(Ui.gap(10));
		p.add(Ui.buttonRow(Ui.withClearGoal(Ui.button("Clear goal"), actions)));
		return p;
	}

	private JComponent buildHistory()
	{
		JPanel p = Ui.column();
		p.add(historyChoice);
		p.add(Ui.gap(8));
		p.add(historyRows);
		p.add(Ui.gap(8));
		p.add(historyTable);
		return p;
	}

	@Override
	public void update(PanelData d)
	{
		// top card
		dot.setColor(Ui.statusColor(d));
		Ui.set(status, Ui.statusText(d), d.paused ? Ui.WARN : Color.WHITE);
		Ui.set(timer, Ui.clock(d.activeMillis), Ui.TIME);
		pause.setPaused(d.paused);
		if (d.mainRuneId != runeIconId)
		{
			runeIconId = d.mainRuneId;
			runeIcon.setIcon(null);
			if (runeIconId > 0)
			{
				actions.icon(runeIcon, runeIconId, 36, 32);
			}
			runeIcon.setVisible(runeIconId > 0);
		}
		bigNumber.setText(d.mainName == null ? "-" : Ui.rate(d.mainPerHour));
		bigUnit.setText(d.mainName == null ? "runes / hr" : d.mainName.toLowerCase(Locale.ROOT) + " / hr");
		xp.set(Ui.rate(d.xpPerHour), Color.WHITE);
		gp.set(GpFormat.shortGp(d.gpPerHour), Ui.GOLD);
		bonus.set(GpFormat.multiplier(d.bonusPercent), Ui.BONUS);

		// Session
		sessionRows.begin();
		sessionRows.row("All runes / hr", Ui.rate(d.allRunesPerHour), Color.WHITE);
		sessionRows.row("Crafts", Ui.count(d.crafts), Color.WHITE);
		if (d.showBlocks)
		{
			sessionRows.row("Blocks imbued", Ui.count(d.blocksImbued), Color.WHITE);
		}
		sessionRows.row("Bonus runes", Ui.rate(d.bonusRunes), Ui.BONUS);
		if (d.hasCosts)
		{
			sessionRows.row("Profit / hr", GpFormat.shortGp(d.profitPerHour), Ui.GOLD);
		}
		sessionRows.end();
		runes.update(d.rows);
		boolean hasEssence = d.essenceCharges >= 0;
		suppliesRule.setVisible(hasEssence || !d.pouchNames.isEmpty());
		essence.setVisible(hasEssence);
		if (hasEssence)
		{
			Ui.set(essenceValue, Ui.essenceText(d) + " left", Ui.essenceLow(d) ? Ui.WARN : Ui.TEXT);
			essenceBar.set(Ui.essenceFraction(d), Ui.essenceLow(d) ? Ui.WARN : Ui.BLOOD);
		}
		pouches.begin();
		for (int i = 0; i < d.pouchNames.size(); i++)
		{
			boolean repair = d.pouchRepair.get(i);
			pouches.row(d.pouchNames.get(i), repair ? "Repair! " + d.pouchUses.get(i) : d.pouchUses.get(i),
				repair ? Ui.WARN : Ui.MUTED);
		}
		pouches.end();

		// Trips
		tripChoice.update(d);
		place.setText(d.currentPlace == null ? "No trip yet" : "Now: " + d.currentPlace);
		tripTime.setText(Ui.clock(d.currentTripMillis));
		tripBar.set(Ui.tripProgress(d), Ui.TIME);
		tripRows.begin();
		if (d.currentTripRunes > 0)
		{
			tripRows.row("Runes this trip", Ui.count(d.currentTripRunes), Color.WHITE);
		}
		tripRows.row("Trips", Ui.count(d.trips), Color.WHITE);
		tripRows.row("Avg trip", Ui.time(d.avgTripMillis), Color.WHITE);
		tripRows.row("Fastest", Ui.time(d.fastestTripMillis), Ui.BONUS);
		tripRows.row("Last trip", Ui.time(d.lastTripMillis), Color.WHITE);
		tripRows.row("Avg runes / trip", Ui.count(d.avgTripRunes), Color.WHITE);
		tripRows.end();

		// Goals
		levelName.setText("Level " + d.goalLevel);
		Ui.set(levelTime, Ui.levelTime(d), Ui.levelReached(d) ? Ui.BONUS : Ui.TIME);
		levelBar.set(Ui.levelReached(d) ? 1 : d.levelProgress, Ui.TIME);
		levelSub.setText(Ui.levelReached(d) ? "Goal reached, set a new one in the settings"
			: "Level " + d.currentLevel + " · " + Ui.xpLeft(d));
		runeGoal.setVisible(d.goalRunes > 0);
		if (d.goalRunes > 0)
		{
			runeGoalName.setText(Ui.runeGoalText(d));
			Ui.set(runeGoalTime, Ui.runeGoalTime(d), Ui.runeGoalReached(d) ? Ui.BONUS : Ui.TIME);
			runeGoalBar.set(d.runeGoalProgress, "blood".equals(d.goalRuneName) ? Ui.BLOOD : Ui.OTHER_RUNE);
			runeGoalSub.setText(Ui.runeGoalReached(d) ? "Goal reached!" : Ui.count(d.runesLeft) + " runes left");
		}

		// History
		historyChoice.update(d);
		historyRows.begin();
		historyRows.row("Today", Ui.rate(d.todayRunes) + (d.todayMillis < 0 ? "" : " · " + PanelData.formatTime(d.todayMillis)), Color.WHITE);
		historyRows.row(d.bestDate == null ? "Best day" : "Best · " + Ui.shortDate(d.bestDate),
			d.bestDate == null ? "-" : Ui.rate(d.bestRunes) + (d.bestMillis < 0 ? "" : " · " + PanelData.formatTime(d.bestMillis)), Color.WHITE);
		historyRows.row("All time", Ui.rate(d.allRunes) + (d.allMillis < 0 ? "" : " · " + PanelData.formatTime(d.allMillis)), Color.WHITE);
		historyRows.end();
		historyTable.setVisible(d.historyFilter == 0);
		historyTable.update(d.historyTypes);
	}

	/** A tab: its name, with a red line under it when open. Drawn by hand, so every look shows it the same. */
	private static final class TabButton extends JButton
	{
		private boolean selected;

		TabButton(String text)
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
			setPreferredSize(new Dimension(10, 28));
		}

		void setSelectedTab(boolean selected)
		{
			this.selected = selected;
			getAccessibleContext().setAccessibleDescription(selected ? "open" : null);
			repaint();
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			FontMetrics fm = g2.getFontMetrics(getFont());
			String text = getText();
			g2.setFont(getFont());
			g2.setColor(selected || getModel().isRollover() ? Color.WHITE : Ui.MUTED);
			int y = (getHeight() - 2 - fm.getHeight()) / 2 + fm.getAscent();
			g2.drawString(text, (getWidth() - fm.stringWidth(text)) / 2, y);
			if (selected)
			{
				g2.setColor(new Color(224, 64, 64));
				g2.fillRect(0, getHeight() - 2, getWidth(), 2);
			}
			g2.dispose();
		}
	}
}
