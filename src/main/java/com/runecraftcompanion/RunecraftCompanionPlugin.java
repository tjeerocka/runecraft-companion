package com.runecraftcompanion;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.GameState;
import net.runelite.api.GroundObject;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Scene;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.WallObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.DecorativeObjectDespawned;
import net.runelite.api.events.DecorativeObjectSpawned;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.api.events.StatChanged;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ClientShutdown;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.Filepath;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runecraft Companion: the plugin itself only connects the game events to the parts that do the
 * work (counting, pouches, routes, Zeah, saving) and starts / stops them.
 */
@PluginDescriptor(
	name = "Runecraft Companion",
	description = "Counts every rune you craft per hour, guides your runs (Mory and Zeah bloods, teleports, pouches) and warns about pouch repair",
	tags = {"runecraft", "runecrafting", "blood", "runes", "rc", "arceuus", "companion", "pouch"},
	internalName = "runecraft-companion",
	// the data folder used to be .runelite/runecraft-companion: RuneLite moves it once
	legacyDataDirectory = "runecraft-companion"
)
public class RunecraftCompanionPlugin extends Plugin
{
	private static final Logger log = LoggerFactory.getLogger(RunecraftCompanionPlugin.class);
	/** Save every 30 seconds when something changed (50 ticks). Crafts, trip ends and logout save right away. */
	private static final int SAVE_TICKS = 50;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private RunecraftCompanionConfig config;

	@Inject
	private ConfigManager configManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private CompanionOverlay overlay;

	@Inject
	private SpitOverlay spitOverlay;

	@Inject
	private PouchOverlay pouchOverlay;

	@Inject
	private RepairSpellOverlay repairSpellOverlay;

	@Inject
	private EnergyOverlay energyOverlay;

	@Inject
	private TeleportOverlay teleportOverlay;

	@Inject
	private RouteOverlay routeOverlay;

	@Inject
	private RouteDebugOverlay routeDebugOverlay;

	@Inject
	private PathOverlay pathOverlay;

	@Inject
	private BankEssenceOverlay bankEssenceOverlay;

	@Inject
	private Gson gson;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ItemManager itemManager;

	@Inject
	private Notifier notifier;

	@Inject
	private ChatMessageManager chatMessageManager;

	@Inject
	private ScheduledExecutorService executor;

	// the parts, made new on every start, so turning the plugin off and on never keeps old state
	private Warnings warnings;
	private PlayerItems items;
	private SceneTracker scene;
	private CraftCounter counter;
	private HelperWindow helpers;
	private Pouches pouches;
	private ZeahGuide zeah;
	private RouteGuide route;
	private RepairDialog repair;
	private PathRecorder recorder;
	private PanelDataBuilder panelData;
	private final CraftCounter.Gear gear = new CraftCounter.Gear();

	// saving per account in the plugin's data folder
	private Filepath dataDir;
	private CompanionStorage storage;
	private long loadedAccount = -1;       // account whose numbers are loaded, -1 = none yet
	private long loadingAccount = -1;      // account being read from disk right now
	private int generation;                // goes up on every start: late file reads of an old start are ignored
	private volatile boolean saveFailed;
	// accounts loaded since the client was opened (kept when the plugin is turned off and on)
	private final Set<Long> accountsThisRun = new HashSet<>();

	private CompanionPanel panel;
	private SidebarButton sidebar;
	/** Latest numbers, also used by the overlay. Made on the game thread. */
	private volatile PanelData lastData = new PanelData();
	private int tick;
	private long nextGameSpit = -1;    // next time Runey spits on the character (mains), -1 = not planned

	@Provides
	RunecraftCompanionConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(RunecraftCompanionConfig.class);
	}

	@Override
	protected void startUp()
	{
		generation++;
		moveOldSettings();
		warnings = new Warnings(notifier, chatMessageManager);
		items = new PlayerItems();
		Set<Integer> wanted = new HashSet<>(AltarRoute.allObjectIds());
		for (int id : ZeahGuide.OBJECTS)
		{
			wanted.add(id);
		}
		scene = new SceneTracker(client, wanted);
		counter = new CraftCounter(config, warnings);
		counter.setIdleTimeoutMillis(idleTimeoutMillis());
		helpers = new HelperWindow();
		pouches = new Pouches(client, items);
		zeah = new ZeahGuide(client, scene, items);
		route = new RouteGuide(client, config, itemManager, scene, items, pouches, zeah, counter);
		repair = new RepairDialog(client);
		recorder = new PathRecorder();
		panelData = new PanelDataBuilder(client, config, itemManager);
		lastData = new PanelData();
		loadedAccount = -1;
		loadingAccount = -1;
		dataDir = pluginDirectory();
		storage = dataDir == null ? null : new CompanionStorage(dataDir);

		for (Overlay o : overlays())
		{
			overlayManager.add(o);
		}
		panel = injector.getInstance(CompanionPanel.class);
		sidebar = new SidebarButton(clientToolbar, panel);
		sidebar.show(ImageUtil.loadImageResource(getClass(), "icon.png"), itemManager.getImage(RuneIds.BLOOD_RUNE));

		// turned on while logged in: read what is already there (no spawn events for it)
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				readCurrentState();
				loadForAccount();
			}
		});
	}

	@Override
	protected void shutDown()
	{
		save();
		for (Overlay o : overlays())
		{
			overlayManager.remove(o);
		}
		route.clearOurHintArrow();
		recorder.save(config.recordPiece(), dataDir, executor, warnings);
		panel.stop();
		sidebar.remove();
		// a restart loads the account again from its file (it was saved just now)
		loadedAccount = -1;
		loadingAccount = -1;
	}

	private List<Overlay> overlays()
	{
		List<Overlay> list = new ArrayList<>();
		list.add(overlay);
		list.add(spitOverlay);
		list.add(pouchOverlay);
		list.add(repairSpellOverlay);
		list.add(energyOverlay);
		list.add(teleportOverlay);
		list.add(routeOverlay);
		list.add(routeDebugOverlay);
		list.add(pathOverlay);
		list.add(bankEssenceOverlay);
		return list;
	}

	/** The plugin's data folder (.runelite/plugin-data/runecraft-companion), or null when it cannot be made. */
	private Filepath pluginDirectory()
	{
		try
		{
			return getPluginDirectory();
		}
		catch (IOException | RuntimeException e)
		{
			log.warn("Runecraft Companion cannot use its data folder; numbers are not saved", e);
			return null;
		}
	}

	/** The plugin was renamed: move the settings of its first name to the new group, once. */
	private void moveOldSettings()
	{
		try
		{
			String prefix = RunecraftCompanionConfig.OLD_GROUP + ".";
			// a copy of the list: the old keys are removed while we go through them
			for (String full : new ArrayList<>(configManager.getConfigurationKeys(prefix)))
			{
				String key = full.substring(prefix.length());
				String value = configManager.getConfiguration(RunecraftCompanionConfig.OLD_GROUP, key);
				if (value != null && configManager.getConfiguration(RunecraftCompanionConfig.GROUP, key) == null)
				{
					configManager.setConfiguration(RunecraftCompanionConfig.GROUP, key, value);
				}
				configManager.unsetConfiguration(RunecraftCompanionConfig.OLD_GROUP, key);
			}
		}
		catch (RuntimeException e)
		{
			// never stop the plugin from starting: at worst the old settings are not moved
			log.debug("Old settings not moved", e);
		}
	}

	/** Turned on while logged in: the objects, NPCs, inventory and gear that are already there. */
	private void readCurrentState()
	{
		WorldView wv = client.getTopLevelWorldView();
		Scene sc = wv == null ? null : wv.getScene();
		if (sc != null)
		{
			for (Tile[][] plane : sc.getTiles())
			{
				for (Tile[] row : plane)
				{
					for (Tile t : row)
					{
						if (t != null)
						{
							readTile(t);
						}
					}
				}
			}
			for (NPC npc : wv.npcs())
			{
				scene.onNpcSpawned(npc);
			}
		}
		ItemContainer inv = client.getItemContainer(InventoryID.INV);
		if (inv != null)
		{
			items.onInventory(inv.getItems());   // the counter takes its first look once the account is loaded
		}
		ItemContainer worn = client.getItemContainer(InventoryID.WORN);
		if (worn != null)
		{
			items.onEquipment(worn.getItems(), this::itemName);
		}
	}

	private void readTile(Tile t)
	{
		GameObject[] objects = t.getGameObjects();
		if (objects != null)
		{
			for (GameObject o : objects)
			{
				if (o != null)
				{
					scene.onGameObjectSpawned(o);
				}
			}
		}
		WallObject wall = t.getWallObject();
		if (wall != null)
		{
			scene.onObjectSpawned(wall);
		}
		DecorativeObject deco = t.getDecorativeObject();
		if (deco != null)
		{
			scene.onObjectSpawned(deco);
		}
		GroundObject ground = t.getGroundObject();
		if (ground != null)
		{
			scene.onObjectSpawned(ground);
		}
	}

	// ---------- saving between sessions (per account) ----------

	/**
	 * Save the logged-in account: the numbers are copied to text here (game thread), and written to
	 * disk on RuneLite's background thread (never disk work on the game thread).
	 */
	private Future<?> save()
	{
		if (loadedAccount == -1 || storage == null)
		{
			return null;
		}
		CompanionStorage.Data d = new CompanionStorage.Data();
		counter.saveTo(d, System.currentTimeMillis());
		String json = gson.toJson(d);
		long account = loadedAccount;
		CompanionStorage st = storage;
		return executor.submit(() ->
		{
			try
			{
				st.write(account, json);
			}
			catch (IOException | RuntimeException e)
			{
				log.warn("Runecraft Companion could not save", e);
				saveFailed = true;   // try again later
			}
		});
	}

	/**
	 * Load the saved numbers of the logged-in account, once per account: a world hop or a second
	 * login keeps what is in memory (that is newer). The file is read on the background thread.
	 */
	private void loadForAccount()
	{
		long hash = client.getAccountHash();
		if (hash == -1 || hash == loadedAccount || hash == loadingAccount)
		{
			return;
		}
		if (loadedAccount != -1 && counter.isDirty())
		{
			save();   // another account was logged in before: save that one first
		}
		loadingAccount = hash;
		// "Remember after closing" off: start fresh once per client start
		boolean fresh = accountsThisRun.add(hash) && !config.rememberSession();
		CompanionStorage st = storage;
		int gen = generation;
		executor.execute(() ->
		{
			String json = null;
			try
			{
				json = st == null ? null : st.read(hash);
			}
			catch (IOException | RuntimeException e)
			{
				log.warn("Runecraft Companion could not read its saved numbers", e);
			}
			String text = json;
			clientThread.invokeLater(() -> applyLoad(gen, hash, text, fresh));
		});
	}

	private void applyLoad(int gen, long hash, String json, boolean fresh)
	{
		if (gen != generation || hash != loadingAccount)
		{
			return;   // the plugin was restarted, or another account logged in meanwhile
		}
		loadingAccount = -1;
		CompanionStorage.Data d = null;
		try
		{
			d = json == null ? null : gson.fromJson(json, CompanionStorage.Data.class);
		}
		catch (RuntimeException e)
		{
			log.warn("Runecraft Companion: the saved file could not be read, starting with empty numbers", e);
		}
		long now = System.currentTimeMillis();
		counter.load(d == null ? new CompanionStorage.Data() : d, fresh, now);
		loadedAccount = hash;
		if (items.isKnown())
		{
			// the inventory came before the file was read: its "first look" (a full trip can start
			// when you have no essence) was lost by the load, so do it again
			counter.onInventory(null, items.counts(), false, now);
		}
		refreshPanel();
	}

	/** A new panel layout shows at once, also when not logged in (no game ticks then). */
	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (RunecraftCompanionConfig.GROUP.equals(event.getGroup()) && "panelLayout".equals(event.getKey()))
		{
			clientThread.invokeLater(this::refreshPanel);
		}
	}

	// High priority: run before RuneLite writes its settings file on close
	@Subscribe(priority = 1000)
	public void onClientShutdown(ClientShutdown event)
	{
		// if the last craft just happened (same tick), finish that trip first, then save everything
		counter.finishBeforeClose(System.currentTimeMillis());
		Future<?> f = save();
		if (f != null)
		{
			event.waitFor(f);
		}
	}

	// ---------- game events ----------

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		GameState state = event.getGameState();
		if (state == GameState.LOGGED_IN)
		{
			loadForAccount();
			helpers.onLoggedIn();
		}
		if (state == GameState.LOADING)
		{
			scene.clear();   // new map area: the objects spawn again
		}
		if (state == GameState.LOGIN_SCREEN)
		{
			helpers.onLoggedOut();
		}
		if (state == GameState.LOGIN_SCREEN || state == GameState.HOPPING)
		{
			nextGameSpit = -1;
			// the inventory and XP are sent again after login: they must not count as crafted
			counter.onLogout();
			items.forgetInventory();
			if (counter.isDirty())
			{
				save();
			}
		}
	}

	@Subscribe
	public void onStatChanged(StatChanged event)
	{
		if (event.getSkill() != Skill.RUNECRAFT)
		{
			return;
		}
		long now = System.currentTimeMillis();
		// XP away from an altar (a lamp, book or quest reward) does not count and starts nothing
		if (counter.onXp(event.getXp(), scene.atRunecraftSpot(), tick, now))
		{
			helpers.onRunecraftXp(now);
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		ItemContainer c = event.getItemContainer();
		if (c == null)
		{
			return;
		}
		if (event.getContainerId() == InventoryID.INV)
		{
			Map<Integer, Integer> before = items.countsOrNull();
			items.onInventory(c.getItems());
			counter.onInventory(before, items.counts(), route.isBankOpen(), System.currentTimeMillis());
		}
		else if (event.getContainerId() == InventoryID.WORN)
		{
			items.onEquipment(c.getItems(), this::itemName);
		}
	}

	private String itemName(int itemId)
	{
		return client.getItemDefinition(itemId).getName();
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		if (event.getType() != ChatMessageType.GAMEMESSAGE && event.getType() != ChatMessageType.SPAM)
		{
			return;
		}
		String plain = Text.removeTags(event.getMessage());
		zeah.onGameMessage(plain);
		counter.onGameMessage(plain);
		if (plain.startsWith("Your pouch has decayed through use") && config.warnPouch())
		{
			warnings.warn("pouch", "Your pouch has decayed (durability 0). Repair it with Astral Contact (Dark Mage).",
				Warnings.COOLDOWN_MILLIS);
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		tick++;
		long now = System.currentTimeMillis();
		counter.setIdleTimeoutMillis(idleTimeoutMillis());
		helpers.onTick(items.dressedToRunecraft(), now);
		updateGear();
		maybeSpitOnPlayer(now);

		counter.onTick(tick, now, regionId(), gear);
		if (counter.imbuedThisTick())
		{
			checkGearWarnings();   // at the Dark Altar: check the setup before going to the blood altar
		}
		pouches.onTick(config.warnPouch(), warnings);
		zeah.onTick();
		route.onTick(helpers.isOn(now));
		recorder.onTick(config.recordPath(), scene.myLocation(), config.recordPiece(), dataDir, executor, warnings);
		repair.onTick(config.warnPouch() && pouches.anyNeedsRepair());

		// fresh numbers every tick (0.6 s), so the timers never skip a second
		refreshPanel();
		boolean retry = saveFailed && tick % SAVE_TICKS == 0;
		if (counter.takeSaveNow() || (counter.isDirty() && tick % SAVE_TICKS == 0) || retry)
		{
			saveFailed = false;
			save();
		}
	}

	/** What you wear and carry now (for the bonus of a craft). */
	private void updateGear()
	{
		gear.raiments = items.raiments();
		gear.lantern = items.lantern();
		gear.bloodEssenceActive = items.bloodEssenceActive();
		gear.eliteDiary = client.getVarbitValue(VarbitID.KOUREND_DIARY_ELITE_COMPLETE) == 1;
		gear.atOurania = scene.atOurania();
	}

	private void checkGearWarnings()
	{
		if (config.warnLantern() && items.lantern() != BonusCalculator.Lantern.BLISTERWOOD)
		{
			warnings.warn("lantern", "Blisterwood lantern is not lit (worn or in your inventory).", Warnings.COOLDOWN_MILLIS);
		}
		if (config.warnEssence() && items.inactiveBloodEssence() > 0 && !items.bloodEssenceActive())
		{
			warnings.warn("essence", "Your blood essence is not activated.", Warnings.COOLDOWN_MILLIS);
		}
		if (config.warnRaiments() && items.raiments() < items.mostRaiments())
		{
			warnings.warn("raiments", "Raiments of the Eye: only " + items.raiments() + "/" + items.mostRaiments()
				+ " pieces worn.", Warnings.COOLDOWN_MILLIS);
		}
	}

	/** Map region of your character (-1 when unknown). */
	private int regionId()
	{
		WorldPoint w = scene.myLocation();
		return w == null ? -1 : w.getRegionID();
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		route.onMenuOptionClicked(event);
	}

	/** Route debug: the object ID and spot in the right-click menu ("Examine Cave (ID 43762, x, y, plane)"). */
	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		// only text is added: menu options are never hidden or swapped (RuneLite / Jagex rules)
		MenuEntry e = event.getMenuEntry();
		if (config.routeDebug() && e.getType() == MenuAction.EXAMINE_OBJECT)
		{
			WorldPoint w = route.sceneTile(e.getParam0(), e.getParam1());
			e.setTarget(e.getTarget() + " <col=ffff00>(ID " + e.getIdentifier() + ", "
				+ w.getX() + ", " + w.getY() + ", " + w.getPlane() + ")");
		}
	}

	/** Every frame: colour what to click while you talk to the Dark Mage with a worn pouch. */
	@Subscribe
	public void onClientTick(ClientTick event)
	{
		repair.colourTarget(repairColor().getRgb());
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		scene.onGameObjectSpawned(event.getGameObject());
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		scene.onGameObjectDespawned(event.getGameObject());
	}

	// caves, doors and openings in walls are wall / decoration objects, not game objects
	@Subscribe
	public void onWallObjectSpawned(WallObjectSpawned event)
	{
		scene.onObjectSpawned(event.getWallObject());
	}

	@Subscribe
	public void onWallObjectDespawned(WallObjectDespawned event)
	{
		scene.onObjectDespawned(event.getWallObject());
	}

	@Subscribe
	public void onDecorativeObjectSpawned(DecorativeObjectSpawned event)
	{
		scene.onObjectSpawned(event.getDecorativeObject());
	}

	@Subscribe
	public void onDecorativeObjectDespawned(DecorativeObjectDespawned event)
	{
		scene.onObjectDespawned(event.getDecorativeObject());
	}

	@Subscribe
	public void onGroundObjectSpawned(GroundObjectSpawned event)
	{
		scene.onObjectSpawned(event.getGroundObject());
	}

	@Subscribe
	public void onGroundObjectDespawned(GroundObjectDespawned event)
	{
		scene.onObjectDespawned(event.getGroundObject());
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		scene.onNpcSpawned(event.getNpc());
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		scene.onNpcDespawned(event.getNpc());
	}

	// ---------- side panel and its buttons (called on the game thread) ----------

	/** New numbers for the overlay and the side panel. */
	void refreshPanel()
	{
		String tripFilter = panel == null ? "" : panel.tripFilter();
		int historyFilter = panel == null ? 0 : panel.historyFilter();
		lastData = panelData.build(counter, gear, items, pouches, tripFilter, historyFilter, System.currentTimeMillis());
		if (panel != null)
		{
			panel.post(lastData);
		}
	}

	/** Pause or resume tracking. */
	void togglePause()
	{
		counter.togglePause(System.currentTimeMillis());
		refreshPanel();
	}

	/** Reset Blood/hr, RC xp/hr and GP/hr (the timer starts again). */
	void resetRates()
	{
		counter.resetRates();
		save();
	}

	/** Reset the rune counts. */
	void resetRuneCount()
	{
		counter.resetRuneCount();
		save();
	}

	/** Reset the bonus runes count. */
	void resetBonusRunes()
	{
		counter.resetBonusRunes();
		save();
	}

	/** Clear all trip numbers, also the records per place. */
	void resetTrips()
	{
		counter.resetTrips();
		save();
		refreshPanel();
	}

	void resetAll()
	{
		counter.resetAll();
		save();
	}

	/** Count the rune goal from 0 again (the resets do not touch it). */
	void clearGoalProgress()
	{
		counter.clearGoalProgress();
		save();
	}

	/** Side panel sections: open (true) or folded, remembered in the RuneLite settings. */
	boolean isSectionOpen(String key, boolean byDefault)
	{
		String v = configManager.getConfiguration(RunecraftCompanionConfig.GROUP, "open." + key);
		return v == null ? byDefault : Boolean.parseBoolean(v);
	}

	void setSectionOpen(String key, boolean open)
	{
		configManager.setConfiguration(RunecraftCompanionConfig.GROUP, "open." + key, open);
	}

	/** A choice the side panel remembers, like the open tab (null = never chosen). */
	String getPanelChoice(String key)
	{
		return configManager.getConfiguration(RunecraftCompanionConfig.GROUP, "panel." + key);
	}

	void setPanelChoice(String key, String value)
	{
		configManager.setConfiguration(RunecraftCompanionConfig.GROUP, "panel." + key, value);
	}

	// ---------- for the overlays (all on the game thread) ----------

	CraftCounter getCounter()
	{
		return counter;
	}

	RouteGuide getRoute()
	{
		return route;
	}

	PlayerItems getItems()
	{
		return items;
	}

	CraftCounter.Gear getGear()
	{
		return gear;
	}

	PanelData getLastData()
	{
		return lastData;
	}

	List<int[]> recordedWalk()
	{
		return recorder.walk();
	}

	/** Game tick counter (the overlay uses it to work out its lines once per tick). */
	int getTick()
	{
		return tick;
	}

	boolean helpersOn()
	{
		return helpers.isOn(System.currentTimeMillis());
	}

	/** You gained Runecraft XP at an altar this login (the overlay only shows after that). */
	boolean runecraftedThisLogin()
	{
		return helpers.runecraftedThisLogin();
	}

	long idleTimeoutMillis()
	{
		return config.idleTimeout() * 60_000L;
	}

	/** Colour of the repair highlights (setting). */
	HighlightColor repairColor()
	{
		HighlightColor c = config.repairColor();
		return c == null ? HighlightColor.DARK_GREEN : c;
	}

	/** An essence pouch you carry needs a repair (for the inventory highlight). */
	boolean pouchNeedsRepair(int itemId)
	{
		PouchTracker.Pouch p = PouchTracker.of(itemId);
		return p != null && config.warnPouch() && items.pouches().contains(p) && pouches.needsRepair(p);
	}

	/** A pouch you carry needs a repair (for the spellbook highlight). */
	boolean anyPouchNeedsRepair()
	{
		return config.warnPouch() && pouches.anyNeedsRepair();
	}

	// ---------- Runey ----------

	/** Spit on the character: from the side panel if Runey is visible there, otherwise he peeks in. */
	private void spitNow()
	{
		boolean iron = AccountType.fromVarbit(client.getVarbitValue(VarbitID.IRONMAN)) != AccountType.MAIN;
		boolean fromPanel = panel != null && panel.isBuddyShowing();
		if (fromPanel)
		{
			panel.spitAcross(iron);
		}
		spitOverlay.spit(fromPanel, lastData.runeyRuneId);
	}

	/** Mains: Runey spits on the character 1 minute after login, then every 30 minutes. */
	private void maybeSpitOnPlayer(long now)
	{
		if (!config.spitOnPlayer() || AccountType.fromVarbit(client.getVarbitValue(VarbitID.IRONMAN)) != AccountType.MAIN)
		{
			nextGameSpit = -1;
			return;
		}
		if (nextGameSpit < 0)
		{
			nextGameSpit = now + 60_000L;
		}
		else if (now >= nextGameSpit)
		{
			spitNow();
			nextGameSpit = now + 30 * 60_000L;
		}
	}
}
