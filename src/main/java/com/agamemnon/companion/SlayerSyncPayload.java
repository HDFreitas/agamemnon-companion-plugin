package com.agamemnon.companion;

import javax.annotation.Nullable;

/**
 * The body of a POST to /api/v1/slayer. Field names are the wire contract.
 *
 * Only the local account's own task; nothing here describes another player.
 */
final class SlayerSyncPayload
{
	private final int schemaVersion = XpSyncPayload.SCHEMA_VERSION;

	private final String accountHash;
	private final String sessionId;

	/** Null when the id did not resolve. The server keeps the raw id. */
	private final String monster;
	private final int monsterId;

	private final String location;
	private final Integer locationId;

	private final int amountRemaining;

	/** Null when the plugin did not see the task being assigned. */
	private final Integer amountAssigned;

	private final Integer slayerPoints;
	private final Integer taskStreak;
	private final long clientTimestamp;

	SlayerSyncPayload(
		long accountHash,
		@Nullable String sessionId,
		@Nullable String monster,
		int monsterId,
		@Nullable String location,
		int locationId,
		int amountRemaining,
		@Nullable Integer amountAssigned,
		int slayerPoints,
		int taskStreak,
		long clientTimestamp)
	{
		this.accountHash = Long.toString(accountHash);
		this.sessionId = sessionId;
		this.monster = monster;
		this.monsterId = monsterId;
		this.location = location;
		this.locationId = locationId > 0 ? locationId : null;
		this.amountRemaining = amountRemaining;
		this.amountAssigned = amountAssigned;
		this.slayerPoints = slayerPoints >= 0 ? slayerPoints : null;
		this.taskStreak = taskStreak >= 0 ? taskStreak : null;
		this.clientTimestamp = clientTimestamp;
	}
}
