package com.agamemnon.companion;

import java.util.concurrent.TimeUnit;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AgamemnonCompanionPluginTest
{
	/** Any positive value works; nothing here depends on it being a real one. */
	private static final long ACCOUNT = 1234567890123456789L;
	private static final String SESSION = "3f2504e0-4f89-11d3-9a0c-0305e82c3301";

	/**
	 * Regression: the shutdown flush used to be gated on there being unsent XP.
	 * Toggling the plugin off right after a clean sync therefore sent nothing,
	 * and the session was left open on the server forever.
	 */
	@Test
	public void closesTheSessionOnShutdownEvenWithNothingPending()
	{
		assertTrue(AgamemnonCompanionPlugin.shouldFlushOnShutdown(
			true, true, ACCOUNT, SESSION));
	}

	@Test
	public void sendsNothingOnShutdownWhenThereIsNoSessionToClose()
	{
		// Never logged in, so there is no session and no account to attribute
		// anything to.
		assertFalse(AgamemnonCompanionPlugin.shouldFlushOnShutdown(
			true, true, -1L, null));
		assertFalse(AgamemnonCompanionPlugin.shouldFlushOnShutdown(
			true, true, ACCOUNT, null));
		assertFalse(AgamemnonCompanionPlugin.shouldFlushOnShutdown(
			true, true, -1L, SESSION));
	}

	@Test
	public void sendsNothingOnShutdownWhenSyncingIsOff()
	{
		// The user never opted in; shutting down must not be a way to leak one
		// last payload.
		assertFalse(AgamemnonCompanionPlugin.shouldFlushOnShutdown(
			true, false, ACCOUNT, SESSION));
	}

	@Test
	public void sendsNothingOnShutdownWhenAlreadyInactive()
	{
		assertFalse(AgamemnonCompanionPlugin.shouldFlushOnShutdown(
			false, true, ACCOUNT, SESSION));
	}

	@Test
	public void firstFailureWaitsTheBaseDelay()
	{
		assertEquals(TimeUnit.SECONDS.toMillis(30), AgamemnonCompanionPlugin.backoffMillis(1));
	}

	@Test
	public void backoffGrowsWithConsecutiveFailures()
	{
		long previous = AgamemnonCompanionPlugin.backoffMillis(1);
		for (int failures = 2; failures <= 6; failures++)
		{
			long current = AgamemnonCompanionPlugin.backoffMillis(failures);
			assertTrue("backoff should grow at " + failures, current > previous);
			previous = current;
		}
	}

	@Test
	public void backoffIsCapped()
	{
		// A server that stays down must not push the retry interval to days.
		long cap = TimeUnit.MINUTES.toMillis(30);
		assertEquals(cap, AgamemnonCompanionPlugin.backoffMillis(50));
		assertEquals(cap, AgamemnonCompanionPlugin.backoffMillis(Integer.MAX_VALUE));
	}

	@Test
	public void backoffIsNeverZero()
	{
		// Zero would mean retrying flat out on every scheduled cycle.
		assertTrue(AgamemnonCompanionPlugin.backoffMillis(0) > 0);
		assertTrue(AgamemnonCompanionPlugin.backoffMillis(-5) > 0);
	}

	@Test
	public void reconnectsAfterLogoutOnTheSameAccount()
	{
		assertTrue(AgamemnonCompanionPlugin.shouldReconnectSession(
			ACCOUNT, ACCOUNT, SESSION, false));
	}

	@Test
	public void doesNotReconnectWhileAlreadyLoggedIn()
	{
		assertFalse(AgamemnonCompanionPlugin.shouldReconnectSession(
			ACCOUNT, ACCOUNT, SESSION, true));
	}

	@Test
	public void doesNotReconnectBeforeTheFirstSessionExists()
	{
		assertFalse(AgamemnonCompanionPlugin.shouldReconnectSession(
			ACCOUNT, ACCOUNT, null, false));
	}

	@Test
	public void doesNotReconnectOnAccountSwitch()
	{
		assertFalse(AgamemnonCompanionPlugin.shouldReconnectSession(
			ACCOUNT, ACCOUNT + 1, SESSION, false));
	}
}
