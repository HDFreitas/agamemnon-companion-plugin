package com.agamemnon.companion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The body of a POST to /api/v1/farming. Field names are the wire contract.
 *
 * The raw varbit goes out untouched and the growth maths stays on the server,
 * so a correction to a tick rate does not need a new plugin release and a
 * Plugin Hub review to reach anyone.
 *
 * Only the local account's own patches; nothing here describes another player.
 */
final class FarmingSyncPayload
{
	private final int schemaVersion = XpSyncPayload.SCHEMA_VERSION;

	private final String accountHash;
	private final List<Patch> patches;
	private final long clientTimestamp;

	FarmingSyncPayload(
		long accountHash,
		List<FarmingState.Observation> observations,
		long clientTimestamp)
	{
		this.accountHash = Long.toString(accountHash);
		this.clientTimestamp = clientTimestamp;

		List<Patch> converted = new ArrayList<>(observations.size());
		for (FarmingState.Observation observation : observations)
		{
			converted.add(new Patch(
				observation.patchId, observation.varbitValue, observation.observedAt));
		}
		this.patches = Collections.unmodifiableList(converted);
	}

	private static final class Patch
	{
		private final String patchId;
		private final int varbitValue;

		/** When the player was actually standing there, not when this was sent. */
		private final long observedAt;

		private Patch(String patchId, int varbitValue, long observedAt)
		{
			this.patchId = patchId;
			this.varbitValue = varbitValue;
			this.observedAt = observedAt;
		}
	}
}
