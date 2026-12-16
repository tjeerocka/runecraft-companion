package com.runecraftcompanion;

/**
 * How the side panel looks (setting "Panel layout").
 * The names are saved in the settings: never rename them.
 */
public enum PanelLayout
{
	OVERVIEW("Overview"),
	TABS("Tabs"),
	COMPACT("Compact"),
	BIG_NUMBERS("Big numbers"),
	GAUGES("Gauges"),
	GAME("Game style"),
	CLASSIC("Classic");

	private final String name;

	PanelLayout(String name)
	{
		this.name = name;
	}

	@Override
	public String toString()
	{
		return name;
	}
}
