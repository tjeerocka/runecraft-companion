package com.runecraftcompanion;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * "Overview": everything on one scroll, in clear cards. The main number on top, then the
 * trip in progress, goals, runes, session numbers, supplies and (folded) history.
 */
final class OverviewView implements PanelView
{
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
	private final JLabel crafted = Ui.label("", Ui.small(), Ui.MUTED);
	private final JLabel today = Ui.label("", Ui.small(), Ui.BONUS);
	private final Ui.Stat xp = tile("XP / HR");
	private final Ui.Stat gp = tile("GP / HR");
	private final Ui.Stat bonus = tile("BONUS");

	// trips
	private final TripChoice tripChoice;
	private final JLabel place = Ui.label("", Ui.bold(), Color.WHITE);
	private final JLabel tripTime = Ui.label("", Ui.bold(), Ui.TIME);
	private final Ui.Bar tripBar = new Ui.Bar(6, 6);
	private final JLabel avgTrip = Ui.label("", Ui.small(), Ui.MUTED);
	private final JLabel avgRunes = Ui.label("", Ui.small(), Ui.MUTED);
	private final Ui.Stat trips = centered("trips");
	private final Ui.Stat fastest = centered("fastest");
	private final Ui.Stat last = centered("last");

	// goals
	private final JLabel levelName = Ui.label("", Ui.bold(), Color.WHITE);
	private final JLabel levelTime = Ui.label("", Ui.regular(), Ui.TIME);
	private final Ui.Bar levelBar = new Ui.Bar(6, 6);
	private final JLabel levelSub = Ui.label("", Ui.small(), Ui.MUTED);
	private final JPanel runeGoal = Ui.column();
	private final JLabel runeGoalName = Ui.label("", Ui.bold(), Color.WHITE);
	private final JLabel runeGoalTime = Ui.label("", Ui.regular(), Ui.TIME);
	private final Ui.Bar runeGoalBar = new Ui.Bar(6, 6);
	private final JLabel runeGoalSub = Ui.label("", Ui.small(), Ui.MUTED);

	// runes, session, supplies
	private final RuneList runes;
	private final JPanel sessionGrid = Ui.grid(0, 2, 4, 4);
	private final Ui.Stat allRunes = tile("all runes / hr");
	private final Ui.Stat crafts = tile("crafts");
	private final Ui.Stat bonusRunes = tile("bonus runes");
	private final Ui.Stat profit = tile("profit / hr");
	private final Ui.Stat blocks = tile("blocks imbued");
	private final List<Ui.Stat> shownTiles = new ArrayList<>();
	private final Ui.Card supplies = Ui.Card.stack(Ui.CARD, 10, 10);
	private final JPanel essence = Ui.column();
	private final JLabel essenceValue = Ui.label("", Ui.small(), Ui.TEXT);
	private final Ui.Bar essenceBar = new Ui.Bar(4, 4);
	private final Ui.Rows pouches = new Ui.Rows(4, Ui.small(), Color.WHITE, Ui.bold(), null, 0, 0);

	// history (folded at first)
	private final HistoryChoice historyChoice;
	private final Ui.Rows history = Ui.Rows.plain(3);
	private final HistoryTable historyTable = new HistoryTable(Color.LIGHT_GRAY, Ui.MUTED, Ui.LINE);
	private final Ui.Section historySec;

	OverviewView(PanelActions actions)
	{
		this.actions = actions;
		pause = new Ui.PauseButton(actions, Ui.TEXT, Ui.BACKGROUND, Ui.LINE, true);
		tripChoice = new TripChoice(actions, false);
		historyChoice = new HistoryChoice(actions);
		runes = new RuneList(8, Ui.MUTED, this::runeRow);

		root.add(Ui.label("Runecraft Companion", Ui.bold(), Ui.TITLE));
		root.add(Ui.gap(6));
		root.add(buildHero());
		root.add(Ui.gap(6));
		root.add(buildTrips());
		root.add(Ui.gap(6));
		root.add(buildGoals());
		root.add(Ui.gap(6));

		Ui.Card runesCard = Ui.Card.stack(Ui.CARD, 10, 10);
		runesCard.add(Ui.caption("Runes crafted"));
		runesCard.add(Ui.gap(8));
		runesCard.add(runes);
		root.add(runesCard);
		root.add(Ui.gap(6));

		Ui.Card sessionCard = Ui.Card.stack(Ui.CARD, 10, 10);
		sessionCard.add(Ui.caption("Session"));
		sessionCard.add(Ui.gap(6));
		sessionCard.add(sessionGrid);
		root.add(sessionCard);
		root.add(Ui.gap(6));

		supplies.add(Ui.caption("Supplies"));
		supplies.add(Ui.gap(6));
		essence.add(Ui.pair(Ui.label("Blood essence", Ui.small(), Color.WHITE), essenceValue));
		essence.add(Ui.gap(4));
		essence.add(essenceBar);
		essence.add(Ui.gap(6));
		supplies.add(essence);
		supplies.add(pouches);
		root.add(supplies);
		root.add(Ui.gap(6));

		JPanel historyBody = Ui.column();
		historyBody.add(historyChoice);
		historyBody.add(Ui.gap(6));
		historyBody.add(history);
		historyBody.add(Ui.gap(6));
		historyBody.add(historyTable);
		historySec = new Ui.Section(actions, "overview.history", false, Ui.caption("History"), historyBody, 9, 10);
		root.add(historySec);
		root.add(Ui.gap(6));

		root.add(Ui.buttonRow(Ui.withResetMenu(Ui.button("Reset ▾"), actions),
			Ui.withClearGoal(Ui.button("Clear goal"), actions)));
	}

	@Override
	public JComponent component()
	{
		return root;
	}

	private JComponent buildHero()
	{
		Ui.Card hero = Ui.Card.stack(Ui.CARD, 10, 10);
		hero.add(Ui.pair(Ui.line(6, dot, status), Ui.line(6, timer, pause)));
		hero.add(Ui.gap(8));

		JPanel number = Ui.column();
		number.add(bigNumber);
		number.add(bigUnit);
		hero.add(Ui.line(10, runeIcon, number));
		hero.add(Ui.gap(6));
		hero.add(Ui.line(0, crafted, today));
		hero.add(Ui.gap(8));

		JPanel chips = Ui.grid(1, 3, 4, 0);
		chips.add(xp);
		chips.add(gp);
		chips.add(bonus);
		hero.add(chips);
		return hero;
	}

	private JComponent buildTrips()
	{
		Ui.Card card = Ui.Card.stack(Ui.CARD, 10, 10);
		tripChoice.setPreferredSize(new Dimension(120, tripChoice.getPreferredSize().height));
		card.add(Ui.pair(Ui.caption("Trips"), tripChoice));
		card.add(Ui.gap(6));
		card.add(Ui.pair(place, tripTime));
		card.add(Ui.gap(6));
		tripBar.setToolTipText("This trip against your average trip");
		card.add(tripBar);
		card.add(Ui.gap(6));
		card.add(Ui.pair(avgTrip, avgRunes));
		card.add(Ui.gap(6));
		JPanel stats = Ui.grid(1, 3, 4, 0);
		stats.add(trips);
		stats.add(fastest);
		stats.add(last);
		card.add(stats);
		return card;
	}

	private JComponent buildGoals()
	{
		Ui.Card card = Ui.Card.stack(Ui.CARD, 10, 10);
		card.add(Ui.caption("Goals"));
		card.add(Ui.gap(6));
		card.add(Ui.pair(levelName, levelTime));
		card.add(Ui.gap(4));
		card.add(levelBar);
		card.add(Ui.gap(4));
		card.add(levelSub);

		runeGoal.add(Ui.gap(10));
		runeGoal.add(Ui.pair(runeGoalName, runeGoalTime));
		runeGoal.add(Ui.gap(4));
		runeGoal.add(runeGoalBar);
		runeGoal.add(Ui.gap(4));
		runeGoal.add(runeGoalSub);
		card.add(runeGoal);
		return card;
	}

	private static Ui.Stat tile(String caption)
	{
		return new Ui.Stat(caption, Ui.INSET, false, false);
	}

	private static Ui.Stat centered(String caption)
	{
		return new Ui.Stat(caption, Ui.INSET, true, false);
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
		bigUnit.setText(Ui.mainWhat(d) + " per hour");
		if (d.mainName == null)
		{
			crafted.setText("Craft some runes to start.");
			today.setText("");
		}
		else
		{
			crafted.setText(Ui.rate(d.mainCount) + " crafted · ");
			today.setText("+" + Ui.rate(d.mainToday) + " today");
		}
		xp.set(Ui.rate(d.xpPerHour), Color.WHITE);
		gp.set(GpFormat.shortGp(d.gpPerHour), Ui.GOLD);
		bonus.set(GpFormat.multiplier(d.bonusPercent), Ui.BONUS);

		// trips
		tripChoice.update(d);
		place.setText(d.currentPlace == null ? "No trip yet" : d.currentPlace);
		tripTime.setText(Ui.clock(d.currentTripMillis));
		tripBar.set(Ui.tripProgress(d), Ui.TIME);
		avgTrip.setText("avg trip " + Ui.clock(d.avgTripMillis));
		avgRunes.setText(d.trips == 0 ? "" : "~" + Ui.count(d.avgTripRunes) + " runes / trip");
		trips.set(Ui.count(d.trips), Color.WHITE);
		fastest.set(Ui.clock(d.fastestTripMillis), Ui.BONUS);
		last.set(Ui.clock(d.lastTripMillis), Color.WHITE);

		// goals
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

		runes.update(d.rows);
		updateSession(d);
		updateSupplies(d);

		// history
		historyChoice.update(d);
		history.begin();
		history.row("Today", Ui.rate(d.todayRunes) + (d.todayMillis < 0 ? "" : " · " + PanelData.formatTime(d.todayMillis)), Color.WHITE);
		history.row(d.bestDate == null ? "Best day" : "Best · " + Ui.shortDate(d.bestDate),
			d.bestDate == null ? "-" : Ui.rate(d.bestRunes) + (d.bestMillis < 0 ? "" : " · " + PanelData.formatTime(d.bestMillis)), Color.WHITE);
		history.row("All time", Ui.rate(d.allRunes) + (d.allMillis < 0 ? "" : " · " + PanelData.formatTime(d.allMillis)), Color.WHITE);
		history.end();
		historyTable.setVisible(d.historyFilter == 0);
		historyTable.update(d.historyTypes);
		historySec.setSummary("Today " + Ui.rate(d.todayRunes) + " runes");
	}

	/** Session tiles: profit only with costs (blood essence, extracts), blocks only at Zeah. */
	private void updateSession(PanelData d)
	{
		List<Ui.Stat> tiles = new ArrayList<>();
		tiles.add(allRunes);
		tiles.add(crafts);
		tiles.add(bonusRunes);
		if (d.hasCosts)
		{
			tiles.add(profit);
		}
		if (d.showBlocks)
		{
			tiles.add(blocks);
		}
		if (!tiles.equals(shownTiles))
		{
			shownTiles.clear();
			shownTiles.addAll(tiles);
			sessionGrid.removeAll();
			for (Ui.Stat t : tiles)
			{
				sessionGrid.add(t);
			}
			sessionGrid.revalidate();
			sessionGrid.repaint();
		}
		allRunes.set(Ui.rate(d.allRunesPerHour), Color.WHITE);
		crafts.set(Ui.count(d.crafts), Color.WHITE);
		bonusRunes.set(Ui.rate(d.bonusRunes), Ui.BONUS);
		profit.set(GpFormat.shortGp(d.profitPerHour), Ui.GOLD);
		blocks.set(Ui.count(d.blocksImbued), Color.WHITE);
	}

	/** Blood essence and essence pouches; hidden when you use neither. */
	private void updateSupplies(PanelData d)
	{
		boolean hasEssence = d.essenceCharges >= 0;
		supplies.setVisible(hasEssence || !d.pouchNames.isEmpty());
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
	}

	/** Icon, name and count; under them a share bar (the most crafted rune = full) and the rate. */
	private RuneList.Row runeRow(PanelData.Row first)
	{
		JPanel row = new JPanel(new BorderLayout(8, 0));
		row.setOpaque(false);
		JLabel icon = new JLabel();
		actions.icon(icon, first.itemId, 36, 32);
		row.add(icon, BorderLayout.WEST);

		JLabel name = Ui.label("", Ui.bold(), Color.WHITE);
		JLabel count = Ui.label("", Ui.bold(), Color.WHITE);
		Ui.Bar bar = new Ui.Bar(4, 8);
		JLabel perHour = Ui.label("", Ui.small(), Ui.MUTED);
		JPanel under = new JPanel(new BorderLayout(6, 0));
		under.setOpaque(false);
		under.setAlignmentX(JComponent.LEFT_ALIGNMENT);
		under.add(bar, BorderLayout.CENTER);
		under.add(perHour, BorderLayout.EAST);
		JPanel mid = Ui.column();
		mid.add(Ui.pair(name, count));
		mid.add(Ui.gap(2));
		mid.add(under);
		row.add(mid, BorderLayout.CENTER);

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
				bar.set(r.count / (double) most, Ui.runeColor(r.itemId));
			}
		};
	}
}
