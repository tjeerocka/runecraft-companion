package com.runecraftcompanion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.Skill;
import net.runelite.api.TileObject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.ObjectID;

/**
 * Blood - Zeah: the cycle (mine, venerate, chisel, bind, climb back) and the next thing to do.
 * It is worked out once per game tick; the overlays only read the result.
 */
final class ZeahGuide
{
	static final int RUNESTONE = ObjectID.ARCEUUS_RUNESTONE_BASE_MINE;                      // dense runestone you can chip
	static final int SHORTCUT = ObjectID.ARCHEUUS_RUNESTONE_SHORTCUT_GREY_SHORTCUT_NORTH;   // 69 Agility climb
	static final int SHORTCUT_AGILITY = 69;
	static final int DARK_ALTAR = ObjectID.ARCHEUS_ALTAR_DARK;
	static final int BLOOD_ALTAR = ObjectID.ARCHEUS_ALTAR_BLOOD;
	static final int CLIMB_ROCKS = ObjectID.ARCHEUUS_RUNESTONE_SHORTCUT_GREY_TOP;            // back to the runestones (73)
	static final int CLIMB_AGILITY = 73;
	static final int LOW_TO_STONE = ObjectID.ARCHEUUS_RUNESTONE_SHORTCUT_MIDGREY_TOP;        // 52: dark altar -> runestone
	static final int LOW_TO_ALTAR = ObjectID.ARCHEUUS_RUNESTONE_SHORTCUT_MIDGREY_BOTTOM;     // 52: runestone -> dark altar
	static final int LOW_AGILITY = 52;
	/** At the runestones: this close (the dark altar side of the 69 climb is only ~14 tiles away). */
	static final int AT_RUNESTONE = 8;
	static final int NEAR_DARK_ALTAR = 15;
	static final int NEAR_BLOOD_ALTAR = 12;

	/** Results of next(): not at Zeah, nothing to do, or chisel the dark blocks (no object). */
	static final int NOT_AT_ZEAH = -2;
	static final int NOTHING = -1;
	static final int CHISEL = 0;

	/** All Zeah objects the plugin follows. */
	static final int[] OBJECTS = {RUNESTONE, DARK_ALTAR, BLOOD_ALTAR, SHORTCUT, LOW_TO_ALTAR, CLIMB_ROCKS, LOW_TO_STONE};
	private static final int[] SHORTCUTS = {SHORTCUT, LOW_TO_ALTAR, CLIMB_ROCKS, LOW_TO_STONE};

	/** Where the Zeah objects are (for the line and arrow when they are too far away to be loaded). */
	static final Map<Integer, int[]> SPOTS = new HashMap<>();

	static
	{
		SPOTS.put(RUNESTONE, new int[]{1762, 3850, 0});    // between the two runestones
		SPOTS.put(SHORTCUT, new int[]{1761, 3873, 0});
		SPOTS.put(DARK_ALTAR, new int[]{1715, 3882, 0});
		SPOTS.put(BLOOD_ALTAR, new int[]{1715, 3828, 0});
		SPOTS.put(CLIMB_ROCKS, new int[]{1743, 3854, 0});
		SPOTS.put(LOW_TO_ALTAR, new int[]{1770, 3849, 0});
	}

	private final Client client;
	private final SceneTracker scene;
	private final PlayerItems items;

	private boolean fromBlood;                                   // on the way back from the blood altar
	private final Map<Integer, int[]> approach = new HashMap<>();   // shortcut -> {rock x, y, your dx, dy}
	private final Set<Integer> used = new HashSet<>();           // shortcuts you went over
	private boolean go;                // these dark blocks go to the blood altar (not chiselled first)
	private int lastDark = -1;
	private int lastFrags = -1;
	private boolean capped;            // the fragment stack is full (no more chiselling)
	private boolean bound;             // bound at the blood altar this visit
	private int chiselTick = -1;       // you used the chisel on a dark block (game tick)
	private int chiselDark;            // dark blocks at that moment

	// worked out once per tick
	private boolean active;
	private int next = NOT_AT_ZEAH;

	ZeahGuide(Client client, SceneTracker scene, PlayerItems items)
	{
		this.client = client;
		this.scene = scene;
		this.items = items;
	}

	/** Every tick: follow the cycle, then work out the next thing to do. */
	void onTick()
	{
		active = false;
		for (int id : OBJECTS)
		{
			if (!objects(id).isEmpty())
			{
				active = true;
				break;
			}
		}
		if (items.isKnown())
		{
			follow();
		}
		next = !items.isKnown() || !active ? NOT_AT_ZEAH : workOutNext();
	}

	/** You are at Zeah: one of its runestones, altars or shortcuts is in view. */
	boolean isActive()
	{
		return active;
	}

	/** The object to click now, CHISEL, NOTHING or NOT_AT_ZEAH. */
	int next()
	{
		return next;
	}

	/** Objects with this ID in view; the runestone: every one you can chip now. */
	List<TileObject> objects(int id)
	{
		return id == RUNESTONE ? scene.chippableRunestones() : scene.inView(id);
	}

	/** You used a chisel on a dark essence block. */
	void onChiselUsed()
	{
		chiselTick = client.getTickCount();
		chiselDark = items.count(RuneIds.DARK_ESSENCE_BLOCK);
	}

	/** A game message: the fragment stack is full (no more chiselling, mine more dense blocks first). */
	void onGameMessage(String plain)
	{
		String low = plain.toLowerCase();
		if (low.contains("fragment") && (low.contains("can't") || low.contains("cannot") || low.contains("no more")
			|| low.contains("any more") || low.contains("anymore") || low.contains("too many")))
		{
			capped = true;
		}
	}

	/** Zeah: the chisel and the dark block closest to it light up when you should chisel. */
	boolean isChiselItem(int itemId, int slot)
	{
		if (next != CHISEL)
		{
			return false;
		}
		return itemId == RuneIds.CHISEL || (itemId == RuneIds.DARK_ESSENCE_BLOCK && slot == items.blockNextToChisel());
	}

	/**
	 * While you chisel your first load, the way back (as if all were chiselled: fragments on you,
	 * nothing else), so the line can show it and you chisel while you walk. NOTHING when not needed.
	 */
	int wayBackWhileChiselling()
	{
		if (next != CHISEL || go || scene.near(BLOOD_ALTAR, NEAR_BLOOD_ALTAR))
		{
			return NOTHING;
		}
		boolean climbedBack = used.contains(SHORTCUT) || used.contains(LOW_TO_STONE);
		return step(0, 0, 1, false, false, false, false, scene.near(DARK_ALTAR, NEAR_DARK_ALTAR), false,
			atRunestones(), false, false, climbedBack, agility());
	}

	/** The spot of a Zeah object (also when it is too far away to be loaded), or null. */
	static WorldPoint spotOf(int id)
	{
		int[] s = SPOTS.get(id);
		return s == null ? null : new WorldPoint(s[0], s[1], s[2]);
	}

	/**
	 * Decide once, when you get your dark blocks, if they go to the blood altar; and see which
	 * shortcut you used (stood next to it, now away from it).
	 */
	private void follow()
	{
		int dense = items.count(RuneIds.DENSE_ESSENCE_BLOCK);
		int dark = items.count(RuneIds.DARK_ESSENCE_BLOCK);
		int frags = items.count(RuneIds.DARK_ESSENCE_FRAGMENTS);
		// (the fragments are one item: the game does not tell how many, so we go by what happens)
		if (dark > Math.max(0, lastDark))
		{
			// new dark blocks (venerated): with fragments on you they go to the blood altar
			go = frags > 0;
			clearShortcuts();   // from here on, the shortcuts you use are on the way back
		}
		boolean nearBlood = scene.near(BLOOD_ALTAR, NEAR_BLOOD_ALTAR);
		if (lastFrags > 0 && frags == 0)
		{
			capped = false;    // fragments used at the blood altar: room again
			if (nearBlood)
			{
				bound = true;  // bound: now chisel all blocks, then bind again
			}
		}
		if (!nearBlood || dense > 0)
		{
			bound = false;
		}
		lastFrags = frags;
		// chisel used but no block was chiselled: the fragment stack is full
		if (chiselTick >= 0 && client.getTickCount() - chiselTick >= 3)
		{
			if (dark >= chiselDark && dark > 0 && frags > 0)
			{
				capped = true;
			}
			chiselTick = -1;
		}
		if (dark == 0 && lastDark > 0)
		{
			clearShortcuts();   // all chiselled / bound: the shortcuts from now on are on the way back
		}
		if (dark == 0)
		{
			go = false;
		}
		lastDark = dark;
		if (nearBlood)
		{
			fromBlood = true;
		}
		if (dense > 0)
		{
			// mining: you made it back; the shortcuts are fresh for the next trip
			fromBlood = false;
			if (!items.isFull())
			{
				clearShortcuts();
			}
		}
		WorldPoint at = scene.myLocation();
		if (at != null)
		{
			for (int id : SHORTCUTS)
			{
				followShortcut(id, at);
			}
		}
	}

	/** {rock x, rock y, your dx, dy}: the side you came from; the other side (or far away) = used. */
	private void followShortcut(int id, WorldPoint at)
	{
		int[] side = approach.get(id);
		if (side == null)
		{
			// a climb has a rock with the same ID at both ends: we keep measuring from the one you started at
			TileObject o = scene.closest(objects(id));
			WorldPoint w = o == null ? null : o.getWorldLocation();
			if (w != null)
			{
				int dx = at.getX() - w.getX();
				int dy = at.getY() - w.getY();
				int d = Math.max(Math.abs(dx), Math.abs(dy));
				if (d <= 4 && d > 0)
				{
					approach.put(id, new int[]{w.getX(), w.getY(), dx, dy});
				}
			}
			return;
		}
		int dx = at.getX() - side[0];
		int dy = at.getY() - side[1];
		int d = Math.max(Math.abs(dx), Math.abs(dy));
		if (d >= 1)
		{
			// on the other side of that rock now (right after a short climb), or far away: used
			double cos = (side[2] * dx + side[3] * dy) / (Math.hypot(side[2], side[3]) * Math.hypot(dx, dy));
			if (cos < -0.3 || d > 7)
			{
				used.add(id);
			}
		}
	}

	private void clearShortcuts()
	{
		used.clear();
		approach.clear();
	}

	private int workOutNext()
	{
		int dense = items.count(RuneIds.DENSE_ESSENCE_BLOCK);
		int step = step(dense, items.count(RuneIds.DARK_ESSENCE_BLOCK), items.count(RuneIds.DARK_ESSENCE_FRAGMENTS),
			items.isFull(), go || capped, capped, bound, scene.near(DARK_ALTAR, NEAR_DARK_ALTAR),
			scene.near(BLOOD_ALTAR, NEAR_BLOOD_ALTAR), atRunestones(), fromBlood || bloodSide(),
			used.contains(SHORTCUT) || used.contains(LOW_TO_ALTAR),
			used.contains(CLIMB_ROCKS) || used.contains(LOW_TO_STONE) || used.contains(SHORTCUT), agility());
		// a shortcut you cannot see yet: show where you are going instead
		boolean toStone = dense == 0 && !items.isFull();
		boolean unseen = step > 0 && step != RUNESTONE && objects(step).isEmpty();
		if (unseen && step == SHORTCUT && toStone)
		{
			return RUNESTONE;
		}
		if (unseen && (step == SHORTCUT || step == LOW_TO_ALTAR))
		{
			return DARK_ALTAR;
		}
		if (unseen && (step == CLIMB_ROCKS || step == LOW_TO_STONE))
		{
			return RUNESTONE;
		}
		return step;
	}

	/** At the runestones: next to any of them (also a depleted one), by its nearest edge. */
	private boolean atRunestones()
	{
		int plane = scene.plane();
		for (GameObject o : scene.runestones())
		{
			if (o.getPlane() == plane && scene.distanceTo(o) <= AT_RUNESTONE)
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * Nothing in your inventory and closer to the blood altar than to the dark altar: you are on
	 * the way back from the blood altar (also right after a restart, when we did not see you there).
	 */
	private boolean bloodSide()
	{
		WorldPoint me = scene.myLocation();
		if (me == null || items.count(RuneIds.DENSE_ESSENCE_BLOCK) > 0 || items.count(RuneIds.DARK_ESSENCE_BLOCK) > 0
			|| items.count(RuneIds.DARK_ESSENCE_FRAGMENTS) > 0)
		{
			return false;
		}
		int[] blood = SPOTS.get(BLOOD_ALTAR);
		int[] dark = SPOTS.get(DARK_ALTAR);
		return Math.hypot(me.getX() - blood[0], me.getY() - blood[1]) < Math.hypot(me.getX() - dark[0], me.getY() - dark[1]);
	}

	private int agility()
	{
		// like the game checks shortcuts: with boosts
		return client.getBoostedSkillLevel(Skill.AGILITY);
	}

	/** The Zeah cycle: what to click next (object ID, CHISEL = chisel the dark blocks, NOTHING). */
	static int step(int dense, int dark, int frags, boolean full, boolean go, boolean capped, boolean bound,
		boolean nearDarkAltar, boolean nearBloodAltar, boolean nearRunestone, boolean fromBlood, boolean usedToAltar,
		boolean usedToStone, int agility)
	{
		if (dark > 0 && nearBloodAltar)
		{
			// bind first; after that chisel ALL blocks, and only then bind again
			return frags > 0 && !bound ? BLOOD_ALTAR : CHISEL;
		}
		if (dark > 0 && !(capped && dense > 0 && full))
		{
			if (capped && !full)
			{
				return RUNESTONE;                     // fragments full: fill up with dense blocks first
			}
			if (!capped || dense == 0)
			{
				return go ? BLOOD_ALTAR : CHISEL;      // to the altar, or chisel them all first
			}
		}
		if (nearBloodAltar && frags > 0)
		{
			return BLOOD_ALTAR;   // bind the last ones
		}
		if (dense > 0 && full)
		{
			// to the dark altar: the shortcut for your Agility (69 or 52), or walk
			if (nearDarkAltar || usedToAltar)
			{
				return DARK_ALTAR;
			}
			return agility >= SHORTCUT_AGILITY ? SHORTCUT : agility >= LOW_AGILITY ? LOW_TO_ALTAR : DARK_ALTAR;
		}
		if (full)
		{
			return NOTHING;
		}
		if (dense == 0 && !usedToStone && !nearRunestone)
		{
			if (nearBloodAltar || fromBlood)
			{
				// back from the blood altar: the 73 climb, or walk
				return agility >= CLIMB_AGILITY ? CLIMB_ROCKS : RUNESTONE;
			}
			if (frags == 0)
			{
				return RUNESTONE;   // empty inventory (just started): mine
			}
			// back from the dark altar (first trip, after chiselling): 69 climb, 52 shortcut, or walk
			return agility >= SHORTCUT_AGILITY ? SHORTCUT : agility >= LOW_AGILITY ? LOW_TO_STONE : RUNESTONE;
		}
		return RUNESTONE;
	}

	/** Route debug: the Zeah state. */
	List<String> debugLines()
	{
		if (!items.isKnown())
		{
			return Collections.emptyList();
		}
		List<String> out = new ArrayList<>();
		out.add("Zeah: next " + (next == CHISEL ? "chisel (slot " + (items.blockNextToChisel() + 1) + ")"
			: next < 0 ? "nothing" : scene.objectName(next) + " " + next));
		out.add("dense " + items.count(RuneIds.DENSE_ESSENCE_BLOCK) + "  dark " + items.count(RuneIds.DARK_ESSENCE_BLOCK)
			+ "  frags " + items.count(RuneIds.DARK_ESSENCE_FRAGMENTS) + "  full " + items.isFull() + "  go " + go);
		out.add("fragments full " + capped + "  bound here " + bound);
		out.add("near: runestone " + atRunestones() + "  dark altar " + scene.near(DARK_ALTAR, NEAR_DARK_ALTAR)
			+ "  blood altar " + scene.near(BLOOD_ALTAR, NEAR_BLOOD_ALTAR));
		List<TileObject> chippable = scene.chippableRunestones();
		for (GameObject rs : scene.runestones())
		{
			WorldPoint w = rs.getWorldLocation();
			out.add("runestone " + rs.getId() + " (" + (w == null ? "?" : w.getX() + ", " + w.getY()) + ") "
				+ (chippable.contains(rs) ? "can chip" : "depleted") + ", " + scene.distanceTo(rs) + " tiles");
		}
		out.add("from blood altar " + fromBlood + "  used " + used + "  runestones " + scene.runestones().size()
			+ "  agility " + agility());
		return out;
	}
}
