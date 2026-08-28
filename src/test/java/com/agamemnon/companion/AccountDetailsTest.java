package com.agamemnon.companion;

import java.util.Collections;
import java.util.EnumSet;
import net.runelite.api.WorldType;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AccountDetailsTest
{
	@Test
	public void flagsWorldsWithArtificialXp()
	{
		// Leagues reports as SEASONAL; there is no LEAGUE constant in WorldType.
		assertTrue(AccountDetails.isArtificialWorld(EnumSet.of(WorldType.SEASONAL)));
		assertTrue(AccountDetails.isArtificialWorld(EnumSet.of(WorldType.DEADMAN)));
		assertTrue(AccountDetails.isArtificialWorld(EnumSet.of(WorldType.BETA_WORLD)));
		assertTrue(AccountDetails.isArtificialWorld(EnumSet.of(WorldType.TOURNAMENT_WORLD)));
	}

	@Test
	public void flagsASetWhereOnlyOneMemberIsArtificial()
	{
		assertTrue(AccountDetails.isArtificialWorld(
			EnumSet.of(WorldType.MEMBERS, WorldType.SEASONAL)));
	}

	@Test
	public void leavesOrdinaryWorldsAlone()
	{
		assertFalse(AccountDetails.isArtificialWorld(EnumSet.of(WorldType.MEMBERS)));
		assertFalse(AccountDetails.isArtificialWorld(
			EnumSet.of(WorldType.MEMBERS, WorldType.HIGH_RISK, WorldType.PVP)));
		assertFalse(AccountDetails.isArtificialWorld(Collections.emptySet()));
		assertFalse(AccountDetails.isArtificialWorld(null));
	}

	@Test
	public void describesTheWholeWorldTypeSet()
	{
		// getWorldType() returns a set, so flattening to a single name would
		// throw information away.
		assertEquals("MEMBERS", AccountDetails.describeWorldTypes(
			EnumSet.of(WorldType.MEMBERS)));
		assertEquals("MEMBERS,SEASONAL", AccountDetails.describeWorldTypes(
			EnumSet.of(WorldType.MEMBERS, WorldType.SEASONAL)));
		assertEquals("", AccountDetails.describeWorldTypes(Collections.emptySet()));
		assertEquals("", AccountDetails.describeWorldTypes(null));
	}

	@Test
	public void namesTheKnownAccountTypes()
	{
		assertEquals("NORMAL", AccountDetails.describeAccountType(0));
		assertEquals("IRONMAN", AccountDetails.describeAccountType(1));
		assertEquals("ULTIMATE_IRONMAN", AccountDetails.describeAccountType(2));
		assertEquals("HARDCORE_IRONMAN", AccountDetails.describeAccountType(3));
		assertEquals("GROUP_IRONMAN", AccountDetails.describeAccountType(4));
		assertEquals("HARDCORE_GROUP_IRONMAN", AccountDetails.describeAccountType(5));
		assertEquals("UNRANKED_GROUP_IRONMAN", AccountDetails.describeAccountType(6));
	}

	@Test
	public void passesUnknownAccountTypesThroughInsteadOfGuessing()
	{
		// A value added by a future update should land in the data intact
		// rather than being mislabelled as NORMAL.
		assertEquals("UNKNOWN_7", AccountDetails.describeAccountType(7));
		assertEquals("UNKNOWN_-1", AccountDetails.describeAccountType(-1));
	}
}
