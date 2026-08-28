package com.agamemnon.companion;

import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.WorldType;

/**
 * Turns raw client values into the strings that go on the wire. Kept separate
 * from the plugin so it can be tested without standing up a client.
 */
final class AccountDetails
{
	/**
	 * Worlds whose XP is artificial and must never reach the tracker. Names
	 * verified against {@code net.runelite.api.WorldType} in runelite-api
	 * 1.12.36 — Leagues worlds report as SEASONAL, and there is no LEAGUE
	 * constant.
	 */
	private static final Set<WorldType> ARTIFICIAL_WORLDS = EnumSet.of(
		WorldType.SEASONAL,
		WorldType.DEADMAN,
		WorldType.BETA_WORLD,
		WorldType.TOURNAMENT_WORLD,
		WorldType.NOSAVE_MODE,
		WorldType.QUEST_SPEEDRUNNING);

	private AccountDetails()
	{
	}

	/**
	 * True if XP earned here is not comparable to the main game. The plugin
	 * skips syncing entirely on these worlds.
	 */
	static boolean isArtificialWorld(Set<WorldType> worldTypes)
	{
		if (worldTypes == null)
		{
			return false;
		}

		for (WorldType worldType : worldTypes)
		{
			if (ARTIFICIAL_WORLDS.contains(worldType))
			{
				return true;
			}
		}
		return false;
	}

	/**
	 * {@code Client.getWorldType()} returns a set, so it goes on the wire as a
	 * comma-separated list rather than losing everything but one member.
	 */
	static String describeWorldTypes(Set<WorldType> worldTypes)
	{
		if (worldTypes == null || worldTypes.isEmpty())
		{
			return "";
		}

		return worldTypes.stream()
			.map(Enum::name)
			.collect(Collectors.joining(","));
	}

	/**
	 * Maps the ironman varbit ({@code VarbitID.IRONMAN}, 1777) to a name.
	 *
	 * Anything outside the known range is passed through as UNKNOWN_n rather
	 * than guessed at — the server stores the string as-is, so a value added by
	 * a future update lands in the data intact instead of being mislabelled.
	 */
	static String describeAccountType(int varbitValue)
	{
		switch (varbitValue)
		{
			case 0:
				return "NORMAL";
			case 1:
				return "IRONMAN";
			case 2:
				return "ULTIMATE_IRONMAN";
			case 3:
				return "HARDCORE_IRONMAN";
			case 4:
				return "GROUP_IRONMAN";
			case 5:
				return "HARDCORE_GROUP_IRONMAN";
			case 6:
				return "UNRANKED_GROUP_IRONMAN";
			default:
				return "UNKNOWN_" + varbitValue;
		}
	}
}
