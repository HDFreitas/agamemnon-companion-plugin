package com.agamemnon.companion;

import java.util.Map;

/**
 * Body of POST /api/v1/quest-catalog. Field names are the wire contract.
 *
 * Static journal data for every quest the client knows about. Not the player's
 * progress — that stays on /achievements.
 */
final class QuestCatalogSyncPayload
{
	private final int schemaVersion = XpSyncPayload.SCHEMA_VERSION;
	private final String accountHash;
	private final Map<String, QuestRequirements.Entry> quests;
	private final String payloadHash;
	private final long clientTimestamp;

	QuestCatalogSyncPayload(
		long accountHash,
		QuestCatalogState.Snapshot snapshot,
		long clientTimestamp)
	{
		this.accountHash = Long.toString(accountHash);
		this.quests = snapshot.entries;
		this.payloadHash = snapshot.hash;
		this.clientTimestamp = clientTimestamp;
	}
}
