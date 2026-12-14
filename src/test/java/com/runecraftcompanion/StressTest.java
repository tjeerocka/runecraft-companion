package com.runecraftcompanion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.util.Filepath;
import org.junit.Test;

/**
 * Stress tests: long sessions, random events, every input range, and the save file under load.
 * They look for crashes, numbers that go wrong over time, and slow spots.
 */
public class StressTest
{
	private static final int[] ITEMS = {RuneIds.PURE_ESSENCE, RuneIds.DAEYALT_ESSENCE, RuneIds.RUNE_ESSENCE,
		RuneIds.GUARDIAN_ESSENCE, RuneIds.DENSE_ESSENCE_BLOCK, RuneIds.DARK_ESSENCE_BLOCK, RuneIds.DARK_ESSENCE_FRAGMENTS,
		RuneIds.BLOOD_RUNE, RuneIds.SOUL_RUNE, ItemID.AIRRUNE, ItemID.LAVARUNE, ItemID.NATURERUNE, ItemID.WRATHRUNE,
		RuneIds.BLOOD_ESSENCE, RuneIds.BLOOD_ESSENCE_ACTIVE, ItemID.SCAR_EXTRACT_SCARRED, ItemID.SCAR_EXTRACT_WARPED};

	@Test(timeout = 20_000)
	public void fiftyThousandCraftsStayConsistent()
	{
		CraftCounterTest.Game g = new CraftCounterTest.Game();
		g.gear.raiments = 4;
		g.gear.lantern = BonusCalculator.Lantern.BLISTERWOOD;
		int crafted = 0;
		long start = System.nanoTime();
		for (int i = 0; i < 50_000; i++)
		{
			g.inventory(RuneIds.PURE_ESSENCE, 26).tick();
			int runes = 47 + (i % 7);
			g.inventory(RuneIds.BLOOD_RUNE, runes);
			g.xp(273);
			g.tick();
			crafted += runes;
			g.inventory().tick();   // deposited
			g.now += 30_000;        // ~1 minute per trip
		}
		long ms = (System.nanoTime() - start) / 1_000_000;
		RuneSession s = g.counter.getSession();
		assertEquals(crafted, s.getRunes(RuneIds.BLOOD_RUNE));
		assertEquals(crafted, g.counter.getTotals().getRunes(RuneIds.BLOOD_RUNE));
		assertEquals(50_000, s.getCrafts());
		assertEquals(50_000L * 273, s.getXpGained());
		// the history keeps about a year, and its runes add up to what was crafted in that time
		assertTrue(g.counter.getHistory().dayCount(0) <= DayLog.MAX_DAYS + 1);
		assertTrue(g.counter.getHistory().total().getRunes() <= crafted);
		assertTrue(g.counter.getTotals().getBonusRunes() > 0);
		assertTrue("50k crafts took " + ms + " ms", ms < 15_000);
	}

	@Test(timeout = 30_000)
	public void randomEventsNeverBreakTheNumbers()
	{
		Random r = new Random(42);
		Gson gson = new Gson();
		for (int run = 0; run < 40; run++)
		{
			CraftCounterTest.Game g = new CraftCounterTest.Game();
			for (int step = 0; step < 2_000; step++)
			{
				switch (r.nextInt(12))
				{
					case 0:
					case 1:
					case 2:
						g.inventory(randomInventory(r));
						break;
					case 3:
						g.atAltar = r.nextInt(5) > 0;
						g.xp(r.nextInt(3000));
						break;
					case 4:
						g.bankOpen = r.nextBoolean();
						break;
					case 5:
						g.gear.raiments = r.nextInt(5);
						g.gear.lantern = BonusCalculator.Lantern.values()[r.nextInt(BonusCalculator.Lantern.values().length)];
						g.gear.bloodEssenceActive = r.nextBoolean();
						g.gear.eliteDiary = r.nextBoolean();
						g.gear.atOurania = r.nextInt(10) == 0;
						break;
					case 6:
						g.region = r.nextInt(3) == 0 ? 6715 : 12875 + r.nextInt(3);
						break;
					case 7:
						if (r.nextInt(50) == 0)
						{
							g.counter.togglePause(g.now);
						}
						else if (r.nextInt(80) == 0)
						{
							resetSomething(g.counter, r);
						}
						break;
					case 8:
						if (r.nextInt(30) == 0)
						{
							g.counter.onLogout();
							g.known = false;
						}
						break;
					case 9:
						g.counter.onGameMessage("Your blood essence has " + r.nextInt(1200) + " charges remaining.");
						break;
					default:
						g.waitFor(r.nextInt(4) * 600L + (r.nextInt(20) == 0 ? 3_600_000L : 0));
						break;
				}
				checkSane(g.counter);
			}
			// whatever happened, it saves and loads back to the same counts
			CompanionStorage.Data d = new CompanionStorage.Data();
			g.counter.saveTo(d, g.now);
			CraftCounter back = new CraftCounterTest.Game().counter;
			back.load(gson.fromJson(gson.toJson(d), CompanionStorage.Data.class), false, g.now);
			assertEquals(g.counter.getTotals().getRunes(), back.getTotals().getRunes());
			assertEquals(g.counter.getSession().getTotalRunes(), back.getSession().getTotalRunes());
			assertEquals(g.counter.getHistory().total().getRunes(), back.getHistory().total().getRunes());
			assertEquals(g.counter.getPlaces().total().getTrips(), back.getPlaces().total().getTrips());
		}
	}

	private static void resetSomething(CraftCounter c, Random r)
	{
		switch (r.nextInt(6))
		{
			case 0:
				c.resetRates();
				break;
			case 1:
				c.resetRuneCount();
				break;
			case 2:
				c.resetBonusRunes();
				break;
			case 3:
				c.resetTrips();
				break;
			case 4:
				c.clearGoalProgress();
				break;
			default:
				c.resetAll();
				break;
		}
	}

	private static int[] randomInventory(Random r)
	{
		List<Integer> out = new ArrayList<>();
		int kinds = r.nextInt(4);
		for (int i = 0; i < kinds; i++)
		{
			out.add(ITEMS[r.nextInt(ITEMS.length)]);
			out.add(1 + r.nextInt(r.nextBoolean() ? 28 : 3000));
		}
		return out.stream().mapToInt(Integer::intValue).toArray();
	}

	/** Numbers that can never be true, whatever the player does. */
	private static void checkSane(CraftCounter c)
	{
		RuneSession s = c.getSession();
		int sum = 0;
		for (int v : s.getRunesCrafted().values())
		{
			assertTrue(v > 0);
			sum += v;
		}
		assertEquals(sum, s.getTotalRunes());
		assertTrue(s.getXpGained() >= 0);
		assertTrue(s.getCrafts() >= 0);
		assertTrue(s.getEssenceRunes() >= 0);
		assertTrue(s.getExtractCoins() >= 0);
		assertTrue(s.elapsedMillis(Long.MAX_VALUE / 4, 300_000) >= 0);
		for (int v : c.getTotals().getRunes().values())
		{
			assertTrue(v > 0);
		}
		assertTrue(c.getTotals().getBonusRunes() >= 0);
		int left = c.getEssence().remaining();
		assertTrue(left >= -1 && left <= 1_200);
		TripLocations.Stats all = c.getPlaces().total();
		assertTrue(all.getTrips() >= 0 && all.getAvgRunes() >= 0);
		assertTrue(all.getFastestMillis() == -1 || all.getFastestMillis() >= TripLocations.MIN_TRIP_MILLIS);
		DayLog.Day total = c.getHistory().total();
		int typed = 0;
		for (int v : total.getTypes().values())
		{
			typed += v;
		}
		assertEquals(total.getRunes(), typed);
	}

	@Test
	public void pouchMathForEveryWearAndLevel()
	{
		for (PouchTracker.Pouch p : PouchTracker.Pouch.values())
		{
			for (int wear = 0; wear <= 2_000; wear++)
			{
				for (int level = 1; level <= 99; level++)
				{
					int cap = PouchTracker.capacity(p, wear, level);
					assertTrue(cap >= 0 && cap <= p.maxFill);
					assertTrue(PouchTracker.fillsLeft(p, wear, level) >= 0);
				}
			}
			// a new pouch holds the full amount at 99, a fully decayed one holds nothing
			assertEquals(p.maxFill, PouchTracker.capacity(p, 0, 99));
			assertEquals(0, PouchTracker.capacity(p, 5_000, 99));
			assertTrue(PouchTracker.fullFills(p, 99) > PouchTracker.WARN_FILLS_LEFT);
		}
	}

	@Test(timeout = 20_000)
	public void theLineToTheNextStepNeverFails()
	{
		Random r = new Random(7);
		long start = System.nanoTime();
		for (int i = 0; i < 20_000; i++)
		{
			int[][] path = CompanionPaths.PATHS.get(r.nextInt(CompanionPaths.PATHS.size()));
			int[] a = path[r.nextInt(path.length)];
			int[] b = CompanionPaths.PATHS.get(r.nextInt(CompanionPaths.PATHS.size()))[0];
			int x = a[0] + r.nextInt(11) - 5;
			int y = a[1] + r.nextInt(11) - 5;
			List<int[]> pts = CompanionPaths.line(x, y, 0, b[0], b[1], b[2]);
			assertFalse(pts.isEmpty());
			int[] end = pts.get(pts.size() - 1);
			assertTrue(end[0] == b[0] && end[1] == b[1]);
			for (int[] p : pts.subList(0, pts.size() - 1))
			{
				// every corner on the way is near you (a path goes past you), never somewhere else
				assertTrue(Math.abs(p[0] - x) < 200 && Math.abs(p[1] - y) < 200);
			}
		}
		long ms = (System.nanoTime() - start) / 1_000_000;
		// the overlay works this out only when you move; still, 20k lines must be quick
		assertTrue("20k lines took " + ms + " ms", ms < 5_000);
	}

	@Test
	public void zeahStepsAreAlwaysValidAndRespectAgility()
	{
		Set<Integer> valid = new HashSet<>(Arrays.asList(ZeahGuide.RUNESTONE, ZeahGuide.SHORTCUT, ZeahGuide.DARK_ALTAR,
			ZeahGuide.BLOOD_ALTAR, ZeahGuide.CLIMB_ROCKS, ZeahGuide.LOW_TO_STONE, ZeahGuide.LOW_TO_ALTAR,
			ZeahGuide.CHISEL, ZeahGuide.NOTHING));
		int[] counts = {0, 1, 26, 108};
		int checked = 0;
		for (int dense : counts)
		{
			for (int dark : counts)
			{
				for (int frags : counts)
				{
					for (int flags = 0; flags < (1 << 10); flags++)
					{
						for (int agility : new int[]{1, 51, 52, 68, 69, 72, 73, 99})
						{
							boolean[] f = new boolean[10];
							for (int b = 0; b < 10; b++)
							{
								f[b] = (flags & (1 << b)) != 0;
							}
							int step = ZeahGuide.step(dense, dark, frags, f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8], f[9], agility);
							assertTrue(valid.contains(step));
							// never a shortcut you cannot use
							assertFalse(agility < ZeahGuide.SHORTCUT_AGILITY && step == ZeahGuide.SHORTCUT);
							assertFalse(agility < ZeahGuide.CLIMB_AGILITY && step == ZeahGuide.CLIMB_ROCKS);
							assertFalse(agility < ZeahGuide.LOW_AGILITY && (step == ZeahGuide.LOW_TO_ALTAR || step == ZeahGuide.LOW_TO_STONE));
							checked++;
						}
					}
				}
			}
		}
		assertEquals(4 * 4 * 4 * 1024 * 8, checked);
	}

	@Test
	public void randomWalksOnTheMoryRoute()
	{
		Random r = new Random(3);
		for (int agility : new int[]{50, 80, 99})
		{
			AltarRoute route = AltarRoute.of(AltarRoute.MORY_BLOOD_REGION, agility);
			Set<Integer> passed = new HashSet<>();
			int x = 3447;
			int y = 9821;
			for (int i = 0; i < 20_000; i++)
			{
				int nx = x + r.nextInt(7) - 3;
				int ny = y + r.nextInt(7) - 3;
				int moved = Math.max(Math.abs(nx - x), Math.abs(ny - y));
				int step = route.passedNow(passed, x, y, 0, nx, ny, 0, moved);
				assertTrue(step >= -1 && step < route.steps.size());
				for (int k = 0; k <= step; k++)
				{
					passed.add(k);
				}
				x = Math.max(3400, Math.min(3600, nx));
				y = Math.max(9740, Math.min(9880, ny));
			}
		}
	}

	@Test
	public void numbersFormatAtTheExtremes()
	{
		for (long v : new long[]{0, 1, -1, 999, 1_000, 9_999, 10_000, 999_999, 1_000_000, Integer.MAX_VALUE,
			Long.MAX_VALUE, Long.MIN_VALUE, -Long.MAX_VALUE, -2_500_000})
		{
			String gp = GpFormat.shortGp(v);
			String rate = GpFormat.shortRate(v);
			assertFalse(gp.isEmpty() || rate.isEmpty());
			assertEquals(v < 0, gp.startsWith("-"));
			assertFalse(gp.startsWith("--") || rate.startsWith("--"));
		}
		assertEquals(Integer.MAX_VALUE, RuneSession.perHour(Long.MAX_VALUE / 8, 1));
		assertEquals(0, RuneSession.perHour(5, 0));
		assertTrue(RuneSession.perHourLong(1_000_000, 600) > Integer.MAX_VALUE);
		assertEquals("x1.00", GpFormat.multiplier(0));
		assertEquals("-", PanelData.formatDate(null));
		assertEquals("0m 00s", PanelData.formatTime(-5));
	}

	@Test
	public void aYearOfHistoryIsASmallQuickFile()
	{
		DayLog log = new DayLog();
		java.time.LocalDate day = java.time.LocalDate.of(2025, 1, 1);
		for (int i = 0; i < 700; i++)
		{
			String d = day.plusDays(i).toString();
			for (int id : RuneIds.RUNES.keySet())
			{
				log.addRunes(d, id, 1 + i);
			}
			log.activity(d, i * 86_400_000L, 300_000);
			log.activity(d, i * 86_400_000L + 60_000, 300_000);
		}
		assertTrue(log.dayCount(0) <= DayLog.MAX_DAYS);
		CompanionStorage.Data d = new CompanionStorage.Data();
		d.history = log.save();
		Gson gson = new Gson();
		long start = System.nanoTime();
		String json = gson.toJson(d);
		DayLog back = new DayLog();
		back.load(gson.fromJson(json, CompanionStorage.Data.class).history);
		long ms = (System.nanoTime() - start) / 1_000_000;
		assertEquals(log.total().getRunes(), back.total().getRunes());
		assertTrue("save file " + json.length() + " chars", json.length() < 400_000);
		assertTrue("save and load took " + ms + " ms", ms < 2_000);
	}

	@Test(timeout = 60_000)
	public void savingWhileReadingNeverGivesAHalfFile() throws Exception
	{
		Path dir = Files.createTempDirectory("rc-companion-stress");
		CompanionStorage st = new CompanionStorage(Filepath.Unchecked.getRooted(dir));
		Map<String, Boolean> written = new HashMap<>();
		List<String> texts = new ArrayList<>();
		for (int i = 0; i < 50; i++)
		{
			StringBuilder sb = new StringBuilder("{\"n\":" + i + ",\"pad\":\"");
			for (int k = 0; k < 2_000 + i * 50; k++)
			{
				sb.append((char) ('a' + (k + i) % 26));
			}
			texts.add(sb.append("\"}").toString());
			written.put(texts.get(i), true);
		}
		st.write(1L, texts.get(0));
		// like the plugin: one writer (RuneLite's background thread), and readers at the same time
		ExecutorService pool = Executors.newFixedThreadPool(4);
		AtomicInteger bad = new AtomicInteger();
		List<Future<?>> jobs = new ArrayList<>();
		jobs.add(pool.submit(() ->
		{
			for (int i = 0; i < 400; i++)
			{
				st.write(1L, texts.get(i % texts.size()));
			}
			return null;
		}));
		for (int rd = 0; rd < 3; rd++)
		{
			jobs.add(pool.submit(() ->
			{
				for (int i = 0; i < 600; i++)
				{
					try
					{
						String got = st.read(1L);
						if (got != null && !written.containsKey(got))
						{
							bad.incrementAndGet();
						}
					}
					catch (java.io.IOException e)
					{
						// the file is being replaced right now (Windows): try again
					}
				}
			}));
		}
		for (Future<?> f : jobs)
		{
			f.get(50, TimeUnit.SECONDS);
		}
		pool.shutdownNow();
		assertEquals("half-written files seen", 0, bad.get());
		assertTrue(written.containsKey(st.read(1L)));
	}

	@Test(timeout = 20_000)
	public void tripTrackerSurvivesRandomOrder()
	{
		Random r = new Random(11);
		TripTracker t = new TripTracker();
		long now = 0;
		int lastTrips = 0;
		for (int i = 0; i < 200_000; i++)
		{
			now += r.nextInt(5_000);
			switch (r.nextInt(7))
			{
				case 0:
					t.onCraft(r.nextInt(300));
					break;
				case 1:
					t.onEssenceEmpty(now);
					break;
				case 2:
					t.leaveAltar(now);
					break;
				case 3:
					t.pause(now);
					break;
				case 4:
					t.resume(now);
					break;
				case 5:
					if (r.nextInt(100) == 0)
					{
						TripTracker c = new TripTracker();
						c.load(t.save(now), now + r.nextInt(1_000_000));
						t = c;
					}
					break;
				default:
					t.tick(now);
					break;
			}
			assertTrue(t.getTrips() >= lastTrips || t.getTrips() == 0);
			lastTrips = t.getTrips();
			assertTrue(t.getCurrentRunes() >= 0);
			assertTrue(t.getAvgRunes() >= 0);
			assertTrue(t.getFastestMillis() == -1 || t.getFastestMillis() > 0);
			assertTrue(t.getCurrentMillis(now) >= -1);
		}
	}
}
