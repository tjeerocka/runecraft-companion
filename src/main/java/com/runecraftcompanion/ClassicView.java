package com.runecraftcompanion;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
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
 * The first side panel ("Classic"): a card with the most important numbers, then sections
 * you can fold (Session, Trips, Goals, History, Runes crafted) and the buttons.
 */
final class ClassicView implements PanelView
{
	private static final Color BLOOD = new Color(200, 40, 40);
	private static final Color TITLE_RED = new Color(224, 64, 64);
	private static final Color MUTED = new Color(150, 150, 150);

	private final PanelActions actions;
	private final JPanel root = Ui.column();

	// top card
	private final Ui.Dot statusDot = new Ui.Dot();
	private final JLabel statusLabel = Ui.label("", Ui.small(), MUTED);
	private final JButton pauseButton = Ui.button("Pause");
	private final JLabel bigNumber = Ui.label("-", Ui.big(2), Color.WHITE);
	private final JLabel bigUnit = Ui.label("", Ui.regular(), MUTED);
	private final JLabel heroSub = Ui.label(" ", Ui.small(), MUTED);
	private final Ui.Stat chipXp = chip("XP / HR");
	private final Ui.Stat chipGp = chip("GP / HR");
	private final Ui.Stat chipBonus = chip("BONUS");

	// sections
	private final Ui.Rows session = rows();
	private final Ui.Bar essenceBar = new Ui.Bar(5, 9);
	private final TripChoice tripChoice;
	private final JLabel nowLeft = Ui.label("", Ui.regular(), Color.LIGHT_GRAY);
	private final JLabel nowRight = Ui.label("", Ui.regular(), Ui.TIME);
	private final Ui.Rows trips = rows();
	private final JLabel levelLeft = Ui.label("", Ui.regular(), Color.LIGHT_GRAY);
	private final JLabel levelRight = Ui.label("", Ui.regular(), Ui.TIME);
	private final Ui.Bar levelBar = new Ui.Bar(5, 9);
	private final JLabel runeGoalLeft = Ui.label("", Ui.regular(), Color.LIGHT_GRAY);
	private final JLabel runeGoalRight = Ui.label("", Ui.regular(), Ui.TIME);
	private final JPanel runeGoalLine = Ui.pair(runeGoalLeft, runeGoalRight);
	private final Ui.Bar runeGoalBar = new Ui.Bar(5, 9);
	private final JLabel goalSub = Ui.label("", Ui.small(), MUTED);
	private final HistoryChoice historyChoice;
	private final Ui.Rows history = rows();
	private final HistoryTable historyTable = new HistoryTable(Color.LIGHT_GRAY, MUTED, Ui.LINE);
	private final RuneList runes;
	private final Ui.Section sessionSec;
	private final Ui.Section tripsSec;
	private final Ui.Section goalsSec;
	private final Ui.Section historySec;
	private final Ui.Section runesSec;

	ClassicView(PanelActions actions)
	{
		this.actions = actions;
		tripChoice = new TripChoice(actions, true);
		historyChoice = new HistoryChoice(actions);
		runes = new RuneList(0, MUTED, this::runeRow);

		root.add(buildHero());
		root.add(Ui.gap(6));

		JPanel sessionBody = Ui.column();
		sessionBody.add(session);
		essenceBar.setVisible(false);
		sessionBody.add(essenceBar);
		sessionSec = section("session", "Session", sessionBody);

		JPanel tripsBody = Ui.column();
		tripsBody.add(tripChoice);
		tripsBody.add(Ui.gap(5));
		tripsBody.add(Ui.pair(nowLeft, nowRight));
		tripsBody.add(Ui.gap(3));
		tripsBody.add(trips);
		tripsSec = section("trips", "Trips", tripsBody);

		JPanel goalsBody = Ui.column();
		goalsBody.add(Ui.pair(levelLeft, levelRight));
		goalsBody.add(levelBar);
		goalsBody.add(runeGoalLine);
		goalsBody.add(runeGoalBar);
		goalsBody.add(goalSub);
		goalsSec = section("goals", "Goals", goalsBody);

		JPanel historyBody = Ui.column();
		historyBody.add(historyChoice);
		historyBody.add(Ui.gap(5));
		historyBody.add(history);
		historyBody.add(Ui.gap(6));
		historyBody.add(historyTable);
		historySec = section("history", "History", historyBody);

		runesSec = section("runes", "Runes crafted", runes);

		for (JComponent c : new JComponent[]{sessionSec, tripsSec, goalsSec, historySec, runesSec})
		{
			root.add(c);
			root.add(Ui.gap(6));
		}
		root.add(Ui.buttonRow(Ui.withResetMenu(Ui.button("Reset ▾"), actions),
			Ui.withClearGoal(Ui.button("Clear goal"), actions)));

		pauseButton.addActionListener(e -> actions.togglePause());
	}

	@Override
	public JComponent component()
	{
		return root;
	}

	private JPanel buildHero()
	{
		Ui.Card hero = new Ui.Card(Ui.CARD, BLOOD);
		hero.setLayout(new BoxLayout(hero, BoxLayout.Y_AXIS));
		hero.setBorder(BorderFactory.createEmptyBorder(8, 11, 8, 8));

		hero.add(Ui.label("Runecraft Companion", Ui.bold(), TITLE_RED));
		hero.add(Ui.gap(2));

		// status light + text on the left, pause on the right
		JPanel left = new JPanel(new BorderLayout(5, 0));
		left.setOpaque(false);
		left.add(statusDot, BorderLayout.WEST);
		left.add(statusLabel, BorderLayout.CENTER);
		pauseButton.setMargin(new Insets(2, 6, 2, 6));
		pauseButton.setToolTipText("Pause: the timers stop and nothing is counted. Resumes by itself when you gain Runecraft xp.");
		hero.add(Ui.pair(left, pauseButton));
		hero.add(Ui.gap(2));

		// big number: runes per hour of the rune you craft now
		JPanel big = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		big.setOpaque(false);
		big.setAlignmentX(JComponent.LEFT_ALIGNMENT);
		bigUnit.setBorder(BorderFactory.createEmptyBorder(9, 6, 0, 0));
		big.add(bigNumber);
		big.add(bigUnit);
		big.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
		hero.add(big);
		hero.add(heroSub);
		hero.add(Ui.gap(6));

		JPanel chips = new JPanel(new GridLayout(1, 3, 4, 0));
		chips.setOpaque(false);
		chips.setAlignmentX(JComponent.LEFT_ALIGNMENT);
		chips.add(chipXp);
		chips.add(chipGp);
		chips.add(chipBonus);
		chips.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
		hero.add(chips);
		return hero;
	}

	private static Ui.Stat chip(String caption)
	{
		Ui.Stat s = new Ui.Stat(caption, Ui.INSET, false, false);
		s.caption.setForeground(MUTED);
		return s;
	}

	private static Ui.Rows rows()
	{
		Font font = Ui.regular();
		return new Ui.Rows(3, font, Color.LIGHT_GRAY, font, null, 0, 0);
	}

	private Ui.Section section(String key, String title, JComponent body)
	{
		return new Ui.Section(actions, key, true, Ui.label(title, Ui.bold(), Color.WHITE), body, 7, 8);
	}

	@Override
	public void update(PanelData d)
	{
		statusDot.setColor(d.paused ? Color.ORANGE : d.crafting ? new Color(86, 196, 86) : MUTED);
		Ui.set(statusLabel, Ui.statusText(d) + " - " + PanelData.formatTime(d.activeMillis),
			d.paused ? Color.ORANGE : d.crafting ? new Color(127, 209, 127) : MUTED);
		pauseButton.setText(d.paused ? "Resume" : "Pause");

		// big number
		if (d.mainName == null)
		{
			bigNumber.setText("-");
			bigUnit.setText("runes / hr");
			heroSub.setText("Craft some runes to start.");
		}
		else
		{
			String what = d.mainName.toLowerCase();
			bigNumber.setText(GpFormat.shortRate(d.mainPerHour));
			bigUnit.setText(what + " / hr");
			heroSub.setText(GpFormat.shortRate(d.mainCount) + " " + Ui.mainWhat(d) + ", +" + GpFormat.shortRate(d.mainToday) + " today");
		}
		chipXp.set(GpFormat.shortRate(d.xpPerHour), Color.WHITE);
		chipGp.set(GpFormat.shortGp(d.gpPerHour), Ui.GOLD);
		chipBonus.set(GpFormat.multiplier(d.bonusPercent), Ui.BONUS);

		// Session
		session.begin();
		if (d.hasCosts)
		{
			session.row("Profit / hr", GpFormat.shortGp(d.profitPerHour), Ui.GOLD);
		}
		session.row("All runes / hr", GpFormat.shortRate(d.allRunesPerHour), Color.WHITE);
		session.row("Crafts", Ui.count(d.crafts), Color.WHITE);
		if (d.showBlocks)
		{
			// only at Zeah (blood / soul altar there, or the Dark Altar)
			session.row("Blocks imbued", Ui.count(d.blocksImbued), Color.WHITE);
		}
		session.row("Bonus runes", GpFormat.shortRate(d.bonusRunes), Ui.BONUS);
		if (d.essenceCharges >= 0)
		{
			session.row("Blood essence", Ui.essenceText(d), Ui.essenceLow(d) ? Color.ORANGE : Ui.BONUS);
		}
		// essence pouches: fills left before they decay (orange = repair soon)
		for (int i = 0; i < d.pouchNames.size(); i++)
		{
			String uses = d.pouchUses.get(i);
			boolean repair = d.pouchRepair.get(i);
			session.row(d.pouchNames.get(i), repair ? "Repair! " + uses : uses + " durability",
				repair ? Color.ORANGE : Color.LIGHT_GRAY);
		}
		session.end();
		essenceBar.setVisible(d.essenceCharges >= 0);
		essenceBar.set(Ui.essenceFraction(d), Ui.essenceLow(d) ? Color.ORANGE : Ui.BONUS);
		sessionSec.setSummary(GpFormat.shortRate(d.xpPerHour) + " xp / hr");

		// Trips
		tripChoice.update(d);
		nowLeft.setText(d.currentPlace == null ? "Current trip" : "Now: " + d.currentPlace);
		nowRight.setText(Ui.time(d.currentTripMillis));
		trips.begin();
		if (d.currentTripRunes > 0)
		{
			trips.row("Runes this trip", Ui.count(d.currentTripRunes), Color.LIGHT_GRAY);
		}
		trips.row("Trips", Ui.count(d.trips), Color.WHITE);
		trips.row("Avg trip", Ui.time(d.avgTripMillis), Color.WHITE);
		trips.row("Fastest", Ui.time(d.fastestTripMillis), Ui.BONUS);
		trips.row("Last trip", Ui.time(d.lastTripMillis), Color.LIGHT_GRAY);
		trips.row("Avg runes / trip", Ui.count(d.avgTripRunes), Color.WHITE);
		trips.end();
		tripsSec.setSummary(d.currentTripMillis >= 0 ? "now " + Ui.time(d.currentTripMillis) : Ui.count(d.trips) + " trips");

		// Goals
		boolean levelDone = Ui.levelReached(d);
		levelLeft.setText("Level " + d.goalLevel);
		Ui.set(levelRight, Ui.levelTime(d), levelDone ? Ui.BONUS : Ui.TIME);
		levelBar.set(d.levelProgress, Ui.TIME);
		boolean runeGoal = d.goalRunes > 0;
		runeGoalLine.setVisible(runeGoal);
		runeGoalBar.setVisible(runeGoal);
		if (runeGoal)
		{
			runeGoalLeft.setText(Ui.runeGoalText(d));
			Ui.set(runeGoalRight, Ui.runeGoalTime(d), Ui.runeGoalReached(d) ? Ui.BONUS : Ui.TIME);
			runeGoalBar.set(d.runeGoalProgress, "blood".equals(d.goalRuneName) ? BLOOD : Ui.OTHER_RUNE);
		}
		String sub = Ui.xpLeft(d);
		if (runeGoal && d.runesLeft > 0)
		{
			sub += (sub.isEmpty() ? "" : ", ") + Ui.count(d.runesLeft) + " runes left";
		}
		goalSub.setText(sub);
		goalSub.setVisible(!sub.isEmpty());
		goalsSec.setSummary(levelDone ? "level " + d.goalLevel + " reached" : "lvl " + d.goalLevel + " in " + Ui.time(d.goalLevelMillis));

		// History
		historyChoice.update(d);
		history.begin();
		history.row("Today", GpFormat.shortRate(d.todayRunes) + " runes", Color.WHITE);
		history.row("", d.todayMillis < 0 ? "" : PanelData.formatTime(d.todayMillis), MUTED);
		history.row("Best day", d.bestDate == null ? "-" : GpFormat.shortRate(d.bestRunes) + " runes", TITLE_RED);
		history.row(PanelData.formatDate(d.bestDate), d.bestDate == null || d.bestMillis < 0 ? "" : PanelData.formatTime(d.bestMillis), MUTED);
		history.row("All time", GpFormat.shortRate(d.allRunes) + " runes", Color.WHITE);
		history.row(d.days + (d.days == 1 ? " day" : " days"), d.allMillis < 0 ? "" : PanelData.formatTime(d.allMillis), MUTED);
		history.end();
		historyTable.setVisible(d.historyFilter == 0);
		historyTable.update(d.historyTypes);
		historySec.setSummary(GpFormat.shortRate(d.todayRunes) + " today");

		// Runes crafted
		runes.update(d.rows);
		runesSec.setSummary(d.rows.size() + (d.rows.size() == 1 ? " type" : " types"));
	}

	/** Rune row: icon, name with a share bar (the most crafted rune = full bar), count and per hour. */
	private RuneList.Row runeRow(PanelData.Row first)
	{
		JPanel row = new JPanel(new BorderLayout(7, 0));
		row.setOpaque(false);
		row.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

		JLabel icon = new JLabel();
		icon.setPreferredSize(new Dimension(36, 32));
		actions.icon(icon, first.itemId, 36, 32);
		row.add(icon, BorderLayout.WEST);

		JPanel mid = Ui.column();
		JLabel name = Ui.label("", Ui.regular(), first.itemId == RuneIds.BLOOD_RUNE ? TITLE_RED : Color.WHITE);
		mid.add(Ui.gap(5));
		mid.add(name);
		Ui.Bar bar = new Ui.Bar(5, 9);
		mid.add(bar);
		row.add(mid, BorderLayout.CENTER);

		JLabel count = Ui.label("", Ui.regular(), Color.WHITE);
		count.setHorizontalAlignment(SwingConstants.RIGHT);
		JLabel perHour = Ui.label("", Ui.small(), MUTED);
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
				count.setText(GpFormat.shortRate(r.count));
				perHour.setText(GpFormat.shortRate(r.perHour) + " / hr");
				bar.set(r.count / (double) most, Ui.runeColor(r.itemId));
			}
		};
	}
}
