package com.runecraftcompanion;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import net.runelite.api.DecorativeObject;
import net.runelite.api.GameObject;
import net.runelite.api.GroundObject;
import net.runelite.api.NPC;
import net.runelite.api.Point;
import net.runelite.api.TileObject;
import net.runelite.api.WallObject;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

/**
 * In the game world, the next thing to click: on your way to the altar the fairy ring, the next
 * cave and the altar (built-in routes), at Zeah the next object of the cycle; back at the bank
 * the bank chests, booths and bankers. With Route debug: a label above each route object.
 * What to outline is worked out once per game tick (RouteGuide); here only the outlines are drawn.
 */
class RouteOverlay extends Overlay
{
	static final Color ROUTE = new Color(0, 220, 255);   // cyan, like the altar teleport

	private final RunecraftCompanionPlugin plugin;
	private final RunecraftCompanionConfig config;

	@Inject
	RouteOverlay(RunecraftCompanionPlugin plugin, RunecraftCompanionConfig config)
	{
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		RouteGuide route = plugin.getRoute();
		List<Shape> shapes = new ArrayList<>();
		for (Object o : route.banks())
		{
			shapes.add(o instanceof NPC ? ((NPC) o).getConvexHull() : ((GameObject) o).getConvexHull());
		}
		for (TileObject o : route.targets())
		{
			shapes.add(hull(o));
		}
		if (!shapes.isEmpty())
		{
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			int a = 140 + (int) (70 * Math.abs(Math.sin(System.currentTimeMillis() / 400.0)));
			Color fill = new Color(ROUTE.getRed(), ROUTE.getGreen(), ROUTE.getBlue(), 45);
			Color edge = new Color(ROUTE.getRed(), ROUTE.getGreen(), ROUTE.getBlue(), a);
			g.setStroke(new BasicStroke(2f));
			for (Shape hull : shapes)
			{
				if (hull != null)
				{
					g.setColor(fill);
					g.fill(hull);
					g.setColor(edge);
					g.draw(hull);
				}
			}
		}
		if (config.routeDebug())
		{
			// route debug: step number, object ID and passed / next above every route object
			for (Map.Entry<TileObject, String> e : route.debugLabels().entrySet())
			{
				Point p = e.getKey().getCanvasTextLocation(g, e.getValue(), 150);
				if (p != null)
				{
					OverlayUtil.renderTextLocation(g, p, e.getValue(), Color.YELLOW);
				}
			}
		}
		return null;
	}

	/** The outline of any kind of object. */
	static Shape hull(TileObject o)
	{
		if (o instanceof GameObject)
		{
			return ((GameObject) o).getConvexHull();
		}
		if (o instanceof WallObject)
		{
			return ((WallObject) o).getConvexHull();
		}
		if (o instanceof DecorativeObject)
		{
			return ((DecorativeObject) o).getConvexHull();
		}
		if (o instanceof GroundObject)
		{
			return ((GroundObject) o).getConvexHull();
		}
		return o.getClickbox();
	}
}
