package com.runecraftcompanion;

import java.awt.Color;
import javax.swing.JComponent;

/** One look of the side panel. It only shows numbers; the buttons call {@link PanelActions}. */
interface PanelView
{
	/** The part to put in the side panel. */
	JComponent component();

	/** Show new numbers (Swing thread). */
	void update(PanelData d);

	/** The colour behind the view (and Runey). */
	default Color background()
	{
		return Ui.BACKGROUND;
	}

	/** Make the view for a layout. */
	static PanelView create(PanelLayout layout, PanelActions actions)
	{
		switch (layout == null ? PanelLayout.OVERVIEW : layout)
		{
			case TABS:
				return new TabsView(actions);
			case COMPACT:
				return new CompactView(actions);
			case BIG_NUMBERS:
				return new BigNumbersView(actions);
			case GAUGES:
				return new GaugesView(actions);
			case GAME:
				return new GameView(actions);
			case CLASSIC:
				return new ClassicView(actions);
			default:
				return new OverviewView(actions);
		}
	}
}
