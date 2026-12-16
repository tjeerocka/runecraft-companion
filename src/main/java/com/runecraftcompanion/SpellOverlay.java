package com.runecraftcompanion;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Spellbook: an orange box around Astral Contact (was "NPC Contact") while a pouch needs a repair
 * (cast it on the Dark Mage), and a cyan box around the teleport spell to use next (house, Varrock, ...).
 */
class SpellOverlay extends Overlay
{
	private final Client client;
	private final RunecraftCompanionPlugin plugin;

	@Inject
	SpellOverlay(Client client, RunecraftCompanionPlugin plugin)
	{
		this.client = client;
		this.plugin = plugin;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		if (plugin.anyPouchNeedsRepair())
		{
			Widget contact = client.getWidget(InterfaceID.MagicSpellbook.NPC_CONTACT);
			if (isContactSpell(contact))
			{
				box(g, contact, PouchOverlay.REPAIR);
			}
		}
		int teleport = plugin.getRoute().teleportSpell();
		if (teleport != 0)
		{
			box(g, client.getWidget(teleport), RouteOverlay.ROUTE);
		}
		return null;
	}

	/** A pulsing box around a spell (only when it shows: your spellbook, not filtered out). */
	private static void box(Graphics2D g, Widget spell, Color c)
	{
		Rectangle b = spell == null || spell.isHidden() ? null : spell.getBounds();
		if (b == null || b.width <= 0)
		{
			return;
		}
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		int a = 120 + (int) (80 * Math.abs(Math.sin(System.currentTimeMillis() / 400.0)));
		g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 60));
		g.fillRoundRect(b.x - 2, b.y - 2, b.width + 4, b.height + 4, 6, 6);
		g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), a));
		g.setStroke(new BasicStroke(2f));
		g.drawRoundRect(b.x - 2, b.y - 2, b.width + 4, b.height + 4, 6, 6);
	}

	/** Astral Contact (was "NPC Contact"): the button's name, in case the game moves spells around. */
	private static boolean isContactSpell(Widget w)
	{
		if (w == null || w.getName() == null)
		{
			return false;
		}
		String n = w.getName();
		return n.contains("Astral Contact") || n.contains("NPC Contact");
	}
}
