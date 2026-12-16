package com.runecraftcompanion;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/**
 * The runes crafted, one row per rune type. Each layout draws its own rows; the rows are
 * only built again when the rune types change (else only their text changes).
 */
final class RuneList extends JPanel
{
	/** One row: built once per rune type, then only its numbers change. */
	interface Row
	{
		JComponent component();

		/** @param most the count of the most crafted rune (its bar is full) */
		void update(PanelData.Row rune, int most);
	}

	private final int gap;
	private final Function<PanelData.Row, Row> factory;
	private final JLabel empty;
	private final List<Integer> ids = new ArrayList<>();
	private final List<Row> rows = new ArrayList<>();

	RuneList(int gap, Color emptyColor, Function<PanelData.Row, Row> factory)
	{
		this.gap = gap;
		this.factory = factory;
		this.empty = Ui.label("Craft some runes to start.", Ui.small(), emptyColor);
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setOpaque(false);
		setAlignmentX(LEFT_ALIGNMENT);
	}

	void update(List<PanelData.Row> list)
	{
		List<Integer> newIds = new ArrayList<>();
		int most = 1;
		for (PanelData.Row r : list)
		{
			newIds.add(r.itemId);
			most = Math.max(most, r.count);
		}
		if (!newIds.equals(ids) || getComponentCount() == 0)
		{
			ids.clear();
			ids.addAll(newIds);
			rows.clear();
			removeAll();
			if (list.isEmpty())
			{
				add(empty);
			}
			for (PanelData.Row r : list)
			{
				if (!rows.isEmpty())
				{
					add(Ui.gap(gap));
				}
				Row row = factory.apply(r);
				row.component().setAlignmentX(LEFT_ALIGNMENT);
				rows.add(row);
				add(row.component());
			}
			revalidate();
			repaint();
		}
		for (int i = 0; i < list.size(); i++)
		{
			rows.get(i).update(list.get(i), most);
		}
	}

	@Override
	public Dimension getMaximumSize()
	{
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}

	/**
	 * A short row (several layouts): half-size icon, name, count and the rate per hour.
	 * @param fill a box behind the row, or null
	 */
	static Row smallRow(PanelActions actions, PanelData.Row first, Color fill, int padSides)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0))
		{
			@Override
			public Dimension getMaximumSize()
			{
				return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
			}
		};
		row.setOpaque(fill != null);
		if (fill != null)
		{
			row.setBackground(fill);
		}
		int pad = fill != null ? 3 : 0;
		row.setBorder(BorderFactory.createEmptyBorder(pad, padSides, pad, padSides));

		JLabel icon = new JLabel();
		actions.icon(icon, first.itemId, 18, 16);
		JLabel name = Ui.label("", Ui.small(), Color.WHITE);
		row.add(Ui.line(6, icon, name), BorderLayout.WEST);

		JLabel count = Ui.label("", Ui.bold(), Color.WHITE);
		// a fixed width: the counts of all rows line up
		JLabel perHour = Ui.fixedWidth(Ui.label("0/hr", Ui.small(), Ui.MUTED), 52);
		perHour.setHorizontalAlignment(SwingConstants.RIGHT);
		row.add(Ui.line(6, count, perHour), BorderLayout.EAST);

		return new Row()
		{
			@Override
			public JComponent component()
			{
				return row;
			}

			@Override
			public void update(PanelData.Row r, int most)
			{
				name.setText(r.name);
				count.setText(Ui.rate(r.count));
				perHour.setText(Ui.rate(r.perHour) + "/hr");
			}
		};
	}
}
