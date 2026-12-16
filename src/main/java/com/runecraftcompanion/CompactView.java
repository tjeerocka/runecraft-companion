package com.runecraftcompanion;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** "Compact": short rows in groups, like the XP tracker. Everything visible, in little space. */
final class CompactView implements PanelView
{
	private final PanelActions actions;
	private final JPanel root = Ui.column();

	private final Ui.Dot dot = new Ui.Dot();
	private final JLabel status = Ui.label("", Ui.small(), Color.WHITE);
	private final JLabel timer = Ui.label("", Ui.bold(), Ui.TIME);
	private final Ui.PauseButton pause;
	private final Ui.Rows session = rows();
	private final Ui.Rows trip = rows();
	private final GoalLine level = new GoalLine();
	private final GoalLine runeGoal = new GoalLine();
	private final RuneList runes;
	private final JLabel suppliesCaption = caption("Supplies");
	private final Ui.Rows supplies = rows();
	private final Ui.Rows history = rows();

	CompactView(PanelActions actions)
	{
		this.actions = actions;
		pause = new Ui.PauseButton(actions, Ui.TEXT, Ui.CARD, Ui.LINE, true);
		runes = new RuneList(1, Ui.MUTED, r -> RuneList.smallRow(actions, r, Ui.CARD, 8));

		root.add(Ui.pair(Ui.label("Runecraft Companion", Ui.bold(), Ui.TITLE), pause));
		root.add(Ui.gap(4));
		root.add(Ui.pair(Ui.line(6, dot, status), timer));

		root.add(caption("Session"));
		root.add(session);
		root.add(caption("Trip"));
		root.add(trip);
		root.add(caption("Goals"));
		root.add(level);
		root.add(Ui.gap(1));
		root.add(runeGoal);
		root.add(caption("Runes"));
		root.add(runes);
		root.add(suppliesCaption);
		root.add(supplies);
		root.add(caption("History"));
		root.add(history);
		root.add(Ui.gap(8));
		root.add(Ui.buttonRow(Ui.withResetMenu(Ui.button("Reset ▾"), actions),
			Ui.withClearGoal(Ui.button("Clear goal"), actions)));
	}

	@Override
	public JComponent component()
	{
		return root;
	}

	private static Ui.Rows rows()
	{
		return new Ui.Rows(1, Ui.small(), Ui.MUTED, Ui.bold(), Ui.CARD, 3, 8);
	}

	private static JLabel caption(String text)
	{
		JLabel c = Ui.caption(text);
		c.setBorder(BorderFactory.createEmptyBorder(8, 2, 3, 0));
		return c;
	}

	@Override
	public void update(PanelData d)
	{
		dot.setColor(Ui.statusColor(d));
		Ui.set(status, Ui.statusText(d), d.paused ? Ui.WARN : Color.WHITE);
		Ui.set(timer, Ui.clock(d.activeMillis), Ui.TIME);
		pause.setPaused(d.paused);

		session.begin();
		String main = d.mainName == null ? "Runes / hr" : d.mainName + " / hr";
		session.row(main, d.mainName == null ? "-" : Ui.rate(d.mainPerHour), Color.WHITE);
		session.lastLabel().setForeground(Color.WHITE);
		session.row("XP / hr", Ui.rate(d.xpPerHour), Color.WHITE);
		session.row("GP / hr", GpFormat.shortGp(d.gpPerHour), Ui.GOLD);
		if (d.hasCosts)
		{
			session.row("Profit / hr", GpFormat.shortGp(d.profitPerHour), Ui.GOLD);
		}
		session.row("All runes / hr", Ui.rate(d.allRunesPerHour), Color.WHITE);
		session.row("Bonus", GpFormat.multiplier(d.bonusPercent) + " · " + Ui.rate(d.bonusRunes) + " runes", Ui.BONUS);
		session.row("Crafts", Ui.count(d.crafts), Color.WHITE);
		if (d.showBlocks)
		{
			session.row("Blocks imbued", Ui.count(d.blocksImbued), Color.WHITE);
		}
		session.end();

		trip.begin();
		trip.row(d.currentPlace == null ? "No trip yet" : d.currentPlace, Ui.clock(d.currentTripMillis), Ui.TIME);
		trip.lastLabel().setForeground(Color.WHITE);
		trip.row("Trips", Ui.count(d.trips), Color.WHITE);
		trip.row("Avg / fastest", Ui.clock(d.avgTripMillis) + " / " + Ui.clock(d.fastestTripMillis), Color.WHITE);
		trip.row("Avg runes / trip", Ui.count(d.avgTripRunes), Color.WHITE);
		trip.end();

		level.set("Level " + d.goalLevel, Ui.levelReached(d) ? 1 : d.levelProgress, Ui.TIME,
			Ui.levelReached(d) ? "Done!" : Ui.time(d.goalLevelMillis));
		runeGoal.setVisible(d.goalRunes > 0);
		if (d.goalRunes > 0)
		{
			runeGoal.set(Ui.rate(d.goalRunes) + " " + d.goalRuneName, d.runeGoalProgress,
				"blood".equals(d.goalRuneName) ? Ui.BLOOD : Ui.OTHER_RUNE,
				Ui.runeGoalReached(d) ? "Done!" : Ui.time(d.goalRunesMillis));
		}

		runes.update(d.rows);

		supplies.begin();
		if (d.essenceCharges >= 0)
		{
			supplies.row("Blood essence", Ui.essenceText(d), Ui.essenceLow(d) ? Ui.WARN : Color.WHITE);
		}
		for (int i = 0; i < d.pouchNames.size(); i++)
		{
			boolean repair = d.pouchRepair.get(i);
			supplies.row(d.pouchNames.get(i), repair ? "Repair! " + d.pouchUses.get(i) : d.pouchUses.get(i),
				repair ? Ui.WARN : Color.WHITE);
		}
		supplies.end();
		suppliesCaption.setVisible(d.essenceCharges >= 0 || !d.pouchNames.isEmpty());

		history.begin();
		history.row("Today", Ui.rate(d.todayRunes) + (d.todayMillis < 0 ? "" : " · " + PanelData.formatTime(d.todayMillis)), Color.WHITE);
		history.row("Best day", d.bestDate == null ? "-" : Ui.rate(d.bestRunes) + " · " + Ui.shortDate(d.bestDate), Color.WHITE);
		history.row("All time", Ui.rate(d.allRunes) + (d.allMillis < 0 ? "" : " · " + PanelData.formatTime(d.allMillis)), Color.WHITE);
		history.end();
	}

	/** A goal on one line: name, a small bar, the time left. */
	private static final class GoalLine extends JPanel
	{
		// sample texts give the labels their height
		private final JLabel name = Ui.label("Level 99", Ui.small(), Color.WHITE);
		private final Ui.Bar bar = new Ui.Bar(4, 4);
		private final JLabel time = Ui.label("99h 59m", Ui.small(), Ui.TIME);

		GoalLine()
		{
			super(new BorderLayout(8, 0));
			setAlignmentX(LEFT_ALIGNMENT);
			setBackground(Ui.CARD);
			setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));
			Ui.fixedWidth(name, 62);
			time.setHorizontalAlignment(SwingConstants.RIGHT);
			Ui.fixedWidth(time, 48);
			add(name, BorderLayout.WEST);
			add(bar, BorderLayout.CENTER);
			add(time, BorderLayout.EAST);
		}

		@Override
		public Dimension getMaximumSize()
		{
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}

		void set(String goal, double progress, Color color, String left)
		{
			name.setText(goal);
			bar.set(progress, color);
			time.setText(left);
		}
	}
}
