package com.runecraftcompanion;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.ObjectComposition;
import net.runelite.api.Player;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.gameval.NpcID;
import net.runelite.api.gameval.ObjectID;

/**
 * The objects and NPCs around you that the plugin cares about, kept up to date by the spawn and
 * despawn events (the scene is never scanned): route objects, fairy rings, banks, altars and the
 * Zeah runestones. What an object is gets worked out once per object ID and map load.
 */
final class SceneTracker
{
	/** The Ourania altar (ZMI). */
	static final int OURANIA_ALTAR = ObjectID.RC_ZMI_DUNGEON_CRACKED_CENTER_ALTAR;
	/** Shrine of Ralos (sunfire runes); its option is "Bask", so it is added by ID. */
	static final int RALOS_SHRINE = ObjectID.RALOS_SHRINE;
	/** Within this many tiles of an altar, Runecraft XP is from runecrafting (not a lamp). */
	static final int ALTAR_RANGE = 10;

	static final int FAIRY_RING = 1;
	static final int BANK = 2;
	static final int ALTAR = 4;
	static final int RUNESTONE = 8;

	private final Client client;
	private final Set<Integer> wanted;
	private final Map<Integer, List<TileObject>> byId = new HashMap<>();
	private final Map<Integer, Integer> kinds = new HashMap<>();
	private final Set<GameObject> fairyRings = new HashSet<>();
	private final Set<GameObject> banks = new HashSet<>();
	private final Set<GameObject> altars = new HashSet<>();
	private final Set<GameObject> runestones = new HashSet<>();
	private final Set<NPC> bankNpcs = new HashSet<>();
	private NPC greatGuardian;

	/** @param wanted object IDs to keep by ID (route steps, altars, Zeah objects) */
	SceneTracker(Client client, Set<Integer> wanted)
	{
		this.client = client;
		this.wanted = wanted;
	}

	/** A new map area is loading: its objects spawn again. */
	void clear()
	{
		byId.clear();
		kinds.clear();
		fairyRings.clear();
		banks.clear();
		altars.clear();
		runestones.clear();
		bankNpcs.clear();
		greatGuardian = null;
	}

	// ---------- events ----------

	void onGameObjectSpawned(GameObject o)
	{
		onObjectSpawned(o);
		int kind = kindOf(o.getId());
		if ((kind & FAIRY_RING) != 0)
		{
			fairyRings.add(o);
		}
		if ((kind & BANK) != 0)
		{
			banks.add(o);
		}
		if ((kind & ALTAR) != 0)
		{
			altars.add(o);
		}
		if ((kind & RUNESTONE) != 0)
		{
			runestones.add(o);
		}
	}

	void onGameObjectDespawned(GameObject o)
	{
		onObjectDespawned(o);
		fairyRings.remove(o);
		banks.remove(o);
		altars.remove(o);
		runestones.remove(o);
	}

	/** Any object (caves and doors are wall or decoration objects): kept when the plugin needs its ID. */
	void onObjectSpawned(TileObject o)
	{
		if (wanted.contains(o.getId()))
		{
			List<TileObject> same = byId.computeIfAbsent(o.getId(), k -> new ArrayList<>());
			if (!same.contains(o))
			{
				same.add(o);
			}
		}
	}

	void onObjectDespawned(TileObject o)
	{
		List<TileObject> list = byId.get(o.getId());
		if (list != null)
		{
			list.remove(o);
		}
	}

	void onNpcSpawned(NPC npc)
	{
		NPCComposition c = npc.getComposition();
		if (c != null && hasOption(c.getActions(), "bank"))
		{
			bankNpcs.add(npc);
		}
		if (npc.getId() == NpcID.GOTR_GREAT_GUARDIAN)
		{
			greatGuardian = npc;
		}
	}

	void onNpcDespawned(NPC npc)
	{
		bankNpcs.remove(npc);
		if (npc == greatGuardian)
		{
			greatGuardian = null;
		}
	}

	// ---------- what is where ----------

	/** Objects with this ID on your floor. */
	List<TileObject> inView(int id)
	{
		List<TileObject> list = byId.get(id);
		if (list == null || list.isEmpty())
		{
			return Collections.emptyList();
		}
		int plane = plane();
		List<TileObject> out = new ArrayList<>(list.size());
		for (TileObject o : list)
		{
			if (o.getPlane() == plane)
			{
				out.add(o);
			}
		}
		return out;
	}

	/** Every kept object with this ID, on any floor (for Route debug). */
	List<TileObject> all(int id)
	{
		return byId.getOrDefault(id, Collections.emptyList());
	}

	/** The Zeah runestones you can chip now (they switch between "can chip" and depleted). */
	List<TileObject> chippableRunestones()
	{
		List<TileObject> out = new ArrayList<>();
		int plane = plane();
		for (GameObject o : runestones)
		{
			if (o.getPlane() == plane && hasOption(actions(o.getId()), "chip"))
			{
				out.add(o);
			}
		}
		return out;
	}

	Collection<GameObject> runestones()
	{
		return runestones;
	}

	Collection<GameObject> fairyRings()
	{
		return fairyRings;
	}

	/** Bank chests, booths and bankers on your floor. */
	List<Object> bankTargets()
	{
		List<Object> out = new ArrayList<>();
		int plane = plane();
		for (GameObject o : banks)
		{
			if (o.getPlane() == plane)
			{
				out.add(o);
			}
		}
		for (NPC n : bankNpcs)
		{
			WorldPoint w = n.getWorldLocation();
			if (w != null && w.getPlane() == plane)
			{
				out.add(n);
			}
		}
		return out;
	}

	/** The object closest to you, or null. */
	TileObject closest(List<TileObject> list)
	{
		TileObject best = null;
		int bestD = Integer.MAX_VALUE;
		for (TileObject o : list)
		{
			int d = distanceTo(o);
			if (best == null || d < bestD)
			{
				bestD = d;
				best = o;
			}
		}
		return best;
	}

	/** You stand within 'range' tiles of an object with this ID. */
	boolean near(int id, int range)
	{
		WorldPoint me = myLocation();
		if (me == null)
		{
			return false;
		}
		for (TileObject o : inView(id))
		{
			WorldPoint w = o.getWorldLocation();
			if (w != null && Math.abs(w.getX() - me.getX()) <= range && Math.abs(w.getY() - me.getY()) <= range)
			{
				return true;
			}
		}
		return false;
	}

	/** Within 'range' tiles of any altar (Craft-rune, Bind or Venerate, or the Shrine of Ralos). */
	boolean nearAltar(int range)
	{
		int plane = plane();
		for (GameObject a : altars)
		{
			if (a.getPlane() == plane && distanceTo(a) <= range)
			{
				return true;
			}
		}
		return false;
	}

	/** Next to the Ourania altar (ZMI). */
	boolean atOurania()
	{
		int plane = plane();
		for (GameObject a : altars)
		{
			if (a.getId() == OURANIA_ALTAR && a.getPlane() == plane && distanceTo(a) <= ALTAR_RANGE)
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * Runecraft XP here is runecrafting: next to an altar, or inside Guardians of the Rift (the
	 * Great Guardian is in view: guardian stones, cells and the end-of-game reward give XP there).
	 */
	boolean atRunecraftSpot()
	{
		return nearAltar(ALTAR_RANGE) || greatGuardian != null;
	}

	/** Tiles from you to the nearest edge of this object (big rocks: not to one point of it). */
	int distanceTo(TileObject o)
	{
		WorldPoint me = myLocation();
		if (me == null)
		{
			return Integer.MAX_VALUE - 1;
		}
		int minX;
		int minY;
		int maxX;
		int maxY;
		WorldView wv = o.getWorldView();
		if (o instanceof GameObject && wv != null)
		{
			GameObject g = (GameObject) o;
			WorldPoint a = WorldPoint.fromScene(wv, g.getSceneMinLocation().getX(), g.getSceneMinLocation().getY(), g.getPlane());
			WorldPoint b = WorldPoint.fromScene(wv, g.getSceneMaxLocation().getX(), g.getSceneMaxLocation().getY(), g.getPlane());
			minX = Math.min(a.getX(), b.getX());
			maxX = Math.max(a.getX(), b.getX());
			minY = Math.min(a.getY(), b.getY());
			maxY = Math.max(a.getY(), b.getY());
		}
		else
		{
			WorldPoint w = o.getWorldLocation();
			if (w == null)
			{
				return Integer.MAX_VALUE - 1;
			}
			minX = maxX = w.getX();
			minY = maxY = w.getY();
		}
		int dx = me.getX() < minX ? minX - me.getX() : me.getX() > maxX ? me.getX() - maxX : 0;
		int dy = me.getY() < minY ? minY - me.getY() : me.getY() > maxY ? me.getY() - maxY : 0;
		return Math.max(dx, dy);
	}

	/** Your tile, or null. */
	WorldPoint myLocation()
	{
		Player p = client.getLocalPlayer();
		return p == null ? null : p.getWorldLocation();
	}

	/** The floor you are on. */
	int plane()
	{
		WorldView wv = client.getTopLevelWorldView();
		return wv == null ? 0 : wv.getPlane();
	}

	/** Name of an object (its current form for objects that change), or "?". */
	String objectName(int id)
	{
		ObjectComposition def = definition(id);
		return def == null || def.getName() == null ? "?" : def.getName();
	}

	// ---------- what an object is ----------

	private int kindOf(int id)
	{
		Integer k = kinds.get(id);
		if (k == null)
		{
			k = classify(id);
			kinds.put(id, k);
		}
		return k;
	}

	private int classify(int id)
	{
		ObjectComposition base = client.getObjectDefinition(id);
		if (base == null)
		{
			return 0;
		}
		ObjectComposition def = current(base);
		return kind(id, def.getName(), def.getActions()) | (isRunestone(id, base) ? RUNESTONE : 0);
	}

	/** What an object is, by its name and right-click options (no game calls: tested on its own). */
	static int kind(int id, String objectName, String[] actions)
	{
		String name = objectName == null ? "" : objectName.toLowerCase();
		int kind = 0;
		if (name.startsWith("fairy ring"))
		{
			kind |= FAIRY_RING;
		}
		// bank booths and bankers have "Bank"; most bank chests have "Use" (the wiki)
		if (hasOption(actions, "bank") || (name.contains("bank chest") && hasOption(actions, "use")))
		{
			kind |= BANK;
		}
		// altars: Craft-rune; the Arceuus blood and soul altars: Bind; the Dark Altar: Venerate
		if (hasOption(actions, "craft-rune") || hasOption(actions, "bind") || hasOption(actions, "venerate")
			|| id == RALOS_SHRINE)
		{
			kind |= ALTAR;
		}
		return kind;
	}

	/** The Zeah dense runestones: their IDs, or any form they can switch to named "Dense runestone". */
	private boolean isRunestone(int id, ObjectComposition base)
	{
		if (id == ZeahGuide.RUNESTONE || id == ObjectID.ARCEUUS_RUNESTONE_BASE_1 || id == ObjectID.ARCEUUS_RUNESTONE_BASE_2
			|| "Dense runestone".equalsIgnoreCase(base.getName()))
		{
			return true;
		}
		if (base.getImpostorIds() != null)
		{
			for (int alt : base.getImpostorIds())
			{
				ObjectComposition d = alt < 0 ? null : client.getObjectDefinition(alt);
				if (d != null && "Dense runestone".equalsIgnoreCase(d.getName()))
				{
					return true;
				}
			}
		}
		return false;
	}

	private ObjectComposition definition(int id)
	{
		ObjectComposition def = client.getObjectDefinition(id);
		return def == null ? null : current(def);
	}

	private String[] actions(int id)
	{
		ObjectComposition def = definition(id);
		return def == null ? null : def.getActions();
	}

	/** Objects that change form (by your progress or their state) show their current form. */
	private static ObjectComposition current(ObjectComposition def)
	{
		if (def.getImpostorIds() != null)
		{
			ObjectComposition now = def.getImpostor();
			if (now != null)
			{
				return now;
			}
		}
		return def;
	}

	static boolean hasOption(String[] actions, String option)
	{
		if (actions != null)
		{
			for (String a : actions)
			{
				if (a != null && a.equalsIgnoreCase(option))
				{
					return true;
				}
			}
		}
		return false;
	}
}
