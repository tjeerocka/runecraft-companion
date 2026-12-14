package com.runecraftcompanion;

import java.util.HashMap;
import java.util.Map;
import net.runelite.api.ChatMessageType;
import net.runelite.client.Notifier;
import net.runelite.client.chat.ChatMessageManager;
import net.runelite.client.chat.QueuedMessage;

/**
 * Warnings: a notification plus a line in the chat box, at most once per cooldown per warning.
 * The chat line is a RuneLite console message, so it never looks like a game message.
 */
class Warnings implements WarningSink
{
	/** Default cooldown: the same warning at most once every 3 minutes. */
	static final long COOLDOWN_MILLIS = 180_000L;

	private final Notifier notifier;
	private final ChatMessageManager chat;
	private final Map<String, Long> lastShown = new HashMap<>();

	Warnings(Notifier notifier, ChatMessageManager chat)
	{
		this.notifier = notifier;
		this.chat = chat;
	}

	@Override
	public boolean warn(String key, String message, long cooldownMillis)
	{
		long now = System.currentTimeMillis();
		Long last = lastShown.get(key);
		if (last != null && now - last < cooldownMillis)
		{
			return false;
		}
		lastShown.put(key, now);
		notifier.notify("Runecraft Companion: " + message);
		chatLine("<col=ff3030>RC Companion:</col> " + message);
		return true;
	}

	/** A line in the chat box (no notification), for example "path saved". */
	void chatLine(String text)
	{
		chat.queue(QueuedMessage.builder()
			.type(ChatMessageType.CONSOLE)
			.runeLiteFormattedMessage(text)
			.build());
	}
}
