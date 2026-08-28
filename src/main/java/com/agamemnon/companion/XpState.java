package com.agamemnon.companion;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.runelite.api.Skill;

/**
 * Holds XP per skill and works out what still needs sending.
 *
 * Two threads touch this. {@code record} is called from the client thread on
 * every {@code StatChanged}; {@code snapshot} and {@code confirmSent} run on the
 * executor thread that performs the sync. Every access goes through one
 * dedicated lock — a lock on the plugin instance itself would be visible to
 * RuneLite and to any other code holding a reference to it.
 *
 * The sync protocol sends absolute XP rather than deltas, which is what makes a
 * dropped request harmless: nothing is confirmed until the server says so, so
 * the next cycle simply resends the accumulated state.
 */
final class XpState
{
	/**
	 * The account total is not a skill and never becomes a skill row; it goes
	 * out as the payload's totalXp field instead.
	 *
	 * In runelite-api 1.12.36 there is nothing to filter: {@code Skill.OVERALL}
	 * is no longer an enum constant at all. It survives only as a deprecated
	 * static field holding {@code null}, kept for source compatibility, so
	 * {@code Skill.values()} is 24 real skills ending at SAILING. The filter
	 * stays as a guard in case a future release reintroduces it, and matches on
	 * the name so it keeps compiling either way.
	 */
	private static final String OVERALL = "OVERALL";

	/** Every skill the tracker records, in enum order. */
	static final List<Skill> TRACKED_SKILLS = Collections.unmodifiableList(
		Arrays.stream(Skill.values())
			.filter(skill -> !OVERALL.equals(skill.name()))
			.collect(Collectors.toList()));

	/** Indexed by ordinal so the hot path is an array read, not a string compare. */
	private static final boolean[] TRACKED = buildTrackedFlags();

	private static boolean[] buildTrackedFlags()
	{
		boolean[] flags = new boolean[Skill.values().length];
		for (Skill skill : TRACKED_SKILLS)
		{
			flags[skill.ordinal()] = true;
		}
		return flags;
	}

	private final Object lock = new Object();
	private final int[] current = new int[Skill.values().length];
	private final int[] lastSent = new int[Skill.values().length];

	/**
	 * True until a sync has been confirmed for this session, so the first
	 * payload carries every skill and the server gets a complete baseline.
	 */
	private boolean sendEverything = true;

	/**
	 * False until the real skills have been read off a logged-in client.
	 *
	 * Without this the zeroed array left by {@link #clear} is indistinguishable
	 * from an account with no XP, and since {@code sendEverything} starts true,
	 * a sync landing between login and the stats packet would ship 24 zeroes as
	 * though they were fact.
	 */
	private boolean primed;

	/** Called once the client has been confirmed to hold real skill data. */
	void markPrimed()
	{
		synchronized (lock)
		{
			primed = true;
		}
	}

	/**
	 * Marks the start of a new server session without discarding XP readings.
	 *
	 * The next sync carries every skill so the new session row gets a baseline
	 * even if nothing changed while the player was on the login screen.
	 */
	void beginSession()
	{
		synchronized (lock)
		{
			sendEverything = true;
		}
	}

	boolean isPrimed()
	{
		synchronized (lock)
		{
			return primed;
		}
	}

	void record(Skill skill, int xp)
	{
		// The null check is not paranoia: Skill.OVERALL is a static field whose
		// value is null, so anything still reaching for it arrives here as null
		// rather than as a constant.
		if (skill == null || !TRACKED[skill.ordinal()])
		{
			return;
		}

		synchronized (lock)
		{
			current[skill.ordinal()] = xp;
		}
	}

	/** Throws away all state, unsent. Used on logout and on account switch. */
	void clear()
	{
		synchronized (lock)
		{
			Arrays.fill(current, 0);
			Arrays.fill(lastSent, 0);
			sendEverything = true;
			primed = false;
		}
	}

	boolean hasPendingChanges()
	{
		synchronized (lock)
		{
			if (!primed)
			{
				return false;
			}

			if (sendEverything)
			{
				return true;
			}

			for (Skill skill : TRACKED_SKILLS)
			{
				if (current[skill.ordinal()] != lastSent[skill.ordinal()])
				{
					return true;
				}
			}
			return false;
		}
	}

	/**
	 * Copies the current state and lists the skills that have moved since the
	 * last confirmed send. The copy is what {@link #confirmSent} must be given
	 * back — confirming against a later read would silently discard any XP
	 * gained while the request was in flight.
	 */
	Snapshot snapshot()
	{
		synchronized (lock)
		{
			Map<String, Integer> changed = new LinkedHashMap<>();
			long total = 0;

			for (Skill skill : TRACKED_SKILLS)
			{
				int xp = current[skill.ordinal()];
				total += xp;

				if (sendEverything || xp != lastSent[skill.ordinal()])
				{
					changed.put(skill.name(), xp);
				}
			}

			return new Snapshot(Arrays.copyOf(current, current.length), changed, total);
		}
	}

	/** Called only once the server has acknowledged the snapshot. */
	void confirmSent(Snapshot snapshot)
	{
		synchronized (lock)
		{
			System.arraycopy(snapshot.values, 0, lastSent, 0, lastSent.length);
			sendEverything = false;
		}
	}

	static final class Snapshot
	{
		private final int[] values;
		private final Map<String, Integer> changedSkills;
		private final long totalXp;

		private Snapshot(int[] values, Map<String, Integer> changedSkills, long totalXp)
		{
			this.values = values;
			this.changedSkills = Collections.unmodifiableMap(changedSkills);
			this.totalXp = totalXp;
		}

		Map<String, Integer> getChangedSkills()
		{
			return changedSkills;
		}

		long getTotalXp()
		{
			return totalXp;
		}
	}
}
