package com.runecraftcompanion;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComboBox;

/** Trips dropdown: "This location (Blood - Zeah)", "All trips", then every place with trips. */
final class TripChoice extends JComboBox<String>
{
	private final PanelActions actions;
	private final boolean showPlace;
	// "" = where you craft now, "*" = all trips, else a place
	private final List<String> keys = new ArrayList<>();
	private boolean filling;

	/** @param showPlace "This location (Blood - Zeah)": only when the dropdown is wide enough */
	TripChoice(PanelActions actions, boolean showPlace)
	{
		this.actions = actions;
		this.showPlace = showPlace;
		setToolTipText("Trips where you craft now, all trips, or one place (like Blood - Zeah or Blood - Mory)");
		setFont(Ui.small());
		setFocusable(false);
		setAlignmentX(LEFT_ALIGNMENT);
		keys.add("");
		keys.add("*");
		addItem("This location");
		addItem("All trips");
		addActionListener(e ->
		{
			int i = getSelectedIndex();
			if (!filling && i >= 0 && i < keys.size() && !keys.get(i).equals(actions.tripFilter()))
			{
				actions.setTripFilter(keys.get(i));
			}
		});
	}

	void update(PanelData d)
	{
		String filter = actions.tripFilter();
		List<String> newKeys = new ArrayList<>();
		newKeys.add("");
		newKeys.add("*");
		newKeys.addAll(d.tripPlaces);
		String here = "This location" + (showPlace && d.tripPlace != null && "".equals(filter) ? " (" + d.tripPlace + ")" : "");
		int want = newKeys.indexOf(filter);
		if (newKeys.equals(keys) && here.equals(getItemAt(0)) && want == getSelectedIndex())
		{
			return;
		}
		filling = true;
		try
		{
			if (!newKeys.equals(keys) || !here.equals(getItemAt(0)))
			{
				keys.clear();
				keys.addAll(newKeys);
				removeAllItems();
				for (String k : keys)
				{
					addItem("".equals(k) ? here : "*".equals(k) ? "All trips" : k);
				}
			}
			setSelectedIndex(Math.max(0, want));
		}
		finally
		{
			filling = false;
		}
		if (want < 0)
		{
			// that place has no trips any more (reset): back to where you craft now
			actions.setTripFilter("");
		}
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}
}
