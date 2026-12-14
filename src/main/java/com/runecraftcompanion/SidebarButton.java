package com.runecraftcompanion;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.AsyncBufferedImage;

/** The sidebar button that opens the side panel: the plugin's own icon, then the game's blood rune. */
final class SidebarButton
{
	private final ClientToolbar toolbar;
	private final PluginPanel panel;
	private NavigationButton button;
	private boolean shown;

	SidebarButton(ClientToolbar toolbar, PluginPanel panel)
	{
		this.toolbar = toolbar;
		this.panel = panel;
	}

	/** Show the button with 'icon', and switch to 'gameIcon' (cut to the rune) once it has loaded. */
	void show(BufferedImage icon, AsyncBufferedImage gameIcon)
	{
		button = build(icon);
		toolbar.addNavigation(button);
		shown = true;
		gameIcon.onLoaded(() -> useIcon(gameIcon));
		useIcon(gameIcon);   // in case it was already loaded
	}

	void remove()
	{
		toolbar.removeNavigation(button);
		shown = false;
	}

	private NavigationButton build(BufferedImage icon)
	{
		return NavigationButton.builder()
			.tooltip("Runecraft Companion")
			.icon(icon)
			.priority(7)
			.panel(panel)
			.build();
	}

	/** Swap the icon for the game's blood rune (cut to the stone, 16x16). */
	private void useIcon(BufferedImage rune)
	{
		BufferedImage icon = toSidebarIcon(rune);
		if (icon == null || !shown)
		{
			return;   // not loaded yet, or the plugin is off
		}
		NavigationButton old = button;
		button = build(icon);
		toolbar.removeNavigation(old);
		toolbar.addNavigation(button);
	}

	/** Crop an item icon to its visible pixels and scale it to 16x16. Null if empty. */
	static BufferedImage toSidebarIcon(BufferedImage img)
	{
		if (img == null)
		{
			return null;
		}
		int minX = Integer.MAX_VALUE;
		int minY = Integer.MAX_VALUE;
		int maxX = -1;
		int maxY = -1;
		for (int y = 0; y < img.getHeight(); y++)
		{
			for (int x = 0; x < img.getWidth(); x++)
			{
				if ((img.getRGB(x, y) >>> 24) > 40)
				{
					minX = Math.min(minX, x);
					minY = Math.min(minY, y);
					maxX = Math.max(maxX, x);
					maxY = Math.max(maxY, y);
				}
			}
		}
		if (maxX < 0)
		{
			return null;
		}
		int w = maxX - minX + 1;
		int h = maxY - minY + 1;
		int side = Math.max(w, h);
		BufferedImage out = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		// keep it square and centred
		int dx = (side - w) / 2;
		int dy = (side - h) / 2;
		g.drawImage(img, dx * 16 / side, dy * 16 / side, (dx + w) * 16 / side, (dy + h) * 16 / side,
			minX, minY, maxX + 1, maxY + 1, null);
		g.dispose();
		return out;
	}
}
