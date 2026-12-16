package com.runecraftcompanion;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.MenuAction;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.TileObject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.ItemManager;
import net.runelite.client.util.Text;

/**
 * The way to the altar and back: which teleport to use, the next thing to click on your route
 * (fairy ring, caves, altar, the Zeah cycle), the bank and the essence to take, the line and the
 * game's yellow arrow. Everything is worked out once per game tick; the overlays only read it.
 */
final class RouteGuide
{
	enum Teleport
	{
		BANK,
		ALTAR
	}

	/** Done at the altar: within this many tiles of it, the bank teleport lights up. */
	private static final int AT_ALTAR = 8;
	/** You teleported: moved more than this many tiles in one tick. */
	private static final int TELEPORT_TILES = 10;

	private final Client client;
	private final RunecraftCompanionConfig config;
	private final ItemManager itemManager;
	private final SceneTracker scene;
	private final PlayerItems items;
	private final Pouches pouches;
	private final ZeahGuide zeah;
	private final CraftCounter counter;
	// item names looked up once (teleport items are matched by name)
	private final Map<Integer, String> itemNames = new HashMap<>();

	// the teleport to use now, and what happened to the teleports this trip
	private Teleport teleportNow;
	private boolean bankTeleportPending;   // done at the altar: the bank teleport stays lit until you use it
	private boolean altarTeleportUsed;     // used: no more highlight until you are full again
	private boolean fairyRingUsed;         // used this trip: no more fairy ring outline until the next trip
	private boolean fairyRingClicked;      // clicked: counts as used once you teleport from it
	private int[] fairyRingAt;             // the ring you clicked {x, y, plane}
	private final Set<Integer> stepsPassed = new HashSet<>();   // route steps passed this trip
	private int lastX = -1;
	private int lastY = -1;
	private int lastPlane = -1;

	// the next thing to click (null = nothing, or you use it now), and our hint arrow
	private WorldPoint nextTarget;
	private WorldPoint usingAt;            // the object you use now (line and arrow off)
	private WorldPoint lastClickedObject;  // the object you clicked last (its tile)
	private WorldPoint ourHintArrow;       // the hint arrow we set (we only clear our own)

	// worked out once per tick
	private boolean helpersOn;
	private int regionId = -1;
	private boolean pouchesFull = true;
	private AltarRoute route = AltarRoute.NONE;
	private int nextStep = -1;             // the route step highlighted now (-1 = none)
	private List<TileObject> targets = Collections.emptyList();
	private List<Object> banks = Collections.emptyList();

	// route debug: what happened to your last click, and how far you moved last tick
	private String debugLast = "-";
	private int debugMoved;

	RouteGuide(Client client, RunecraftCompanionConfig config, ItemManager itemManager, SceneTracker scene,
		PlayerItems items, Pouches pouches, ZeahGuide zeah, CraftCounter counter)
	{
		this.client = client;
		this.config = config;
		this.itemManager = itemManager;
		this.scene = scene;
		this.items = items;
		this.pouches = pouches;
		this.zeah = zeah;
		this.counter = counter;
	}

	/** Every tick (after the Zeah guide): teleports, route steps, what to highlight and the arrow. */
	void onTick(boolean helpers)
	{
		helpersOn = helpers;
		WorldPoint me = scene.myLocation();
		regionId = me == null ? -1 : me.getRegionID();
		// your Agility level now (with boosts, like the game checks shortcuts) picks the route
		route = AltarRoute.of(counter.getCraftRegion(), client.getBoostedSkillLevel(Skill.AGILITY));
		updateTeleport();
		targets = workOutTargets();
		banks = workOutBanks();
		updateNextTarget();
	}

	// ---------- teleports ----------

	/**
	 * Which teleport to highlight: the bank one at the altar once your essence and pouches are
	 * empty, the altar one away from the altar once your essence and pouches are full.
	 */
	private void updateTeleport()
	{
		Teleport next = null;
		if (items.isKnown())
		{
			int essence = items.essence();
			int craftRegion = counter.getCraftRegion();
			pouchesFull = pouches.allFull();
			if (essence == 0)
			{
				// used up: next time you are full, show the teleport and the route again
				altarTeleportUsed = false;
				fairyRingUsed = false;
				fairyRingClicked = false;
				stepsPassed.clear();
			}
			else if (regionId != craftRegion)
			{
				bankTeleportPending = false;   // essence again, away from the altar: you got to the bank
			}
			// Blood - Zeah: no bank and no altar teleport, you walk the whole cycle
			if (config.highlightTeleports() && !zeah.isActive() && helpersOn)
			{
				// bank: only where you crafted last (known after one craft, also saved for restarts)
				if (craftRegion != -1 && regionId == craftRegion && essence == 0 && pouches.allEmpty()
					&& scene.nearAltar(AT_ALTAR))
				{
					next = Teleport.BANK;
					bankTeleportPending = true;
				}
				else if (bankTeleportPending)
				{
					next = Teleport.BANK;   // left the altar another way (a misclicked teleport): lit until you use it
				}
				else if (regionId != craftRegion && essence > 0 && pouchesFull && !altarTeleportUsed)
				{
					next = Teleport.ALTAR;
				}
			}
		}
		// you teleported (moved more than 10 tiles in one tick)
		int fromX = lastX;
		int fromY = lastY;
		int fromPlane = lastPlane;
		int moved = moved();             // every tick, so it always compares with the last tick
		debugMoved = moved;
		boolean teleported = moved > TELEPORT_TILES;
		// past a step of the route (by where you stand; no clicks needed): it and every step before it are done
		if (items.essence() > 0)
		{
			int i = route.passedNow(stepsPassed, fromX, fromY, fromPlane, lastX, lastY, lastPlane, moved);
			if (i >= 0)
			{
				for (int k = 0; k <= i; k++)
				{
					stepsPassed.add(k);
				}
				int[] st = route.steps.get(i);
				debugLast = "step " + (i + 1) + " PASSED (" + scene.objectName(st[0]) + " " + st[0] + ", moved " + moved + ")";
			}
		}
		if (teleported && fairyRingClicked)
		{
			// only when the jump started at the ring you clicked (not another teleport later)
			if (fairyRingAt != null && fromPlane == fairyRingAt[2]
				&& Math.abs(fromX - fairyRingAt[0]) <= 3 && Math.abs(fromY - fairyRingAt[1]) <= 3)
			{
				fairyRingUsed = true;
				debugLast = "Fairy ring -> USED (moved " + moved + " tiles)";
			}
			else
			{
				debugLast = "Fairy ring -> not used (you teleported from somewhere else)";
			}
			fairyRingClicked = false;
		}
		// a teleport is done only when you land where that item takes you (a misclicked other
		// teleport lands somewhere else: its highlight stays)
		if (teleported && teleportNow == Teleport.BANK && landedAt(config.bankTeleport()))
		{
			bankTeleportPending = false;
		}
		if (teleported && teleportNow == Teleport.ALTAR && landedAt(config.altarTeleport()))
		{
			altarTeleportUsed = true;
			next = null;
		}
		teleportNow = next;
	}

	/** How far you moved since the last tick (tiles); 99 for another floor. */
	private int moved()
	{
		WorldPoint w = scene.myLocation();
		if (w == null)
		{
			return 0;
		}
		int d = lastX == -1 ? 0 : w.getPlane() != lastPlane ? 99
			: Math.max(Math.abs(w.getX() - lastX), Math.abs(w.getY() - lastY));
		lastX = w.getX();
		lastY = w.getY();
		lastPlane = w.getPlane();
		return d;
	}

	/** You stand where this teleport item lands (or its landing is not known). */
	private boolean landedAt(TeleportItem item)
	{
		WorldPoint w = scene.myLocation();
		return item != null && item != TeleportItem.NONE && w != null && item.landedAt(w.getX(), w.getY(), w.getPlane());
	}

	/** Colour of the box around this item (inventory / worn), or null. */
	Color itemHighlight(int itemId, int slot)
	{
		if (counter.isEssenceUsedUp() && itemId == RuneIds.BLOOD_ESSENCE)
		{
			return PouchOverlay.REPAIR;   // the new blood essence to activate (orange, like a warning)
		}
		if (!helpersOn)
		{
			return null;
		}
		if (config.highlightRoute() && zeah.isChiselItem(itemId, slot))
		{
			return RouteOverlay.ROUTE;
		}
		Teleport t = teleportNow;
		TeleportItem wanted = t == null ? null : t == Teleport.BANK ? config.bankTeleport() : config.altarTeleport();
		if (wanted == null || wanted == TeleportItem.NONE)
		{
			return null;
		}
		String name = itemNames.computeIfAbsent(itemId, id -> itemManager.getItemComposition(id).getName());
		return wanted.matches(name) ? RouteOverlay.ROUTE : null;
	}

	/** The teleport spell to light up in the spellbook now (house, Varrock, ...), or 0. */
	int teleportSpell()
	{
		Teleport t = teleportNow;
		if (!helpersOn || t == null)
		{
			return 0;
		}
		TeleportItem wanted = t == Teleport.BANK ? config.bankTeleport() : config.altarTeleport();
		return wanted == null ? 0 : wanted.spell();
	}

	// ---------- what to highlight ----------

	/**
	 * What to highlight in the world: on the way (essence on you, away from the altar) the fairy
	 * ring and the next step of your route you have not passed yet; at the altar, the altar;
	 * at Zeah the next object of the cycle.
	 */
	private List<TileObject> workOutTargets()
	{
		nextStep = -1;
		List<TileObject> out = new ArrayList<>();
		if (!helpersOn || !config.highlightRoute())
		{
			return out;
		}
		int z = zeah.next();
		if (z != ZeahGuide.NOT_AT_ZEAH)
		{
			if (z > 0)
			{
				// only one (two runestones: the one you use, else the one next to you)
				List<TileObject> all = zeah.objects(z);
				TileObject o = clickedOne(all);
				if (o == null)
				{
					o = scene.closest(all);
				}
				if (o != null)
				{
					out.add(o);
				}
			}
			return out;
		}
		if (items.essence() == 0)
		{
			return out;
		}
		boolean atAltar = counter.getCraftRegion() != -1 && regionId == counter.getCraftRegion();
		// the fairy ring on your route (any ring you see, they can have different IDs), until you used it
		if (!atAltar && route.fairyRing && !fairyRingUsed)
		{
			int plane = scene.plane();
			for (GameObject o : scene.fairyRings())
			{
				if (o.getPlane() == plane)
				{
					out.add(o);
				}
			}
		}
		out.addAll(scene.inView(route.altar));
		// only the NEXT step you have not passed yet this trip (the first one you can see), and
		// only that exact object: the cave on the other side, with the same name, is not your way
		for (int i = 0; i < route.steps.size(); i++)
		{
			int[] st = route.steps.get(i);
			if (stepsPassed.contains(i) || st[0] == route.altar)
			{
				continue;   // the altar has its own outline
			}
			boolean found = false;
			for (TileObject o : scene.inView(st[0]))
			{
				WorldPoint w = o.getWorldLocation();
				if (w != null && AltarRoute.same(st, new int[]{st[0], w.getX(), w.getY(), w.getPlane()}))
				{
					out.add(o);
					found = true;
				}
			}
			if (found)
			{
				nextStep = i;
				break;
			}
		}
		// one outline per spot (two outlines on top of each other look twice as strong)
		Map<String, TileObject> one = new LinkedHashMap<>();
		for (TileObject o : out)
		{
			if (!route.hidden.contains(o.getId()))
			{
				one.putIfAbsent(o.getId() + ":" + o.getWorldLocation(), o);
			}
		}
		return new ArrayList<>(one.values());
	}

	/** Away from the altar until your inventory and pouches are full: the banks around you. */
	private List<Object> workOutBanks()
	{
		if (!helpersOn || !config.highlightRoute() || !items.isKnown() || counter.getCraftRegion() == -1
			|| regionId == counter.getCraftRegion() || (items.isFull() && pouchesFull && items.essence() > 0)
			|| isBankOpen())
		{
			return Collections.emptyList();
		}
		return scene.bankTargets();
	}

	/** The world objects to outline now. */
	List<TileObject> targets()
	{
		return targets;
	}

	/** The bank chests, booths and bankers to outline now (GameObject or NPC). */
	List<Object> banks()
	{
		return banks;
	}

	/** The next thing to click, for the line (null = nothing). */
	WorldPoint nextTarget()
	{
		return nextTarget;
	}

	/** At the altar with no essence left in your inventory: a pouch that still has essence, to empty next. */
	boolean pouchToEmpty(int itemId)
	{
		if (!helpersOn || !config.highlightRoute() || !items.isKnown() || items.essence() > 0
			|| counter.getCraftRegion() == -1 || regionId != counter.getCraftRegion())
		{
			return false;
		}
		return pouches.amount(itemId) > 0;
	}

	/** In the bank with essence in your inventory: a pouch that is not full yet, to fill next. */
	boolean pouchToFill(int itemId)
	{
		if (!helpersOn || !config.highlightRoute() || !isBankOpen())
		{
			return false;
		}
		int essence = 0;
		for (int ess : RuneIds.BANK_ESSENCE)
		{
			essence += items.count(ess);
		}
		int amount = pouches.amount(itemId);
		return essence > 0 && amount >= 0 && amount < pouches.capacity(itemId);
	}

	/** Bank: the essence to take (the one you used last), until your inventory and pouches are full. */
	boolean isBankEssence(int itemId)
	{
		return helpersOn && config.highlightRoute() && itemId == counter.getLastEssence() && !(items.isFull() && pouchesFull);
	}

	/** The bank (or a deposit box) is open. */
	boolean isBankOpen()
	{
		return visible(InterfaceID.Bankmain.UNIVERSE) || visible(InterfaceID.BankDepositbox.UNIVERSE);
	}

	private boolean visible(int component)
	{
		Widget w = client.getWidget(component);
		return w != null && !w.isHidden();
	}

	// ---------- the next target: line and hint arrow ----------

	private void updateNextTarget()
	{
		if (!helpersOn)
		{
			nextTarget = null;
			clearOurHintArrow();
			return;
		}
		TileObject o = scene.closest(targets);
		WorldPoint t = o == null ? null : o.getWorldLocation();
		int back = config.highlightRoute() ? zeah.wayBackWhileChiselling() : ZeahGuide.NOTHING;
		if (back > 0)
		{
			// chiselling your first load: the chisel and block are lit, and the line shows the way
			// back to the runestone, so you can chisel while you walk
			o = scene.closest(zeah.objects(back));
			t = o != null ? o.getWorldLocation() : ZeahGuide.spotOf(back);
			if (o == null && t != null)
			{
				showTarget(t);
				return;
			}
		}
		if (o == null && config.highlightRoute())
		{
			// Zeah: the next object is too far away to be loaded (the blood altar from the dark
			// altar): point the line and arrow at where it is
			int z = zeah.next();
			WorldPoint spot = z > 0 ? ZeahGuide.spotOf(z) : null;
			if (spot != null)
			{
				usingAt = null;
				showTarget(spot);
				return;
			}
		}
		// you use it now: no line and no arrow, only its outline (while you walk there they stay)
		if (t != null && !t.equals(usingAt))
		{
			usingAt = null;   // a new next step: show the way again
		}
		if (t != null && (t.equals(usingAt) || usingNow(o, t)))
		{
			usingAt = t;   // stays hidden while you use it (no flicker while you mine)
			t = null;
		}
		showTarget(t);
	}

	private void showTarget(WorldPoint t)
	{
		nextTarget = t;
		if (t != null && config.routeHintArrow())
		{
			setOurHintArrow(t);
		}
		else
		{
			clearOurHintArrow();
		}
	}

	/**
	 * You use this object now: you stand next to it and either clicked it last (also a fast click
	 * made before it was the next step) or your character is busy (chipping, climbing, crafting).
	 */
	private boolean usingNow(TileObject o, WorldPoint t)
	{
		if (scene.distanceTo(o) > 2)
		{
			return false;
		}
		boolean clicked = lastClickedObject != null && t.getPlane() == lastClickedObject.getPlane()
			&& Math.abs(t.getX() - lastClickedObject.getX()) <= 3 && Math.abs(t.getY() - lastClickedObject.getY()) <= 3;
		Player me = client.getLocalPlayer();
		boolean busy = me != null && me.getAnimation() != -1;
		return clicked || busy;
	}

	/** The one of these you clicked last and stand next to (you are using it: it stays lit), or null. */
	private TileObject clickedOne(List<TileObject> list)
	{
		if (lastClickedObject == null)
		{
			return null;
		}
		for (TileObject o : list)
		{
			WorldPoint w = o.getWorldLocation();
			if (w != null && scene.distanceTo(o) <= 2 && w.getPlane() == lastClickedObject.getPlane()
				&& Math.abs(w.getX() - lastClickedObject.getX()) <= 3 && Math.abs(w.getY() - lastClickedObject.getY()) <= 3)
			{
				return o;
			}
		}
		return null;
	}

	/** Our hint arrow on this spot (never over a quest's arrow). */
	private void setOurHintArrow(WorldPoint p)
	{
		if (!p.equals(ourHintArrow) && (!client.hasHintArrow() || ourHintArrow != null))
		{
			client.setHintArrow(p);
			ourHintArrow = p;
		}
	}

	/** Remove the hint arrow only if it is ours (not a quest's). */
	void clearOurHintArrow()
	{
		if (ourHintArrow != null)
		{
			if (client.hasHintArrow() && ourHintArrow.equals(client.getHintArrowPoint()))
			{
				client.clearHintArrow();
			}
			ourHintArrow = null;
		}
	}

	// ---------- clicks ----------

	/** Remember the object you clicked (and the fairy ring: used once you teleport from it). */
	void onMenuOptionClicked(MenuOptionClicked event)
	{
		String option = event.getMenuOption() == null ? "" : Text.removeTags(event.getMenuOption()).toLowerCase();
		String target = event.getMenuTarget() == null ? "" : Text.removeTags(event.getMenuTarget()).toLowerCase();
		MenuAction action = event.getMenuAction();
		boolean objectAction = isObjectAction(action);
		if (action == MenuAction.WALK)
		{
			lastClickedObject = null;   // walked somewhere else: show the way again
			usingAt = null;
		}
		else if (objectAction)
		{
			lastClickedObject = sceneTile(event.getParam0(), event.getParam1());
		}
		if (option.equals("use") && target.contains("chisel") && target.contains("dark essence block") && items.isKnown())
		{
			zeah.onChiselUsed();
		}
		if (event.getId() <= 0 || !objectAction || option.equals("craft-rune"))
		{
			return;
		}
		if (target.contains("fairy ring") && items.essence() > 0)
		{
			fairyRingClicked = true;
			WorldPoint w = sceneTile(event.getParam0(), event.getParam1());
			fairyRingAt = new int[]{w.getX(), w.getY(), w.getPlane()};
			debugLast = "Fairy ring " + event.getId() + " (" + w.getX() + ", " + w.getY() + ") -> waiting for the teleport";
		}
	}

	/** The world tile of a scene tile (menu entries of objects give scene coordinates). */
	WorldPoint sceneTile(int sceneX, int sceneY)
	{
		return WorldPoint.fromScene(client.getTopLevelWorldView(), sceneX, sceneY, scene.plane());
	}

	private static boolean isObjectAction(MenuAction a)
	{
		return a == MenuAction.GAME_OBJECT_FIRST_OPTION || a == MenuAction.GAME_OBJECT_SECOND_OPTION
			|| a == MenuAction.GAME_OBJECT_THIRD_OPTION || a == MenuAction.GAME_OBJECT_FOURTH_OPTION
			|| a == MenuAction.GAME_OBJECT_FIFTH_OPTION;
	}

	// ---------- route debug ----------

	/** Route debug: the text lines of the debug box. */
	List<String> debugLines()
	{
		List<String> out = new ArrayList<>();
		WorldPoint at = scene.myLocation();
		out.add("You: " + (at == null ? "?" : at.getX() + ", " + at.getY() + ", " + at.getPlane()) + "   region " + regionId);
		out.add("Helpers: " + (helpersOn ? "on" : "off (waiting for Runecraft XP)"));
		if (zeah.isActive() && items.isKnown())
		{
			out.addAll(zeah.debugLines());
			return out;
		}
		AltarRoute r = route;
		out.add("Route: " + r.name);
		out.add("Region now: " + regionId + "   altar region: " + counter.getCraftRegion());
		out.add("Essence: " + items.essence() + "   moved: " + debugMoved + " tiles");
		out.add("Altar: " + (r.altar < 0 ? "none" : scene.objectName(r.altar) + " " + r.altar));
		out.add("Fairy ring: " + (r.fairyRing ? (fairyRingUsed ? "yes (used)" : "yes") : "no"));
		out.add("Steps (" + r.steps.size() + "):");
		for (int i = 0; i < r.steps.size(); i++)
		{
			int[] st = r.steps.get(i);
			out.add("  " + (i + 1) + ". " + scene.objectName(st[0]) + " " + st[0] + " (" + st[1] + ", " + st[2] + ", " + st[3]
				+ ") " + (stepsPassed.contains(i) ? "passed" : i == nextStep ? "NEXT" : ""));
		}
		out.add("Last: " + debugLast);
		return out;
	}

	/** Route debug: the label above every object of the route that is in view. */
	Map<TileObject, String> debugLabels()
	{
		Map<TileObject, String> out = new LinkedHashMap<>();
		AltarRoute r = route;
		for (int i = 0; i < r.steps.size(); i++)
		{
			int[] st = r.steps.get(i);
			for (TileObject o : scene.all(st[0]))
			{
				WorldPoint w = o.getWorldLocation();
				if (w != null && AltarRoute.same(st, new int[]{st[0], w.getX(), w.getY(), w.getPlane()}))
				{
					out.put(o, "Step " + (i + 1) + "/" + r.steps.size() + " - " + st[0]
						+ (stepsPassed.contains(i) ? " - passed" : i == nextStep ? " - NEXT" : " - waiting"));
				}
			}
		}
		for (TileObject o : scene.all(r.altar))
		{
			out.put(o, "Altar - " + r.altar);
		}
		for (TileObject o : scene.fairyRings())
		{
			out.putIfAbsent(o, "Fairy ring - " + o.getId());
		}
		out.keySet().removeIf(o -> r.hidden.contains(o.getId()));
		return out;
	}
}
