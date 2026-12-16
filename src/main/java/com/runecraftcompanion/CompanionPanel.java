package com.runecraftcompanion;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.event.HierarchyEvent;
import javax.inject.Inject;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.AsyncBufferedImage;

/**
 * The side panel. It shows one layout (setting "Panel layout") with Runey under it, and
 * does what the layout's buttons ask, on the game thread.
 */
class CompanionPanel extends PluginPanel implements PanelActions
{
	private final RunecraftCompanionPlugin plugin;
	private final ItemManager itemManager;
	private final ClientThread clientThread;
	private final JPanel content = Ui.column();
	private final BuddyPanel buddy;
	private final HypeBuddy hype = new HypeBuddy();
	private PanelLayout layout;
	private PanelView view;

	private volatile PanelData latest = new PanelData();
	// the dropdowns: kept here, so they stay when you change the layout
	private volatile String tripFilter = "";
	private volatile int historyFilter;

	@Inject
	CompanionPanel(RunecraftCompanionPlugin plugin, ItemManager itemManager, ClientThread clientThread)
	{
		// wrapped in a scroll pane: a long panel scrolls instead of making the client window taller
		super(true);
		this.plugin = plugin;
		this.itemManager = itemManager;
		this.clientThread = clientThread;
		this.buddy = new BuddyPanel(itemManager);

		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		add(content, BorderLayout.NORTH);
		update(latest);

		// the panel is only updated while it is open; catch up when it is opened
		addHierarchyListener(e ->
		{
			if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing())
			{
				update(latest);
			}
		});
	}

	// ---------- used by the plugin ----------

	/** Runey is visible in the side panel right now. */
	boolean isBuddyShowing()
	{
		return buddy.isVisible() && buddy.isShowing();
	}

	/** Runey spits out of the panel towards the game screen (any thread). */
	void spitAcross(boolean iron)
	{
		SwingUtilities.invokeLater(() -> buddy.spitAcross(iron));
	}

	/** Stop the buddy animation (plugin turned off). */
	void stop()
	{
		buddy.stop();
	}

	/** Call from any thread; the panel updates on the Swing thread. */
	void post(PanelData data)
	{
		latest = data;
		SwingUtilities.invokeLater(() ->
		{
			// closed panel: skip the work (it catches up when opened)
			if (isShowing() && latest == data)
			{
				update(data);
			}
		});
	}

	private void update(PanelData d)
	{
		if (view == null || d.layout != layout)
		{
			showLayout(d.layout);
		}
		view.update(d);

		buddy.setVisible(d.showBuddy);
		if (d.showBuddy)
		{
			buddy.setAccountType(d.accountType);
			buddy.setRune(d.runeyRuneId);
			buddy.setMessage(hype.message(d, System.currentTimeMillis()));
		}
	}

	/** Build the chosen layout (Runey stays the same). */
	private void showLayout(PanelLayout next)
	{
		layout = next;
		view = PanelView.create(next, this);
		Color background = view.background();
		setBackground(background);
		content.removeAll();
		view.component().setAlignmentX(LEFT_ALIGNMENT);
		content.add(view.component());
		content.add(Ui.gap(8));
		buddy.setAlignmentX(LEFT_ALIGNMENT);
		content.add(buddy);
		content.revalidate();
		content.repaint();
	}

	// ---------- what the buttons do ----------

	/** Run on the game thread (does nothing in previews without a plugin). */
	private void run(Runnable r)
	{
		if (plugin != null)
		{
			clientThread.invokeLater(r);
		}
	}

	@Override
	public void togglePause()
	{
		run(plugin::togglePause);
	}

	@Override
	public void resetRates()
	{
		run(plugin::resetRates);
	}

	@Override
	public void resetRuneCount()
	{
		run(plugin::resetRuneCount);
	}

	@Override
	public void resetBonusRunes()
	{
		run(plugin::resetBonusRunes);
	}

	@Override
	public void resetTrips()
	{
		run(plugin::resetTrips);
	}

	@Override
	public void resetAll()
	{
		run(plugin::resetAll);
	}

	@Override
	public void clearGoal()
	{
		run(plugin::clearGoalProgress);
	}

	@Override
	public String tripFilter()
	{
		return tripFilter;
	}

	@Override
	public void setTripFilter(String key)
	{
		tripFilter = key;
		run(plugin::refreshPanel);
	}

	@Override
	public int historyFilter()
	{
		return historyFilter;
	}

	@Override
	public void setHistoryFilter(int itemId)
	{
		historyFilter = itemId;
		run(plugin::refreshPanel);
	}

	@Override
	public boolean isOpen(String key, boolean byDefault)
	{
		return plugin == null ? byDefault : plugin.isSectionOpen(key, byDefault);
	}

	@Override
	public void setOpen(String key, boolean open)
	{
		if (plugin != null)
		{
			plugin.setSectionOpen(key, open);
		}
	}

	@Override
	public String choice(String key)
	{
		return plugin == null ? null : plugin.getPanelChoice(key);
	}

	@Override
	public void setChoice(String key, String value)
	{
		if (plugin != null)
		{
			plugin.setPanelChoice(key, value);
		}
	}

	@Override
	public void icon(JLabel label, int itemId, int width, int height)
	{
		AsyncBufferedImage image = itemManager.getImage(itemId);
		if (image == null)
		{
			return;
		}
		label.setIcon(new Ui.ScaledIcon(image, width, height));
		// the game draws the icon a moment later: draw the label again then
		image.onLoaded(label::repaint);
	}
}
