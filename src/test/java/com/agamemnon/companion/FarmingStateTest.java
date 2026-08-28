package com.agamemnon.companion;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FarmingStateTest
{
	private static final String HERB = "FALADOR_2";
	private static final String TREE = "FALADOR_4";

	private static final long T0 = 1_700_000_000_000L;

	@Test
	public void theFirstSightingOfAPatchIsNews()
	{
		FarmingState state = new FarmingState();

		assertTrue(state.record(HERB, 32, T0));
		assertTrue(state.hasPendingChanges());
		assertEquals(1, state.snapshot().size());
	}

	/**
	 * The reason this class exists. A player standing in a farming region comes
	 * through here every game tick, and the varbits almost never move.
	 */
	@Test
	public void anUnchangedPatchIsNotResent()
	{
		FarmingState state = new FarmingState();
		state.record(HERB, 32, T0);
		state.confirmSent(state.snapshot());

		for (int tick = 1; tick <= 100; tick++)
		{
			assertFalse(state.record(HERB, 32, T0 + tick * 600L));
		}

		assertFalse(state.hasPendingChanges());
	}

	/**
	 * The server extrapolates growth from when a state was first seen. Bumping
	 * the timestamp on every tick would keep resetting that clock and hold the
	 * harvest estimate permanently a stage behind.
	 */
	@Test
	public void anUnchangedPatchKeepsItsOriginalTimestamp()
	{
		FarmingState state = new FarmingState();
		state.record(HERB, 32, T0);
		state.record(HERB, 32, T0 + 3_600_000L);

		assertEquals(T0, state.snapshot().get(0).observedAt);
	}

	@Test
	public void aChangedVarbitIsNews()
	{
		FarmingState state = new FarmingState();
		state.record(HERB, 32, T0);
		state.confirmSent(state.snapshot());

		assertTrue(state.record(HERB, 33, T0 + 1_200_000L));
		assertEquals(33, state.snapshot().get(0).varbitValue);
		assertEquals(T0 + 1_200_000L, state.snapshot().get(0).observedAt);
	}

	@Test
	public void patchesAreTrackedIndependently()
	{
		FarmingState state = new FarmingState();
		state.record(HERB, 32, T0);
		state.record(TREE, 48, T0);

		assertEquals(2, state.snapshot().size());

		state.confirmSent(state.snapshot());
		assertTrue(state.record(HERB, 33, T0 + 1));
		assertEquals(1, state.snapshot().size());
		assertEquals(HERB, state.snapshot().get(0).patchId);
	}

	@Test
	public void confirmingClearsThePending()
	{
		FarmingState state = new FarmingState();
		state.record(HERB, 32, T0);

		state.confirmSent(state.snapshot());

		assertFalse(state.hasPendingChanges());
		assertTrue(state.snapshot().isEmpty());
	}

	@Test
	public void aFailedSyncLeavesEverythingPending()
	{
		FarmingState state = new FarmingState();
		state.record(HERB, 32, T0);

		// Request failed, so confirmSent is never called.
		state.snapshot();

		assertTrue(state.hasPendingChanges());
	}

	@Test
	public void aPatchThatMovedDuringTheRequestStaysPending()
	{
		FarmingState state = new FarmingState();
		state.record(HERB, 32, T0);

		List<FarmingState.Observation> sent = state.snapshot();
		// The herb grew while the request was on the wire.
		state.record(HERB, 33, T0 + 1_200_000L);
		state.confirmSent(sent);

		assertTrue(state.hasPendingChanges());
		assertEquals(33, state.snapshot().get(0).varbitValue);
	}

	@Test
	public void confirmingDoesNotDropAnUnrelatedPatch()
	{
		FarmingState state = new FarmingState();
		state.record(HERB, 32, T0);

		List<FarmingState.Observation> sent = state.snapshot();
		state.record(TREE, 48, T0 + 600L);
		state.confirmSent(sent);

		assertEquals(1, state.snapshot().size());
		assertEquals(TREE, state.snapshot().get(0).patchId);
	}

	@Test
	public void clearForgetsEverything()
	{
		FarmingState state = new FarmingState();
		state.record(HERB, 32, T0);

		state.clear();

		assertFalse(state.hasPendingChanges());
		// And the patch is news again, because this is a different account.
		assertTrue(state.record(HERB, 32, T0 + 1));
	}

	@Test
	public void aSnapshotIsIsolatedFromLaterWrites()
	{
		FarmingState state = new FarmingState();
		state.record(HERB, 32, T0);

		List<FarmingState.Observation> snapshot = state.snapshot();
		state.record(HERB, 99, T0 + 1);

		assertEquals(32, snapshot.get(0).varbitValue);
	}

	@Test
	public void anEmptyStateHasNothingToSend()
	{
		FarmingState state = new FarmingState();

		assertFalse(state.hasPendingChanges());
		assertTrue(state.snapshot().isEmpty());
	}
}
