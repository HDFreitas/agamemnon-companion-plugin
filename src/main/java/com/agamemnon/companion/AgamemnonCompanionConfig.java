package com.agamemnon.companion;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup(AgamemnonCompanionConfig.GROUP)
public interface AgamemnonCompanionConfig extends Config
{
	/**
	 * Renaming this, or any keyName below, orphans the settings of everyone who
	 * already has the plugin installed. Do not change them without migration.
	 */
	String GROUP = "agamemnoncompanion";

	@ConfigItem(
		keyName = "syncEnabled",
		name = "Sync my XP",
		description = "Off by default. When on, sends this account's XP per skill, display name, "
			+ "account type, world type and session start and end times to " + TrackerClient.SERVICE_HOST
			+ ". Nothing about any other player is read or sent.",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		position = 1
	)
	default boolean syncEnabled()
	{
		return false;
	}

	@ConfigItem(
		keyName = "apiToken",
		name = "API token",
		description = "Paste the token from your tracker profile page. It links itself to this "
			+ "account the first time it syncs, and that link is permanent.",
		secret = true,
		position = 2
	)
	default String apiToken()
	{
		return "";
	}

	@ConfigItem(
		keyName = "slayerEnabled",
		name = "Sync my slayer task",
		description = "Off by default. When on, also sends your current slayer task — the monster, "
			+ "the area, how many are left, your slayer points and task streak — to "
			+ TrackerClient.SERVICE_HOST + ". Only your own task; never anyone else's.",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		position = 4
	)
	default boolean slayerEnabled()
	{
		return false;
	}

	@ConfigItem(
		keyName = "farmingEnabled",
		name = "Sync my farming patches",
		description = "Off by default. When on, sends the state of farming patches you walk past — "
			+ "what is planted and how far along it is — to "
			+ TrackerClient.SERVICE_HOST + ", so the site can work out when things "
			+ "are ready. Only patches on your own account.",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		position = 5
	)
	default boolean farmingEnabled()
	{
		return false;
	}

	@ConfigItem(
		keyName = "achievementsEnabled",
		name = "Sync my quests and achievements",
		description = "Off by default. When on, sends which quests you have done, which "
			+ "achievement diary tiers you have finished and which combat achievements "
			+ "you have completed to " + TrackerClient.SERVICE_HOST + ". Only your own.",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		position = 6
	)
	default boolean achievementsEnabled()
	{
		return false;
	}

	@ConfigItem(
		keyName = "syncIntervalSeconds",
		name = "Sync interval",
		description = "Seconds between syncs. Lower means a livelier graph and more requests.",
		position = 3
	)
	@Range(min = 30, max = 300)
	default int syncIntervalSeconds()
	{
		return 60;
	}
}
