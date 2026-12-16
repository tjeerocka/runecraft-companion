package com.runecraftcompanion;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/**
 * History per rune type as a table: type | all time | today, with a thin line between
 * all time and today. Rows are built again only when the rune types change.
 */
final class HistoryTable extends JPanel
{
	private final Color nameColor;
	private final Color headColor;
	private final Color line;
	private final List<Integer> ids = new ArrayList<>();
	private final List<JLabel[]> cells = new ArrayList<>();

	HistoryTable(Color nameColor, Color headColor, Color line)
	{
		super(new GridBagLayout());
		this.nameColor = nameColor;
		this.headColor = headColor;
		this.line = line;
		setOpaque(false);
		setAlignmentX(LEFT_ALIGNMENT);
		setToolTipText("Runes crafted per type: all time, and today.");
	}

	void update(List<PanelData.TypeRow> rows)
	{
		List<Integer> newIds = new ArrayList<>();
		for (PanelData.TypeRow r : rows)
		{
			newIds.add(r.itemId);
		}
		if (!newIds.equals(ids) || getComponentCount() == 0)
		{
			ids.clear();
			ids.addAll(newIds);
			cells.clear();
			removeAll();
			addRow(0, "Rune type", "All time", "Today", headColor);
			for (int i = 0; i < rows.size(); i++)
			{
				PanelData.TypeRow r = rows.get(i);
				cells.add(addRow(i + 1, r.name, "", "", r.itemId == RuneIds.BLOOD_RUNE ? Ui.TITLE : Color.WHITE));
			}
			if (rows.isEmpty())
			{
				addRow(1, "-", "", "", headColor);
			}
			revalidate();
			repaint();
		}
		for (int i = 0; i < rows.size(); i++)
		{
			PanelData.TypeRow r = rows.get(i);
			cells.get(i)[0].setText(GpFormat.shortRate(r.allTime));
			cells.get(i)[1].setText(r.today > 0 ? "+" + GpFormat.shortRate(r.today) : "-");
		}
	}

	/** One row; returns its all-time and today labels. */
	private JLabel[] addRow(int row, String name, String allTime, String today, Color color)
	{
		boolean head = row == 0;
		JLabel n = Ui.label(name, Ui.small(), head ? headColor : nameColor);
		JLabel a = Ui.label(allTime, Ui.small(), head ? headColor : color);
		a.setHorizontalAlignment(SwingConstants.RIGHT);
		JLabel t = Ui.label(today, Ui.small(), headColor);
		t.setHorizontalAlignment(SwingConstants.RIGHT);
		// same top/bottom padding on every label and no gaps, so the line runs unbroken
		n.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
		a.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 6));
		t.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 1, 0, 0, line),
			BorderFactory.createEmptyBorder(2, 6, 2, 0)));

		GridBagConstraints c = new GridBagConstraints();
		c.gridy = row;
		c.fill = GridBagConstraints.BOTH;
		c.gridx = 0;
		c.weightx = 1;
		add(n, c);
		c.gridx = 1;
		c.weightx = 0;
		add(a, c);
		c.gridx = 2;
		add(t, c);
		return new JLabel[]{a, t};
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}
}
