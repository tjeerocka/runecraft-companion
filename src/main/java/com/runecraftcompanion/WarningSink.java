package com.runecraftcompanion;

/** Where warnings go (the plugin shows them; tests collect them). */
interface WarningSink
{
	/** Show this warning unless it was shown less than 'cooldownMillis' ago; true when shown. */
	boolean warn(String key, String message, long cooldownMillis);
}
