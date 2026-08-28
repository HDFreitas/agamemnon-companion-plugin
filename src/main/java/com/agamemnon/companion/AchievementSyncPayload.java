package com.agamemnon.companion;

import java.util.Map;

/**
 * The body of a POST to /api/v1/achievements. Field names are the wire contract.
 *
 * The payload carries the hash the plugin computed. The server compares it
 * against what it holds and skips the write when they match, so a plugin that
 * lost its own memory of what it sent — a restart — costs one request rather
 * than a rewrite.
 *
 * Only the local account's own progress; nothing here describes another player.
 */
final class AchievementSyncPayload
{
	private final int schemaVersion = XpSyncPayload.SCHEMA_VERSION;

	private final String accountHash;

	/** Quest name to NOT_STARTED / IN_PROGRESS / FINISHED. */
	private final Map<String, String> quests;

	/** Region and difficulty, e.g. ARDOUGNE_EASY, to whether it is complete. */
	private final Map<String, Boolean> diaryTiers;

	private final Map<String, Boolean> combatTasks;

	/** Completion counts per boss. */
	private final Map<String, Integer> combatTotals;

	/**
	 * The per-task diary bitfields, undecoded.
	 *
	 * Which bit is which task is recorded nowhere in RuneLite, so sending
	 * the raw values keeps the data honest: the server stores what the game
	 * said, and can learn the mapping later without a plugin release.
	 */
	private final Map<String, Integer> diaryVarps;

	/**
	 * The game's own tallies: completed, total, miniquests, subquests.
	 *
	 * Counting the quest list ourselves would overcount, because RuneLite's
	 * Quest enum mixes miniquests in and the game does not count those.
	 */
	private final Map<String, Integer> questCounts;

	/** Quest points from {@code VarPlayerID.QP}. */
	private final int questPoints;

	/** Local player's combat level. */
	private final int combatLevel;

	/**
	 * Whether the current world is a members world. Used as the journal's
	 * membership gate for available-quests — not a bond-days countdown.
	 */
	private final boolean membersWorld;

	private final String payloadHash;
	private final long clientTimestamp;

	AchievementSyncPayload(
		long accountHash,
		AchievementState.Snapshot snapshot,
		long clientTimestamp)
	{
		this.accountHash = Long.toString(accountHash);
		this.quests = snapshot.quests;
		this.diaryTiers = snapshot.diaryTiers;
		this.combatTasks = snapshot.combatTasks;
		this.combatTotals = snapshot.combatTotals;
		this.diaryVarps = snapshot.diaryVarps;
		this.questCounts = snapshot.questCounts;
		this.questPoints = snapshot.questPoints;
		this.combatLevel = snapshot.combatLevel;
		this.membersWorld = snapshot.membersWorld;
		this.payloadHash = snapshot.hash;
		this.clientTimestamp = clientTimestamp;
	}
}
