package com.runecraftcompanion;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * "Gauges": rings that fill up. Level goal, rune goal, the trip in progress (against your
 * average trip) and the blood essence, then pouch bars and one bar split per rune type.
 */
final class GaugesView implements PanelView
{
	private final PanelActions actions;
	private final JPanel root = Ui.column();

	private final Ui.Dot dot = new Ui.Dot();
	private final JLabel status = Ui.label("", Ui.small(), Color.WHITE);
	private final JLabel timer = Ui.label("", Ui.bold(), Ui.TIME);
	private final Ui.PauseButton pause;
	private final JLabel runeIcon = new JLabel();
	private int runeIconId = -1;
	private final JLabel bigNumber = Ui.label("-", Ui.big(2), Color.WHITE);
	private final JLabel bigUnit = Ui.label("", Ui.small(), Ui.MUTED);
	private final Ui.Stat xp = new Ui.Stat("xp / hr", null, false, false);
	private final Ui.Stat gp = new Ui.Stat("gp / hr", null, false, true);
	private final Ui.Stat bonus = new Ui.Stat("bonus", null, false, true);

	private final JPanel gaugeGrid = Ui.grid(0, 2, 6, 6);
	private final Gauge level = new Gauge();
	private final Gauge runeGoal = new Gauge();
	private final Gauge trip = new Gauge();
	private final Gauge essence = new Gauge();
	private final List<Gauge> shownGauges = new ArrayList<>();

	private final JPanel pouches = Ui.column();
	private final List<PouchLine> pouchLines = new ArrayList<>();
	private final StackedBar share = new StackedBar();
	private final RuneList runes;

	GaugesView(PanelActions actions)
	{
		this.actions = actions;
		pause = new Ui.PauseButton(actions, Ui.TEXT, Ui.CARD, Ui.LINE, true);
		runes = new RuneList(6, Ui.MUTED, r -> RuneList.smallRow(actions, r, null, 0));

		root.add(Ui.pair(Ui.label("Runecraft Companion", Ui.bold(), Ui.TITLE), pause));
		root.add(Ui.gap(4));
		root.add(Ui.pair(Ui.line(6, dot, status), timer));
		root.add(Ui.gap(6));

		Ui.Card hero = Ui.Card.stack(Ui.CARD, 10, 10);
		hero.add(Ui.line(8, runeIcon, bigNumber, bigUnit));
		hero.add(Ui.gap(8));
		JPanel stats = Ui.grid(1, 3, 4, 0);
		stats.add(xp);
		stats.add(gp);
		stats.add(bonus);
		hero.add(stats);
		root.add(hero);
		root.add(Ui.gap(6));

		root.add(gaugeGrid);
		root.add(pouches);
		root.add(Ui.gap(6));

		Ui.Card runesCard = Ui.Card.stack(Ui.CARD, 10, 10);
		runesCard.add(Ui.caption("Runes crafted"));
		runesCard.add(Ui.gap(8));
		share.setToolTipText("The share of each rune type");
		runesCard.add(share);
		runesCard.add(Ui.gap(8));
		runesCard.add(runes);
		root.add(runesCard);
		root.add(Ui.gap(6));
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

		updateGauges(d);
		updatePouches(d);
		share.set(d.rows);
		runes.update(d.rows);
	}

	private void updateGauges(PanelData d)
	{
		List<Gauge> gauges = new ArrayList<>();
		gauges.add(level);
		if (d.goalRunes > 0)
		{
			gauges.add(runeGoal);
		}
		gauges.add(trip);
		if (d.essenceCharges >= 0)
		{
			gauges.add(essence);
		}
		if (!gauges.equals(shownGauges))
		{
			shownGauges.clear();
			shownGauges.addAll(gauges);
			gaugeGrid.removeAll();
			for (Gauge g : gauges)
			{
				gaugeGrid.add(g);
			}
			gaugeGrid.revalidate();
			gaugeGrid.repaint();
		}

		boolean levelDone = Ui.levelReached(d);
		double levelFraction = levelDone ? 1 : d.levelProgress;
		level.set(levelFraction, Ui.TIME, levelDone ? "Done!" : Ui.time(d.goalLevelMillis), percent(levelFraction),
			"Level " + d.goalLevel, levelDone ? "reached" : Ui.xpLeft(d));
		if (d.goalRunes > 0)
		{
			boolean done = Ui.runeGoalReached(d);
			runeGoal.set(d.runeGoalProgress, "blood".equals(d.goalRuneName) ? new Color(210, 58, 58) : Ui.OTHER_RUNE,
				done ? "Done!" : Ui.time(d.goalRunesMillis), percent(d.runeGoalProgress),
				Ui.runeGoalText(d), done ? "reached" : Ui.count(d.runesLeft) + " left");
		}
		trip.set(Ui.tripProgress(d), Ui.TEXT, Ui.clock(d.currentTripMillis),
			d.avgTripMillis > 0 ? "of " + Ui.clock(d.avgTripMillis) : "",
			"This trip", d.fastestTripMillis > 0 ? "best " + Ui.clock(d.fastestTripMillis) : Ui.count(d.trips) + " trips");
		if (d.essenceCharges >= 0)
		{
			essence.set(Ui.essenceFraction(d), Ui.essenceLow(d) ? Ui.WARN : Ui.BONUS, Ui.essenceText(d),
				"of " + Ui.count(EssenceCharges.FULL), "Blood essence", "charges left");
		}
	}

	private static String percent(double fraction)
	{
		return Math.round(Math.max(0, Math.min(1, fraction)) * 100) + "%";
	}

	/** One bar per essence pouch: fills left before it needs a repair. */
	private void updatePouches(PanelData d)
	{
		int n = d.pouchNames.size();
		if (n != pouchLines.size())
		{
			pouchLines.clear();
			pouches.removeAll();
			for (int i = 0; i < n; i++)
			{
				PouchLine line = new PouchLine();
				pouchLines.add(line);
				pouches.add(Ui.gap(6));
				pouches.add(line);
			}
			pouches.revalidate();
			pouches.repaint();
		}
		for (int i = 0; i < n; i++)
		{
			boolean repair = d.pouchRepair.get(i);
			PouchLine line = pouchLines.get(i);
			line.name.setText(d.pouchNames.get(i));
			Ui.set(line.value, repair ? "Repair! " + d.pouchUses.get(i) : d.pouchUses.get(i), repair ? Ui.WARN : Ui.MUTED);
			line.bar.set(Ui.pouchFraction(d, i), repair ? Ui.WARN : Ui.BONUS);
		}
	}

	/** A ring with its name and a small text under it. */
	private static final class Gauge extends Ui.Card
	{
		private final Ui.Ring ring = new Ui.Ring(76);
		private final JLabel name = Ui.label(" ", Ui.regular(), Color.WHITE);
		private final JLabel sub = Ui.label(" ", Ui.small(), Ui.MUTED);

		Gauge()
		{
			super(Ui.CARD);
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			setBorder(BorderFactory.createEmptyBorder(10, 4, 10, 4));
			name.setAlignmentX(CENTER_ALIGNMENT);
			sub.setAlignmentX(CENTER_ALIGNMENT);
			add(ring);
			add(Box.createVerticalStrut(6));
			add(name);
			add(sub);
		}

		void set(double fraction, Color color, String number, String under, String title, String small)
		{
			ring.set(fraction, color, number, Color.WHITE, under);
			name.setText(title);
			sub.setText(small.isEmpty() ? " " : small);
		}
	}

	/** An essence pouch: name, fills left, and a bar. */
	private static final class PouchLine extends Ui.Card
	{
		private final JLabel name = Ui.label("", Ui.small(), Color.WHITE);
		private final JLabel value = Ui.label("", Ui.bold(), Ui.MUTED);
		private final Ui.Bar bar = new Ui.Bar(6, 6);

		PouchLine()
		{
			super(Ui.CARD);
			setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
			setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
			add(Ui.pair(name, value));
			add(Ui.gap(5));
			add(bar);
		}
	}

	/** One bar split in parts: the share of each rune type, in the rune's own colour. */
	private static final class StackedBar extends JComponent
	{
		private final List<int[]> parts = new ArrayList<>();

		StackedBar()
		{
			setPreferredSize(new Dimension(10, 10));
			setMinimumSize(new Dimension(10, 10));
			setMaximumSize(new Dimension(Integer.MAX_VALUE, 10));
			setAlignmentX(LEFT_ALIGNMENT);
		}

		void set(List<PanelData.Row> rows)
		{
			List<int[]> next = new ArrayList<>();
			for (PanelData.Row r : rows)
			{
				if (r.count > 0)
				{
					next.add(new int[]{r.itemId, r.count});
				}
			}
			boolean same = next.size() == parts.size();
			for (int i = 0; same && i < next.size(); i++)
			{
				same = next.get(i)[0] == parts.get(i)[0] && next.get(i)[1] == parts.get(i)[1];
			}
			if (!same)
			{
				parts.clear();
				parts.addAll(next);
				repaint();
			}
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			int w = getWidth();
			int h = getHeight();
			g2.clip(new RoundRectangle2D.Float(0, 0, w, h, 6, 6));
			g2.setColor(Ui.INSET);
			g2.fillRect(0, 0, w, h);
			long total = 0;
			for (int[] p : parts)
			{
				total += p[1];
			}
			int x = 0;
			long sum = 0;
			for (int[] p : parts)
			{
				sum += p[1];
				int end = (int) Math.round(w * (sum / (double) total));
				g2.setColor(Ui.runeTint(p[0]));
				// a 2 px gap between the parts
				g2.fillRect(x, 0, Math.max(1, end - x - (end < w ? 2 : 0)), h);
				x = end;
			}
			g2.dispose();
		}
	}
}
