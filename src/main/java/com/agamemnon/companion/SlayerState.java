package com.agamemnon.companion;

/**
 * Tracks the current slayer task and works out when a genuinely new one has
 * been assigned.
 *
 * Written from the client thread on every varbit change and read from the
 * executor thread that syncs, so everything goes through one dedicated lock.
 */
final class SlayerState
{
	/** The game reports 0 for the task creature when no task is assigned. */
	static final int NO_TASK = 0;

	private final Object lock = new Object();

	private int monsterId;
	private int amountRemaining;
	private int locationId;
	private int slayerPoints;
	private int taskStreak;

	/**
	 * Null until the plugin actually watches a task being handed out. Starting
	 * up mid-task means the original size is simply unknown, and guessing it
	 * from the current count would report a fictional assignment.
	 */
	private Integer amountAssigned;

	/** False until the first reading, which establishes a baseline only. */
	private boolean primed;
	private boolean dirty;

	/**
	 * Records the current values.
	 *
	 * Returns true when this reading is a freshly assigned task, which the
	 * plugin uses to sync promptly rather than waiting for the next tick.
	 *
	 * A kill only ever drives the count down, so a count that goes **up** can
	 * only mean a new assignment — that is what separates two consecutive tasks
	 * for the same monster, which a slayer master will happily hand out.
	 */
	boolean record(int monsterId, int amountRemaining, int locationId, int slayerPoints, int taskStreak)
	{
		synchronized (lock)
		{
			boolean unchanged = primed
				&& monsterId == this.monsterId
				&& amountRemaining == this.amountRemaining
				&& locationId == this.locationId
				&& slayerPoints == this.slayerPoints
				&& taskStreak == this.taskStreak;

			if (unchanged)
			{
				return false;
			}

			boolean newTask = primed
				&& monsterId != NO_TASK
				&& (monsterId != this.monsterId || amountRemaining > this.amountRemaining);

			if (newTask)
			{
				amountAssigned = amountRemaining;
			}
			else if (!primed)
			{
				// First reading of the session. Whatever is on screen was
				// assigned before the plugin was watching.
				amountAssigned = null;
			}

			this.monsterId = monsterId;
			this.amountRemaining = amountRemaining;
			this.locationId = locationId;
			this.slayerPoints = slayerPoints;
			this.taskStreak = taskStreak;
			this.primed = true;
			this.dirty = true;

			return newTask;
		}
	}

	boolean hasPendingChanges()
	{
		synchronized (lock)
		{
			// Nothing to report until a task actually exists.
			return dirty && monsterId != NO_TASK;
		}
	}

	Snapshot snapshot()
	{
		synchronized (lock)
		{
			return new Snapshot(
				monsterId, amountRemaining, locationId,
				slayerPoints, taskStreak, amountAssigned);
		}
	}

	void confirmSent(Snapshot snapshot)
	{
		synchronized (lock)
		{
			// Only clear the flag if nothing moved while the request was in
			// flight; otherwise the newer values still need sending.
			if (snapshot.monsterId == monsterId
				&& snapshot.amountRemaining == amountRemaining
				&& snapshot.locationId == locationId
				&& snapshot.slayerPoints == slayerPoints
				&& snapshot.taskStreak == taskStreak)
			{
				dirty = false;
			}
		}
	}

	void clear()
	{
		synchronized (lock)
		{
			monsterId = 0;
			amountRemaining = 0;
			locationId = 0;
			slayerPoints = 0;
			taskStreak = 0;
			amountAssigned = null;
			primed = false;
			dirty = false;
		}
	}

	static final class Snapshot
	{
		final int monsterId;
		final int amountRemaining;
		final int locationId;
		final int slayerPoints;
		final int taskStreak;
		final Integer amountAssigned;

		private Snapshot(
			int monsterId, int amountRemaining, int locationId,
			int slayerPoints, int taskStreak, Integer amountAssigned)
		{
			this.monsterId = monsterId;
			this.amountRemaining = amountRemaining;
			this.locationId = locationId;
			this.slayerPoints = slayerPoints;
			this.taskStreak = taskStreak;
			this.amountAssigned = amountAssigned;
		}
	}
}
