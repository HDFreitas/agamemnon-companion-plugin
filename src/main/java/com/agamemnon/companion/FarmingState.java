package com.agamemnon.companion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Remembers what each farming patch looked like when it was last seen, and
 * works out what still needs sending.
 *
 * Two threads touch this: {@code record} runs on the client thread from
 * {@code onGameTick}, while {@code snapshot} and {@code confirmSent} run on the
 * executor thread doing the sync. One dedicated lock guards all of it.
 *
 * The dedupe is the whole point. A player standing in a farming region passes
 * through here every game tick, roughly a hundred times a minute, and the patch
 * varbits almost never move. Sending on every tick would be a hundred requests
 * a minute carrying identical data, which is the sort of volume that gets a
 * plugin thrown off the Plugin Hub.
 */
final class FarmingState
{
	/** What the game said about a patch, and when it said it. */
	static final class Observation
	{
		final String patchId;
		final int varbitValue;
		final long observedAt;

		Observation(String patchId, int varbitValue, long observedAt)
		{
			this.patchId = patchId;
			this.varbitValue = varbitValue;
			this.observedAt = observedAt;
		}
	}

	private final Object lock = new Object();

	/** Everything seen this session, by patch id. Insertion ordered for tests. */
	private final Map<String, Observation> current = new LinkedHashMap<>();

	/** The subset not yet acknowledged by the server. */
	private final Map<String, Observation> pending = new LinkedHashMap<>();

	/**
	 * Records a reading.
	 *
	 * Only a change is news. An unchanged patch is not re-sent and its
	 * {@code observedAt} is deliberately left alone: the server extrapolates
	 * from when the state was first seen, and refreshing the timestamp on every
	 * tick would keep resetting that clock and hold the harvest estimate
	 * permanently in the future.
	 *
	 * @return true if this reading was new
	 */
	boolean record(String patchId, int varbitValue, long observedAt)
	{
		synchronized (lock)
		{
			Observation known = current.get(patchId);
			if (known != null && known.varbitValue == varbitValue)
			{
				return false;
			}

			Observation observation = new Observation(patchId, varbitValue, observedAt);
			current.put(patchId, observation);
			pending.put(patchId, observation);
			return true;
		}
	}

	boolean hasPendingChanges()
	{
		synchronized (lock)
		{
			return !pending.isEmpty();
		}
	}

	/**
	 * The observations waiting to go out. The returned list is what
	 * {@link #confirmSent} must be handed back — confirming against a later
	 * read would drop anything seen while the request was in flight.
	 */
	List<Observation> snapshot()
	{
		synchronized (lock)
		{
			return Collections.unmodifiableList(new ArrayList<>(pending.values()));
		}
	}

	/** Called only once the server has acknowledged the snapshot. */
	void confirmSent(List<Observation> sent)
	{
		synchronized (lock)
		{
			for (Observation observation : sent)
			{
				Observation latest = pending.get(observation.patchId);
				// A patch that moved again while the request was on the wire
				// stays pending, carrying the newer value.
				if (latest == observation)
				{
					pending.remove(observation.patchId);
				}
			}
		}
	}

	/** Throws away everything, unsent. Used on logout and on account switch. */
	void clear()
	{
		synchronized (lock)
		{
			current.clear();
			pending.clear();
		}
	}
}
