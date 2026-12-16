package com.runecraftcompanion;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Runey's pictures, drawn from art/runey/runey-layers.html (1.5 pixels per design unit).
 * Loaded once. The headband is grey in the picture and gets the account colour here.
 */
final class RuneyArt
{
	/** Pixels per design unit in the pictures. */
	static final double PX = 1.5;

	/** Every picture (the files are runey/NAME.png next to this class). */
	static final String[] NAMES = {"stone", "band", "face", "shades", "eyes", "mouth_smile", "mouth_open", "mouth_spit",
		"hand", "fist", "fx_blood", "fx_lava", "lava_blob", "fx_fire", "fx_water", "fx_cloud", "fx_vines", "leaf",
		"fx_soul", "fx_nebula", "fx_smoke", "fx_earth", "rock"};

	// the grey of the band in the picture: it becomes the account colour
	private static final double BAND_GREY = 154;

	private static final Map<String, BufferedImage> PICTURES = new HashMap<>();
	private static final Map<AccountType, BufferedImage> BANDS = new EnumMap<>(AccountType.class);
	// smaller copies for drawing small without jagged edges, per picture and width
	private static final Map<String, BufferedImage> SMALL = new HashMap<>();
	private static boolean loaded;
	private static boolean failed;

	private RuneyArt()
	{
	}

	/** All pictures could be read. */
	static synchronized boolean ready()
	{
		if (!loaded && !failed)
		{
			load();
		}
		return loaded;
	}

	private static void load()
	{
		try
		{
			for (String name : NAMES)
			{
				try (InputStream in = RuneyArt.class.getResourceAsStream("runey/" + name + ".png"))
				{
					if (in == null)
					{
						failed = true;
						return;
					}
					BufferedImage img;
					synchronized (ImageIO.class)
					{
						img = ImageIO.read(in);   // ImageIO is shared with RuneLite: read like RuneLite's ImageUtil does
					}
					PICTURES.put(name, toArgb(img));
				}
			}
			loaded = true;
		}
		catch (Exception e)
		{
			failed = true;
		}
	}

	/**
	 * A picture to draw at this many pixels per design unit: a smaller copy when it is drawn
	 * much smaller than it is (scaling down a lot in one step makes jagged edges).
	 */
	static synchronized BufferedImage get(String name, double pixelsPerUnit)
	{
		return sized(name, PICTURES.get(name), pixelsPerUnit);
	}

	/** The headband in the account colour, at this many pixels per design unit. */
	static synchronized BufferedImage band(AccountType type, double pixelsPerUnit)
	{
		BufferedImage band = BANDS.computeIfAbsent(type, t -> tint(PICTURES.get("band"), accent(t)));
		return sized("band:" + type, band, pixelsPerUnit);
	}

	/** Headband colour per account type. */
	static Color accent(AccountType type)
	{
		switch (type == null ? AccountType.MAIN : type)
		{
			case IRONMAN:
				return new Color(140, 140, 150);
			case ULTIMATE:
				return new Color(215, 215, 222);
			case HARDCORE:
				return new Color(200, 40, 46);
			case GROUP:
			case HARDCORE_GROUP:
				return new Color(50, 110, 220);
			case UNRANKED_GROUP:
				return new Color(40, 170, 70);
			default:
				return new Color(235, 185, 30);
		}
	}

	private static BufferedImage sized(String key, BufferedImage img, double pixelsPerUnit)
	{
		if (img == null)
		{
			return null;
		}
		double scale = pixelsPerUnit / PX;
		if (scale >= 0.75)
		{
			return img;   // close to its own size: draw it as it is
		}
		int w = Math.max(1, (int) Math.round(img.getWidth() * scale));
		int h = Math.max(1, (int) Math.round(img.getHeight() * scale));
		String k = key + "@" + w;
		BufferedImage small = SMALL.get(k);
		if (small == null)
		{
			small = shrink(img, w, h);
			if (SMALL.size() > 200)
			{
				SMALL.clear();   // a few sizes are ever used; this only guards against a leak
			}
			SMALL.put(k, small);
		}
		return small;
	}

	/** Make a picture smaller in halves (smooth), then to the exact size. */
	static BufferedImage shrink(BufferedImage img, int w, int h)
	{
		BufferedImage cur = img;
		int cw = img.getWidth();
		int ch = img.getHeight();
		while (cw / 2 >= w && ch / 2 >= h)
		{
			cw /= 2;
			ch /= 2;
			cur = draw(cur, cw, ch);
		}
		return draw(cur, w, h);
	}

	private static BufferedImage draw(BufferedImage src, int w, int h)
	{
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.drawImage(src, 0, 0, w, h, null);
		g.dispose();
		return out;
	}

	/** The grey band in the account colour; lighter and darker greys keep their shading. */
	static BufferedImage tint(BufferedImage grey, Color accent)
	{
		if (grey == null)
		{
			return null;
		}
		BufferedImage out = new BufferedImage(grey.getWidth(), grey.getHeight(), BufferedImage.TYPE_INT_ARGB);
		for (int y = 0; y < grey.getHeight(); y++)
		{
			for (int x = 0; x < grey.getWidth(); x++)
			{
				int argb = grey.getRGB(x, y);
				int a = argb >>> 24;
				if (a == 0)
				{
					continue;
				}
				double light = (((argb >> 16) & 255) * 0.3 + ((argb >> 8) & 255) * 0.59 + (argb & 255) * 0.11) / BAND_GREY;
				int r = clamp(accent.getRed() * light);
				int g = clamp(accent.getGreen() * light);
				int b = clamp(accent.getBlue() * light);
				out.setRGB(x, y, (a << 24) | (r << 16) | (g << 8) | b);
			}
		}
		return out;
	}

	private static int clamp(double v)
	{
		return (int) Math.max(0, Math.min(255, Math.round(v)));
	}

	private static BufferedImage toArgb(BufferedImage img)
	{
		if (img == null || img.getType() == BufferedImage.TYPE_INT_ARGB)
		{
			return img;
		}
		return draw(img, img.getWidth(), img.getHeight());
	}
}
