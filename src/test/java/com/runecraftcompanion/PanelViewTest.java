package com.runecraftcompanion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import org.junit.Test;

/** The side panel layouts: every layout shows every kind of numbers, and the choices are kept. */
public class PanelViewTest
{
	@Test
	public void layoutNamesStayTheSameForTheSettings()
	{
		// the settings save these names: renaming one would lose your choice
		List<String> names = new ArrayList<>();
		for (PanelLayout l : PanelLayout.values())
		{
			names.add(l.name());
		}
		assertEquals(Arrays.asList("OVERVIEW", "TABS", "COMPACT", "BIG_NUMBERS", "GAUGES", "GAME", "CLASSIC"), names);
		// no setting yet: Overview
		assertTrue(PanelView.create(null, new FakeActions()) instanceof OverviewView);
	}

	@Test
	public void clockTime()
	{
		assertEquals("1:02:03", PanelData.formatClock(3_723_000));
		assertEquals("0:48", PanelData.formatClock(48_000));
		assertEquals("0:00", PanelData.formatClock(-5));
		assertEquals("-", Ui.clock(-1));
		assertEquals("28 Nov", Ui.shortDate("2026-11-28"));
		assertEquals("-", Ui.shortDate(null));
	}

	@Test
	public void everyLayoutShowsEveryKindOfNumbers() throws Exception
	{
		onSwing(() ->
		{
			for (PanelLayout layout : PanelLayout.values())
			{
				PanelView view = PanelView.create(layout, new FakeActions());
				// first use, numbers, paused, ZMI, goals reached, then numbers again (the parts are reused)
				for (PanelData d : Arrays.asList(new PanelData(), full(), paused(), zmi(), goalsReached(), full()))
				{
					view.update(d);
					layOut(view.component(), 209);
				}
				String text = texts(view.component());
				assertTrue(layout + " shows the main number: " + text, text.contains("2,450"));
				assertTrue(layout + " shows the pouch to repair: " + text, text.toLowerCase().contains("repair! "));
				assertTrue(layout + " has a reset button", text.contains("Reset"));
			}
		});
	}

	@Test
	public void pausedShowsInEveryLayout() throws Exception
	{
		onSwing(() ->
		{
			for (PanelLayout layout : PanelLayout.values())
			{
				PanelView view = PanelView.create(layout, new FakeActions());
				view.update(paused());
				assertTrue(layout + " says paused", texts(view.component()).contains("Paused"));
				view.update(full());
				assertFalse(layout + " no longer says paused", texts(view.component()).contains("Paused"));
			}
		});
	}

	@Test
	public void emptyLinesHaveNoHeight() throws Exception
	{
		onSwing(() ->
		{
			// a grid without lines counted its gap as minus height, and cut off the part under it
			Ui.Rows rows = Ui.Rows.plain(6);
			assertEquals(0, rows.getPreferredSize().height);
			rows.begin();
			rows.row("Trips", "24", Color.WHITE);
			rows.end();
			assertTrue(rows.getPreferredSize().height > 0);
			rows.begin();
			rows.end();
			assertEquals(0, rows.getPreferredSize().height);
		});
	}

	@Test
	public void tripDropdownKeepsYourChoice() throws Exception
	{
		onSwing(() ->
		{
			FakeActions actions = new FakeActions();
			TripChoice choice = new TripChoice(actions, true);
			choice.update(full());
			assertEquals(4, choice.getItemCount());
			assertEquals("This location (Blood - Mory)", choice.getItemAt(0));

			choice.setSelectedIndex(3);
			assertEquals("ZMI (Ourania)", actions.tripFilter());
			choice.update(full());
			assertEquals(3, choice.getSelectedIndex());

			// the trips were reset: that place is gone, back to where you craft now
			PanelData reset = full();
			reset.tripPlaces.remove("ZMI (Ourania)");
			choice.update(reset);
			assertEquals("", actions.tripFilter());
			assertEquals(0, choice.getSelectedIndex());
		});
	}

	@Test
	public void tabsRememberTheOpenTab() throws Exception
	{
		onSwing(() ->
		{
			FakeActions actions = new FakeActions();
			PanelView first = PanelView.create(PanelLayout.TABS, actions);
			first.update(full());
			assertFalse(texts(first.component()).contains("Clear goal"));   // Session first

			actions.setChoice("tab", "Goals");
			PanelView again = PanelView.create(PanelLayout.TABS, actions);
			again.update(full());
			assertTrue(texts(again.component()).contains("Clear goal"));
		});
	}

	// ---------- helpers ----------

	private static void onSwing(Runnable r) throws Exception
	{
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() ->
		{
			try
			{
				r.run();
			}
			catch (Throwable t)
			{
				failed[0] = t;
			}
		});
		if (failed[0] instanceof Error)
		{
			throw (Error) failed[0];
		}
		if (failed[0] != null)
		{
			throw new AssertionError(failed[0]);
		}
	}

	/** Lay out like the side panel does, at this width. */
	private static void layOut(Component c, int width)
	{
		c.setSize(width, Math.max(1, c.getPreferredSize().height));
		layOutTree(c);
	}

	private static void layOutTree(Component c)
	{
		c.doLayout();
		if (c instanceof Container)
		{
			for (Component child : ((Container) c).getComponents())
			{
				layOutTree(child);
			}
		}
	}

	/** All texts you can see: labels and buttons. */
	private static String texts(Component c)
	{
		StringBuilder sb = new StringBuilder();
		collect(c, sb);
		return sb.toString();
	}

	private static void collect(Component c, StringBuilder sb)
	{
		if (!c.isVisible())
		{
			return;
		}
		if (c instanceof JLabel)
		{
			sb.append(((JLabel) c).getText()).append(" | ");
		}
		else if (c instanceof AbstractButton)
		{
			sb.append(((AbstractButton) c).getText()).append(" | ");
		}
		if (c instanceof Container)
		{
			for (Component child : ((Container) c).getComponents())
			{
				collect(child, sb);
			}
		}
	}

	private static PanelData full()
	{
		PanelData d = new PanelData();
		d.crafting = true;
		d.activeMillis = 3_723_000;
		d.mainRuneId = RuneIds.BLOOD_RUNE;
		d.mainName = "Blood";
		d.mainPerHour = 2450;
		d.mainCount = 12_300;
		d.mainToday = 1240;
		d.levelProgress = 0.69;
		d.runeGoalProgress = 0.62;
		d.xpPerHour = 37_400;
		d.gpPerHour = 980_000;
		d.allRunesPerHour = 2610;
		d.crafts = 72;
		d.bonusPercent = 60;
		d.bonusRunes = 950;
		d.hasCosts = true;
		d.profitPerHour = 912_000;
		d.essenceCharges = 64;
		d.essenceEstimate = true;
		d.trips = 24;
		d.avgTripRunes = 105;
		d.avgTripMillis = 151_000;
		d.fastestTripMillis = 124_000;
		d.lastTripMillis = 139_000;
		d.currentTripMillis = 48_000;
		d.currentTripRunes = 52;
		d.tripPlaces.add("Blood - Mory");
		d.tripPlaces.add("ZMI (Ourania)");
		d.currentPlace = "Blood - Mory";
		d.tripPlace = "Blood - Mory";
		d.showBlocks = true;
		d.blocksImbued = 400;
		d.pouchNames.add("Colossal pouch");
		d.pouchUses.add("3/12");
		d.pouchRepair.add(true);
		d.pouchLeft.add(3);
		d.pouchFull.add(12);
		d.goalLevel = 95;
		d.currentLevel = 94;
		d.xpLeft = 254_000;
		d.goalLevelMillis = 24_420_000;
		d.goalRunes = 20_000;
		d.goalRuneName = "blood";
		d.runesLeft = 7700;
		d.goalRunesMillis = 11_280_000;
		d.todayRunes = 3940;
		d.todayMillis = 6_060_000;
		d.bestDate = "2026-11-28";
		d.bestRunes = 18_220;
		d.bestMillis = 22_320_000;
		d.allRunes = 412_000;
		d.allMillis = 354_000_000;
		d.days = 41;
		d.historyTypes.add(new PanelData.TypeRow(RuneIds.BLOOD_RUNE, "Blood", 288_000, 3940));
		d.historyTypes.add(new PanelData.TypeRow(RuneIds.SOUL_RUNE, "Soul", 61_000, 0));
		d.historyTypes.add(new PanelData.TypeRow(DayLog.OTHER, "Other (older)", 5000, 0));
		d.rows.add(new PanelData.Row(RuneIds.BLOOD_RUNE, "Blood", 2530, 2450));
		d.rows.add(new PanelData.Row(RuneIds.SOUL_RUNE, "Soul", 160, 150));
		return d;
	}

	private static PanelData paused()
	{
		PanelData d = full();
		d.paused = true;
		d.crafting = false;
		return d;
	}

	/** At ZMI all runes count together: no rune icon on top. */
	private static PanelData zmi()
	{
		PanelData d = full();
		d.mainRuneId = 0;
		d.mainName = "All runes";
		d.pouchNames.clear();
		d.pouchUses.clear();
		d.pouchRepair.clear();
		d.pouchLeft.clear();
		d.pouchFull.clear();
		d.essenceCharges = -1;
		d.rows.add(new PanelData.Row(561, "Nature", 300, 280));
		return d;
	}

	private static PanelData goalsReached()
	{
		PanelData d = full();
		d.currentLevel = 95;
		d.xpLeft = 0;
		d.runesLeft = 0;
		d.runeGoalProgress = 1;
		d.goalRunes = 0;
		return d;
	}

	/** Remembers what the panel asks; does nothing else. */
	private static final class FakeActions implements PanelActions
	{
		private String trip = "";
		private int history;
		private final Map<String, String> choices = new HashMap<>();

		@Override
		public void togglePause()
		{
		}

		@Override
		public void resetRates()
		{
		}

		@Override
		public void resetRuneCount()
		{
		}

		@Override
		public void resetBonusRunes()
		{
		}

		@Override
		public void resetTrips()
		{
		}

		@Override
		public void resetAll()
		{
		}

		@Override
		public void clearGoal()
		{
		}

		@Override
		public String tripFilter()
		{
			return trip;
		}

		@Override
		public void setTripFilter(String key)
		{
			trip = key;
		}

		@Override
		public int historyFilter()
		{
			return history;
		}

		@Override
		public void setHistoryFilter(int itemId)
		{
			history = itemId;
		}

		@Override
		public boolean isOpen(String key, boolean byDefault)
		{
			return byDefault;
		}

		@Override
		public void setOpen(String key, boolean open)
		{
		}

		@Override
		public String choice(String key)
		{
			return choices.get(key);
		}

		@Override
		public void setChoice(String key, String value)
		{
			choices.put(key, value);
		}

		@Override
		public void icon(JLabel label, int itemId, int width, int height)
		{
		}
	}
}
