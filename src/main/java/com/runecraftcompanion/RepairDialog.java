package com.runecraftcompanion;

import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.util.Text;

/**
 * Talking to the Dark Mage to repair pouches: what to click in the chat box ("Click here to
 * continue" and "Can you repair my pouches?") gets the colour from the settings.
 * The guide runs from the moment you talk to him with a worn pouch until the talk is over.
 */
final class RepairDialog
{
	static final String REPAIR_OPTION = "Can you repair my pouches?";

	private final Client client;
	private boolean active;

	RepairDialog(Client client)
	{
		this.client = client;
	}

	/** Every tick: is the Dark Mage talking (with a worn pouch), or is the talk over? */
	void onTick(boolean pouchNeedsRepair)
	{
		Widget name = client.getWidget(InterfaceID.ChatLeft.NAME);
		Widget line = client.getWidget(InterfaceID.ChatLeft.TEXT);
		boolean mageTalks = contains(name, "Dark Mage")
			// his first line, in case the name is somewhere else in the chat box
			|| contains(line, "can't you see i'm busy");
		boolean repairOption = findOption(REPAIR_OPTION) != null;
		if (!repairOption && !mageTalks && findContinue() == null)
		{
			active = false;     // conversation over
		}
		else if ((mageTalks || repairOption) && pouchNeedsRepair)
		{
			active = true;      // started: keep going until the end of the conversation
		}
	}

	/** Every frame while the guide runs: colour what to click ("Can you repair my pouches?", else continue). */
	void colourTarget(int rgb)
	{
		if (!active)
		{
			return;
		}
		Widget target = findOption(REPAIR_OPTION);
		if (target == null)
		{
			target = findContinue();
		}
		if (target != null && target.getTextColor() != rgb)
		{
			target.setTextColor(rgb);
		}
	}

	boolean isActive()
	{
		return active;
	}

	private static boolean contains(Widget w, String text)
	{
		return w != null && !w.isHidden() && w.getText() != null
			&& Text.removeTags(w.getText()).toLowerCase().contains(text.toLowerCase());
	}

	/** The option line with this text in the "Select an option" box, or null. */
	private Widget findOption(String text)
	{
		Widget options = client.getWidget(InterfaceID.Chatmenu.OPTIONS);
		Widget[] lines = options == null || options.isHidden() ? null : options.getDynamicChildren();
		if (lines == null)
		{
			return null;
		}
		for (Widget w : lines)
		{
			if (w != null && w.getText() != null && Text.removeTags(w.getText()).trim().equalsIgnoreCase(text))
			{
				return w;
			}
		}
		return null;
	}

	/** "Click here to continue" of an NPC or player dialogue, or null. */
	private Widget findContinue()
	{
		for (int component : new int[]{InterfaceID.ChatLeft.CONTINUE, InterfaceID.ChatRight.CONTINUE})
		{
			Widget w = client.getWidget(component);
			if (contains(w, "click here to continue"))
			{
				return w;
			}
		}
		return null;
	}
}
