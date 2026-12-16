package com.runecraftcompanion;

import java.awt.Color;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * "Big numbers": only what you look at while running, very big: runes per hour,
 * the trip timer and the time to your goals. Warnings show only when needed.
 */
final class BigNumbersView implements PanelView
{
	private static final Color WARN_FILL = new Color(51, 41, 28);
	private static final Color WARN_EDGE = new Color(122, 84, 24);

	private final PanelActions actions;
	private final JPanel root = Ui.column();

	private final Ui.Dot dot = new Ui.Dot();
	private final JLabel status = Ui.label("", Ui.small(), Color.WHITE);
	private final JLabel timer = Ui.label("", Ui.bold(), Ui.TIME);
	private final Ui.PauseButton pause;
	private final JLabel mainNumber = Ui.label("-", Ui.big(3), Color.WHITE);
	private final JLabel runeIcon = new JLabel();
	private int runeIconId = -1;
	private final JLabel mainCaption = Ui.caption("");
	private final JLabel tripNumber = Ui.label("-", Ui.big(3), Ui.TIME);
	private final JLabel tripCaption = Ui.caption("");
	private final Ui.Bar tripBar = new Ui.Bar(4, 4);
	private final JLabel levelNumber = Ui.label("-", Ui.big(2), Color.WHITE);
	private final JLabel levelCaption = Ui.caption("");
	private final JPanel runeGoal = Ui.column();
	private final JLabel runeGoalNumber = Ui.label("-", Ui.big(2), Color.WHITE);
	private final JLabel runeGoalCaption = Ui.caption("");
	private final Ui.Stat xp = new Ui.Stat("xp / hr", null, false, false);
	private final Ui.Stat gp = new Ui.Stat("gp / hr", null, false, false);
	private final Ui.Stat bonus = new Ui.Stat("bonus", null, false, false);
	private final JPanel warnings = Ui.column();
	private final List<String> shownWarnings = new ArrayList<>();

	BigNumbersView(PanelActions actions)
	{
		this.actions = actions;
		pause = new Ui.PauseButton(actions, Ui.TEXT, Ui.CARD, Ui.LINE, true);

		root.add(Ui.pair(Ui.label("Runecraft Companion", Ui.bold(), Ui.TITLE), pause));
		root.add(Ui.gap(4));
		root.add(Ui.pair(Ui.line(6, dot, status), timer));

		root.add(Ui.gap(12));
		root.add(mainNumber);
		root.add(Ui.gap(4));
		root.add(Ui.line(6, runeIcon, mainCaption));
		root.add(Ui.rule(Ui.LINE, 12, 12));

		root.add(tripNumber);
		root.add(Ui.gap(4));
		root.add(tripCaption);
		root.add(Ui.gap(6));
		tripBar.setToolTipText("This trip against your average trip");
		root.add(tripBar);
		root.add(Ui.rule(Ui.LINE, 12, 12));

		root.add(levelNumber);
		root.add(Ui.gap(2));
		root.add(levelCaption);
		runeGoal.add(Ui.gap(10));
		runeGoal.add(runeGoalNumber);
		runeGoal.add(Ui.gap(2));
		runeGoal.add(runeGoalCaption);
		root.add(runeGoal);
		root.add(Ui.rule(Ui.LINE, 12, 10));

		JPanel stats = Ui.grid(1, 3, 4, 0);
		stats.add(xp);
		stats.add(gp);
		stats.add(bonus);
		root.add(stats);
		root.add(warnings);
		root.add(Ui.gap(12));
		root.add(Ui.buttonRow(Ui.withResetMenu(Ui.button("Reset ▾"), actions),
			Ui.withClearGoal(Ui.button("Clear goal"), actions)));
	}

	@Override
	public JComponent component()
	{
		return root;
	}

	@Override
	public void update(PanelData d)
	{
		dot.setColor(Ui.statusColor(d));
		Ui.set(status, Ui.statusText(d), d.paused ? Ui.WARN : Color.WHITE);
		Ui.set(timer, Ui.clock(d.activeMillis), d.paused ? Ui.WARN : Ui.TIME);
		pause.setPaused(d.paused);

		mainNumber.setText(d.mainName == null ? "-" : Ui.rate(d.mainPerHour));
		mainCaption.setText((Ui.mainWhat(d) + " / hr").toUpperCase(Locale.ROOT));
		if (d.mainRuneId != runeIconId)
		{
			runeIconId = d.mainRuneId;
			runeIcon.setIcon(null);
			if (runeIconId > 0)
			{
				actions.icon(runeIcon, runeIconId, 18, 16);
			}
			runeIcon.setVisible(runeIconId > 0);
		}

		tripNumber.setText(Ui.clock(d.currentTripMillis));
		tripCaption.setText(("This trip" + (d.avgTripMillis > 0 ? " · avg " + Ui.clock(d.avgTripMillis) : ""))
			.toUpperCase(Locale.ROOT));
		tripBar.set(Ui.tripProgress(d), Ui.TIME);

		Ui.set(levelNumber, Ui.levelTime(d), Ui.levelReached(d) ? Ui.BONUS : Color.WHITE);
		levelCaption.setText(("To level " + d.goalLevel).toUpperCase(Locale.ROOT));
		runeGoal.setVisible(d.goalRunes > 0);
		if (d.goalRunes > 0)
		{
			Ui.set(runeGoalNumber, Ui.runeGoalTime(d), Ui.runeGoalReached(d) ? Ui.BONUS : Color.WHITE);
			runeGoalCaption.setText(("To " + Ui.runeGoalText(d)).toUpperCase(Locale.ROOT));
		}

		xp.set(Ui.rate(d.xpPerHour), Color.WHITE);
		gp.set(GpFormat.shortGp(d.gpPerHour), Ui.GOLD);
		bonus.set(GpFormat.multiplier(d.bonusPercent), Ui.BONUS);

		updateWarnings(d);
	}

	/** Only what needs you now: a pouch to repair, a blood essence that runs out. */
	private void updateWarnings(PanelData d)
	{
		List<String> lines = new ArrayList<>();
		for (int i = 0; i < d.pouchNames.size(); i++)
		{
			if (d.pouchRepair.get(i))
			{
				lines.add(d.pouchNames.get(i) + ": repair! (" + d.pouchUses.get(i) + ")");
			}
		}
		if (Ui.essenceLow(d))
		{
			lines.add("Blood essence: " + Ui.essenceText(d) + " left");
		}
		if (lines.equals(shownWarnings))
		{
			return;   // the same warnings: nothing to build again
		}
		shownWarnings.clear();
		shownWarnings.addAll(lines);
		warnings.removeAll();
		for (String l : lines)
		{
			warnings.add(Ui.gap(8));
			JLabel w = Ui.label(l, Ui.regular(), Ui.WARN);
			w.setOpaque(true);
			w.setBackground(WARN_FILL);
			w.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createLineBorder(WARN_EDGE),
				BorderFactory.createEmptyBorder(4, 7, 4, 7)));
			w.setMaximumSize(new Dimension(Integer.MAX_VALUE, w.getPreferredSize().height));
			warnings.add(w);
		}
		warnings.revalidate();
		warnings.repaint();
	}
}
