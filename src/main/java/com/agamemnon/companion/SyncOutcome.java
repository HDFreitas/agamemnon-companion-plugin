package com.agamemnon.companion;

/** What came back from a sync attempt. */
enum SyncOutcome
{
	/** The server stored the payload. Only now is the snapshot confirmed. */
	SUCCESS,

	/**
	 * The token is wrong, revoked, or bound to a different account. Retrying
	 * cannot fix it, so syncing pauses until the user changes the setting.
	 */
	AUTH_REJECTED,

	/** Network trouble or a server-side error. Worth retrying, with backoff. */
	TRANSIENT_FAILURE
}
