package com.agamemnon.companion;

import java.util.Collections;
import java.util.Map;

/**
 * The body of a POST to /api/v1/sync, serialised by the injected Gson. Field
 * names are the wire contract with the API and must not be renamed casually.
 *
 * Nothing here describes any player other than the local account.
 */
final class XpSyncPayload
{
	static final int SCHEMA_VERSION = 1;

	private final int schemaVersion = SCHEMA_VERSION;

	/**
	 * A string, not a number. The account hash is a signed 64-bit value and
	 * JSON numbers lose precision above 2^53, so a JavaScript consumer would
	 * silently corrupt it.
	 */
	private final String accountHash;
	private final String sessionId;
	private final String displayName;
	private final String accountType;
	private final String worldType;
	private final long clientTimestamp;
	private final boolean sessionEnd;

	/** Absolute XP per skill, not deltas. The server computes the deltas. */
	private final Map<String, Integer> skills;
	private final long totalXp;

	XpSyncPayload(
		long accountHash,
		String sessionId,
		String displayName,
		String accountType,
		String worldType,
		long clientTimestamp,
		boolean sessionEnd,
		Map<String, Integer> skills,
		long totalXp)
	{
		this.accountHash = Long.toString(accountHash);
		this.sessionId = sessionId;
		this.displayName = displayName;
		this.accountType = accountType;
		this.worldType = worldType;
		this.clientTimestamp = clientTimestamp;
		this.sessionEnd = sessionEnd;
		this.skills = skills == null ? Collections.emptyMap() : skills;
		this.totalXp = totalXp;
	}
}
