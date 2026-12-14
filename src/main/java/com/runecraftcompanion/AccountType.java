package com.runecraftcompanion;

/** Account type, from the game's varbit (gameval VarbitID.IRONMAN). */
public enum AccountType
{
	MAIN,
	IRONMAN,
	ULTIMATE,
	HARDCORE,
	GROUP,
	HARDCORE_GROUP,
	UNRANKED_GROUP;

	public static AccountType fromVarbit(int value)
	{
		switch (value)
		{
			case 1:
				return IRONMAN;
			case 2:
				return ULTIMATE;
			case 3:
				return HARDCORE;
			case 4:
				return GROUP;
			case 5:
				return HARDCORE_GROUP;
			case 6:
				return UNRANKED_GROUP;
			default:
				return MAIN;
		}
	}
}
