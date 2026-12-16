package com.runecraftcompanion;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JComboBox;

/** History dropdown: "All runes" plus every rune type in your history (in rune order). */
final class HistoryChoice extends JComboBox<String>
{
	private final PanelActions actions;
	// 0 = all runes, else a rune item ID
	private final List<Integer> ids = new ArrayList<>();
	private boolean filling;

	HistoryChoice(PanelActions actions)
	{
		this.actions = actions;
		setToolTipText("Show the history of all runes, or of one rune type");
		setFont(Ui.small());
		setFocusable(false);
		setAlignmentX(LEFT_ALIGNMENT);
		ids.add(0);
		addItem("All runes");
		addActionListener(e ->
		{
			int i = getSelectedIndex();
			if (!filling && i >= 0 && i < ids.size() && ids.get(i) != actions.historyFilter())
			{
				actions.setHistoryFilter(ids.get(i));
			}
		});
	}

	void update(PanelData d)
	{
		List<Integer> newIds = new ArrayList<>();
		newIds.add(0);
		for (PanelData.TypeRow r : d.historyTypes)
		{
			if (r.itemId != DayLog.OTHER)
			{
				newIds.add(r.itemId);
			}
		}
		int want = newIds.indexOf(actions.historyFilter());
		if (newIds.equals(ids) && want == getSelectedIndex())
		{
			return;
		}
		filling = true;
		try
		{
			if (!newIds.equals(ids))
			{
				ids.clear();
				ids.addAll(newIds);
				removeAllItems();
				for (int id : ids)
				{
					addItem(id == 0 ? "All runes" : RuneIds.RUNES.get(id));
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
			actions.setHistoryFilter(0);
		}
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}
}
