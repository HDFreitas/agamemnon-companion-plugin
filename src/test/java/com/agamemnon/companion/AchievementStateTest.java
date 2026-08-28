package com.agamemnon.companion;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AchievementStateTest
{
	private static Map<String, String> quests(String... pairs)
	{
		Map<String, String> map = new LinkedHashMap<>();
		for (int i = 0; i < pairs.length; i += 2)
		{
			map.put(pairs[i], pairs[i + 1]);
		}
		return map;
	}

	private static Map<String, Boolean> flags(String name, boolean value)
	{
		Map<String, Boolean> map = new LinkedHashMap<>();
		map.put(name, value);
		return map;
	}

	private static Map<String, Integer> numbers(String name, int value)
	{
		Map<String, Integer> map = new LinkedHashMap<>();
		map.put(name, value);
		return map;
	}

	/** Records a block, defaulting everything but the quests. */
	private static boolean record(AchievementState state, Map<String, String> q)
	{
		return state.record(
			q,
			flags("ARDOUGNE_EASY", true),
			flags("VORKATH_KILLCOUNT_1", false),
			numbers("VORKATH", 3),
			numbers("ACHIEVEMENT_DIARY", 12_345),
			numbers("QUESTS_COMPLETED_COUNT", 41),
			1,
			3,
			false);
	}

	@Test
	public void aFirstBlockIsWorthSending()
	{
		AchievementState state = new AchievementState();

		assertTrue(record(state, quests("COOKS_ASSISTANT", "FINISHED")));
		assertTrue(state.hasPendingChanges());
	}

	@Test
	public void nothingIsPendingBeforeAnythingIsRead()
	{
		AchievementState state = new AchievementState();

		assertFalse(state.hasPendingChanges());
		assertNull(state.snapshot());
	}

	/**
	 * The reason the hash exists. The block is ~25 KB and barely moves; without
	 * this it would be resent on every login and every varbit change.
	 */
	@Test
	public void anUnchangedBlockIsNotResent()
	{
		AchievementState state = new AchievementState();
		record(state, quests("COOKS_ASSISTANT", "FINISHED"));
		state.confirmSent(state.snapshot());

		for (int i = 0; i < 50; i++)
		{
			assertFalse(record(state, quests("COOKS_ASSISTANT", "FINISHED")));
		}
		assertFalse(state.hasPendingChanges());
	}

	@Test
	public void aFinishedQuestIsAChange()
	{
		AchievementState state = new AchievementState();
		record(state, quests("COOKS_ASSISTANT", "IN_PROGRESS"));
		state.confirmSent(state.snapshot());

		assertTrue(record(state, quests("COOKS_ASSISTANT", "FINISHED")));
	}

	@Test
	public void aCombatAchievementIsAChange()
	{
		AchievementState state = new AchievementState();
		Map<String, String> q = quests("COOKS_ASSISTANT", "FINISHED");
		record(state, q);
		state.confirmSent(state.snapshot());

		assertTrue(state.record(
			q,
			flags("ARDOUGNE_EASY", true),
			flags("VORKATH_KILLCOUNT_1", true),
			numbers("VORKATH", 4),
			numbers("ACHIEVEMENT_DIARY", 12_345),
			numbers("QUESTS_COMPLETED_COUNT", 41),
			1,
			3,
			false));
	}

	@Test
	public void aRawDiaryVarpIsAChange()
	{
		AchievementState state = new AchievementState();
		Map<String, String> q = quests("COOKS_ASSISTANT", "FINISHED");
		record(state, q);
		state.confirmSent(state.snapshot());

		// One diary task ticked. We cannot say which, but we must not miss it.
		assertTrue(state.record(
			q,
			flags("ARDOUGNE_EASY", true),
			flags("VORKATH_KILLCOUNT_1", false),
			numbers("VORKATH", 3),
			numbers("ACHIEVEMENT_DIARY", 12_346),
			numbers("QUESTS_COMPLETED_COUNT", 41),
			1,
			3,
			false));
	}

	/** Key order is an implementation detail of whichever map was used. */
	@Test
	public void reorderingKeysIsNotAChange()
	{
		AchievementState state = new AchievementState();
		record(state, quests("COOKS_ASSISTANT", "FINISHED", "DRAGON_SLAYER_I", "NOT_STARTED"));
		state.confirmSent(state.snapshot());

		assertFalse(record(state,
			quests("DRAGON_SLAYER_I", "NOT_STARTED", "COOKS_ASSISTANT", "FINISHED")));
	}

	@Test
	public void theHashIsSixtyFourHexCharacters()
	{
		AchievementState state = new AchievementState();
		record(state, quests("COOKS_ASSISTANT", "FINISHED"));

		assertTrue(state.snapshot().hash.matches("[0-9a-f]{64}"));
	}

	@Test
	public void differentBlocksHashDifferently()
	{
		AchievementState a = new AchievementState();
		AchievementState b = new AchievementState();
		record(a, quests("COOKS_ASSISTANT", "FINISHED"));
		record(b, quests("COOKS_ASSISTANT", "NOT_STARTED"));

		assertNotEquals(a.snapshot().hash, b.snapshot().hash);
	}

	@Test
	public void confirmingClearsThePending()
	{
		AchievementState state = new AchievementState();
		record(state, quests("COOKS_ASSISTANT", "FINISHED"));

		state.confirmSent(state.snapshot());

		assertFalse(state.hasPendingChanges());
	}

	@Test
	public void aFailedSyncLeavesTheBlockPending()
	{
		AchievementState state = new AchievementState();
		record(state, quests("COOKS_ASSISTANT", "FINISHED"));

		// Request failed, so confirmSent is never called.
		state.snapshot();

		assertTrue(state.hasPendingChanges());
	}

	@Test
	public void aChangeDuringTheRequestKeepsTheStatePending()
	{
		AchievementState state = new AchievementState();
		record(state, quests("COOKS_ASSISTANT", "IN_PROGRESS"));

		AchievementState.Snapshot sent = state.snapshot();
		record(state, quests("COOKS_ASSISTANT", "FINISHED"));
		state.confirmSent(sent);

		assertTrue(state.hasPendingChanges());
		assertEquals("FINISHED", state.snapshot().quests.get("COOKS_ASSISTANT"));
	}

	@Test
	public void clearForgetsEverything()
	{
		AchievementState state = new AchievementState();
		record(state, quests("COOKS_ASSISTANT", "FINISHED"));
		state.confirmSent(state.snapshot());

		state.clear();

		assertFalse(state.hasPendingChanges());
		assertNull(state.snapshot());
		// The next account's identical block is still news, because nothing has
		// been sent for that account.
		assertTrue(record(state, quests("COOKS_ASSISTANT", "FINISHED")));
	}

	@Test
	public void aSnapshotIsIsolatedFromLaterWrites()
	{
		AchievementState state = new AchievementState();
		record(state, quests("COOKS_ASSISTANT", "IN_PROGRESS"));

		AchievementState.Snapshot snapshot = state.snapshot();
		record(state, quests("COOKS_ASSISTANT", "FINISHED"));

		assertEquals("IN_PROGRESS", snapshot.quests.get("COOKS_ASSISTANT"));
	}

	@Test
	public void theSnapshotCannotBeMutatedByItsCaller()
	{
		AchievementState state = new AchievementState();
		record(state, quests("COOKS_ASSISTANT", "FINISHED"));

		try
		{
			state.snapshot().quests.put("DRAGON_SLAYER_I", "FINISHED");
			throw new AssertionError("the snapshot should be unmodifiable");
		}
		catch (UnsupportedOperationException expected)
		{
			// The block goes to another thread; it must not be edited in flight.
		}
	}

	@Test
	public void anEmptyBlockStillHashes()
	{
		AchievementState state = new AchievementState();

		assertTrue(state.record(
			Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(),
			Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(),
			0, 0, false));
		assertTrue(state.snapshot().hash.matches("[0-9a-f]{64}"));
	}
}