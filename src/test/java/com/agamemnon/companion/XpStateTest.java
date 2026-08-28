package com.agamemnon.companion;

import java.util.Map;
import net.runelite.api.Skill;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class XpStateTest
{
	@Test
	public void tracksEveryRealSkill()
	{
		// 24 constants in net.runelite.api.Skill 1.12.36, ending at SAILING.
		assertEquals(24, Skill.values().length);
		assertEquals(Skill.values().length, XpState.TRACKED_SKILLS.size());
		assertTrue(XpState.TRACKED_SKILLS.contains(Skill.SAILING));
		assertFalse(XpState.TRACKED_SKILLS.stream()
			.anyMatch(skill -> "OVERALL".equals(skill.name())));
	}

	/**
	 * Pins down a trap worth knowing about: OVERALL is no longer an enum
	 * constant. It lingers as a deprecated static field holding null, so code
	 * that still reaches for it gets null rather than a Skill.
	 */
	@Test
	@SuppressWarnings("deprecation")
	public void overallIsANullStubRatherThanAConstant()
	{
		assertNull(Skill.OVERALL);
	}

	@Test
	public void firstSnapshotCarriesEverySkill()
	{
		XpState state = new XpState();
		state.record(Skill.ATTACK, 4_300_000);

		Map<String, Integer> changed = state.snapshot().getChangedSkills();

		assertEquals(XpState.TRACKED_SKILLS.size(), changed.size());
		assertEquals(Integer.valueOf(4_300_000), changed.get("ATTACK"));
		assertEquals(Integer.valueOf(0), changed.get("MINING"));
	}

	@Test
	public void laterSnapshotsCarryOnlyWhatMoved()
	{
		XpState state = new XpState();
		state.record(Skill.ATTACK, 1_000);
		state.confirmSent(state.snapshot());

		state.record(Skill.WOODCUTTING, 500);
		Map<String, Integer> changed = state.snapshot().getChangedSkills();

		assertEquals(1, changed.size());
		assertEquals(Integer.valueOf(500), changed.get("WOODCUTTING"));
	}

	/** Reads the skills off a "client" and marks the state fit to send. */
	private static XpState primed()
	{
		XpState state = new XpState();
		state.markPrimed();
		return state;
	}

	@Test
	public void nothingIsPendingBeforeTheSkillsHaveBeenRead()
	{
		XpState state = new XpState();

		// This is the login window: the account is known and the session is
		// open, but the stats packet has not landed. The array is all zeroes and
		// sendEverything is true, so without the primed gate a sync firing here
		// would report the account as having no XP at all.
		assertFalse(state.hasPendingChanges());
		assertFalse(state.isPrimed());
	}

	@Test
	public void primingOpensTheGate()
	{
		XpState state = new XpState();
		state.record(Skill.ATTACK, 4_300_000);
		state.markPrimed();

		assertTrue(state.isPrimed());
		assertTrue(state.hasPendingChanges());
	}

	@Test
	public void clearClosesTheGateAgain()
	{
		XpState state = primed();
		state.record(Skill.ATTACK, 1_000);

		// Switching accounts: the next account's skills have not been read yet,
		// so the zeroed array must not go out as that account's baseline.
		state.clear();

		assertFalse(state.isPrimed());
		assertFalse(state.hasPendingChanges());
	}

	@Test
	public void confirmedStateHasNothingPending()
	{
		XpState state = primed();
		state.record(Skill.ATTACK, 1_000);
		state.confirmSent(state.snapshot());

		assertFalse(state.hasPendingChanges());
		assertTrue(state.snapshot().getChangedSkills().isEmpty());
	}

	@Test
	public void xpEarnedWhileTheRequestIsInFlightIsNotLost()
	{
		XpState state = primed();
		state.record(Skill.ATTACK, 100);

		XpState.Snapshot sent = state.snapshot();
		// The player keeps training while the request is on the wire.
		state.record(Skill.ATTACK, 150);
		// The server acknowledges the older value.
		state.confirmSent(sent);

		assertTrue(state.hasPendingChanges());
		assertEquals(
			Integer.valueOf(150),
			state.snapshot().getChangedSkills().get("ATTACK"));
	}

	@Test
	public void aFailedSyncLeavesEverythingPending()
	{
		XpState state = primed();
		state.record(Skill.ATTACK, 1_000);

		// Request failed, so confirmSent is never called.
		state.snapshot();
		state.record(Skill.ATTACK, 1_200);

		// The whole accumulated state goes out again next cycle.
		assertTrue(state.hasPendingChanges());
		assertEquals(
			Integer.valueOf(1_200),
			state.snapshot().getChangedSkills().get("ATTACK"));
	}

	@Test
	public void aNullSkillIsIgnoredInsteadOfThrowing()
	{
		XpState state = new XpState();
		// This is what reaching for Skill.OVERALL actually hands over.
		state.record(null, 128_500_000);

		assertNull(state.snapshot().getChangedSkills().get("OVERALL"));
		assertEquals(0, state.snapshot().getTotalXp());
	}

	@Test
	public void totalXpSumsTheTrackedSkills()
	{
		XpState state = new XpState();
		state.record(Skill.ATTACK, 1_000);
		state.record(Skill.MINING, 2_500);

		assertEquals(3_500, state.snapshot().getTotalXp());
	}

	@Test
	public void totalXpSurvivesPastIntegerRange()
	{
		XpState state = new XpState();
		for (Skill skill : XpState.TRACKED_SKILLS)
		{
			state.record(skill, 200_000_000);
		}

		// 24 maxed skills is 4.8 billion, well past Integer.MAX_VALUE.
		assertEquals(200_000_000L * XpState.TRACKED_SKILLS.size(),
			state.snapshot().getTotalXp());
	}

	@Test
	public void clearDiscardsEverythingAndRebaselines()
	{
		XpState state = primed();
		state.record(Skill.ATTACK, 1_000);
		state.confirmSent(state.snapshot());

		state.clear();
		// The new account's skills are read before anything may be sent.
		state.record(Skill.ATTACK, 55);
		state.markPrimed();

		// Everything goes out again, as a fresh baseline for the new account.
		assertTrue(state.hasPendingChanges());
		Map<String, Integer> changed = state.snapshot().getChangedSkills();
		assertEquals(XpState.TRACKED_SKILLS.size(), changed.size());
		assertEquals(Integer.valueOf(55), changed.get("ATTACK"));
	}

	@Test
	public void snapshotIsIsolatedFromLaterWrites()
	{
		XpState state = new XpState();
		state.record(Skill.ATTACK, 100);

		XpState.Snapshot snapshot = state.snapshot();
		state.record(Skill.ATTACK, 999);

		assertEquals(Integer.valueOf(100), snapshot.getChangedSkills().get("ATTACK"));
	}
}
