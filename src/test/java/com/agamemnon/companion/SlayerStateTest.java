package com.agamemnon.companion;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SlayerStateTest
{
	private static final int ABYSSAL_DEMONS = 42;
	private static final int GARGOYLES = 43;
	private static final int CATACOMBS = 7;
	private static final int POINTS = 1_250;
	private static final int STREAK = 41;

	/** Records a task, defaulting everything but the monster and the count. */
	private static boolean record(SlayerState state, int monsterId, int remaining)
	{
		return state.record(monsterId, remaining, CATACOMBS, POINTS, STREAK);
	}

	@Test
	public void theFirstReadingIsABaselineNotAnAssignment()
	{
		SlayerState state = new SlayerState();

		// Logging in mid-task: the original size was never observed, so
		// claiming 87 were assigned would be a fabrication.
		assertFalse(record(state, ABYSSAL_DEMONS, 87));
		assertNull(state.snapshot().amountAssigned);
		assertTrue(state.hasPendingChanges());
	}

	@Test
	public void countingDownIsNotANewTask()
	{
		SlayerState state = new SlayerState();
		record(state, ABYSSAL_DEMONS, 134);

		assertFalse(record(state, ABYSSAL_DEMONS, 133));
		assertFalse(record(state, ABYSSAL_DEMONS, 90));
		assertEquals(90, state.snapshot().amountRemaining);
	}

	@Test
	public void aDifferentMonsterIsANewTask()
	{
		SlayerState state = new SlayerState();
		record(state, ABYSSAL_DEMONS, 134);

		assertTrue(record(state, GARGOYLES, 180));
		assertEquals(Integer.valueOf(180), state.snapshot().amountAssigned);
	}

	@Test
	public void theSameMonsterAgainIsStillANewTask()
	{
		// A slayer master will hand out the same monster twice running. The
		// count going up is the only thing that separates the two tasks.
		SlayerState state = new SlayerState();
		record(state, ABYSSAL_DEMONS, 134);
		record(state, ABYSSAL_DEMONS, 0);

		assertTrue(record(state, ABYSSAL_DEMONS, 120));
		assertEquals(Integer.valueOf(120), state.snapshot().amountAssigned);
	}

	@Test
	public void anyIncreaseCountsAsAnAssignment()
	{
		SlayerState state = new SlayerState();
		record(state, ABYSSAL_DEMONS, 3);

		// Kills only ever drive the count down.
		assertTrue(record(state, ABYSSAL_DEMONS, 4));
	}

	@Test
	public void anUnchangedReadingChangesNothing()
	{
		SlayerState state = new SlayerState();
		record(state, ABYSSAL_DEMONS, 134);
		state.confirmSent(state.snapshot());

		assertFalse(record(state, ABYSSAL_DEMONS, 134));
		assertFalse(state.hasPendingChanges());
	}

	@Test
	public void nothingIsPendingWithoutATask()
	{
		SlayerState state = new SlayerState();
		record(state, SlayerState.NO_TASK, 0);

		// The varps read zero when no task is assigned; that is not news.
		assertFalse(state.hasPendingChanges());
	}

	@Test
	public void anEmptySlotIsNeverANewTask()
	{
		SlayerState state = new SlayerState();
		record(state, ABYSSAL_DEMONS, 134);

		assertFalse(record(state, SlayerState.NO_TASK, 0));
	}

	@Test
	public void confirmingClearsThePendingFlag()
	{
		SlayerState state = new SlayerState();
		record(state, ABYSSAL_DEMONS, 134);

		state.confirmSent(state.snapshot());
		assertFalse(state.hasPendingChanges());
	}

	@Test
	public void aKillDuringTheRequestKeepsTheStatePending()
	{
		SlayerState state = new SlayerState();
		record(state, ABYSSAL_DEMONS, 134);

		SlayerState.Snapshot sent = state.snapshot();
		record(state, ABYSSAL_DEMONS, 133);
		state.confirmSent(sent);

		// The newer count still has to go out.
		assertTrue(state.hasPendingChanges());
		assertEquals(133, state.snapshot().amountRemaining);
	}

	@Test
	public void pointsAndStreakAreCarried()
	{
		SlayerState state = new SlayerState();
		state.record(ABYSSAL_DEMONS, 134, CATACOMBS, 1_300, 42);

		SlayerState.Snapshot snapshot = state.snapshot();
		assertEquals(1_300, snapshot.slayerPoints);
		assertEquals(42, snapshot.taskStreak);
		assertEquals(CATACOMBS, snapshot.locationId);
	}

	@Test
	public void aPointsChangeAloneStillNeedsSending()
	{
		SlayerState state = new SlayerState();
		record(state, ABYSSAL_DEMONS, 134);
		state.confirmSent(state.snapshot());

		// Finishing a task pays points without the count moving.
		assertFalse(state.record(ABYSSAL_DEMONS, 134, CATACOMBS, 1_300, STREAK));
		assertTrue(state.hasPendingChanges());
	}

	@Test
	public void clearForgetsEverything()
	{
		SlayerState state = new SlayerState();
		record(state, ABYSSAL_DEMONS, 134);

		state.clear();

		assertFalse(state.hasPendingChanges());
		assertEquals(SlayerState.NO_TASK, state.snapshot().monsterId);
		assertNull(state.snapshot().amountAssigned);
	}

	@Test
	public void clearMakesTheNextReadingABaselineAgain()
	{
		SlayerState state = new SlayerState();
		record(state, ABYSSAL_DEMONS, 134);
		state.clear();

		// After an account switch the plugin is watching a stranger's task
		// mid-flight, so the size is unknown again.
		assertFalse(record(state, GARGOYLES, 90));
		assertNull(state.snapshot().amountAssigned);
	}
}
