package com.agamemnon.companion;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Holds the quest, diary and combat achievement block, and decides whether it
 * is worth sending.
 *
 * These three are almost static: a player finishes a quest now and then, and
 * nothing else in here moves for hours. The block is also large — around eight
 * hundred entries — so sending it on every varbit change would mean tens of
 * kilobytes a tick, which is exactly the kind of traffic that gets a plugin
 * rejected from the Plugin Hub.
 *
 * So the block is hashed and only sent when the hash moves. The hash is taken
 * over a canonical rendering with sorted keys, so an incidental reordering does
 * not read as a change.
 *
 * Two threads touch this: the block is built on the client thread, while the
 * sync thread reads it. One dedicated lock guards all of it.
 */
final class AchievementState
{
	private final Object lock = new Object();

	private Map<String, String> quests = Collections.emptyMap();
	private Map<String, Boolean> diaryTiers = Collections.emptyMap();
	private Map<String, Boolean> combatTasks = Collections.emptyMap();
	private Map<String, Integer> combatTotals = Collections.emptyMap();
	private Map<String, Integer> diaryVarps = Collections.emptyMap();
	private Map<String, Integer> questCounts = Collections.emptyMap();
	private int questPoints;
	private int combatLevel;
	private boolean membersWorld;

	private String hash;
	private String sentHash;

	/**
	 * Replaces the block. Returns true if it differs from what was last sent.
	 *
	 * Nothing is recorded until every part has been read: a half-built block
	 * would hash differently from the same account fully loaded, and would then
	 * be sent, stored, and immediately superseded.
	 */
	boolean record(
		Map<String, String> quests,
		Map<String, Boolean> diaryTiers,
		Map<String, Boolean> combatTasks,
		Map<String, Integer> combatTotals,
		Map<String, Integer> diaryVarps,
		Map<String, Integer> questCounts,
		int questPoints,
		int combatLevel,
		boolean membersWorld)
	{
		String computed = computeHash(
			quests, diaryTiers, combatTasks, combatTotals, diaryVarps, questCounts,
			questPoints, combatLevel, membersWorld);

		synchronized (lock)
		{
			this.quests = Collections.unmodifiableMap(new LinkedHashMap<>(quests));
			this.diaryTiers = Collections.unmodifiableMap(new LinkedHashMap<>(diaryTiers));
			this.combatTasks = Collections.unmodifiableMap(new LinkedHashMap<>(combatTasks));
			this.combatTotals = Collections.unmodifiableMap(new LinkedHashMap<>(combatTotals));
			this.diaryVarps = Collections.unmodifiableMap(new LinkedHashMap<>(diaryVarps));
			this.questCounts = Collections.unmodifiableMap(new LinkedHashMap<>(questCounts));
			this.questPoints = questPoints;
			this.combatLevel = combatLevel;
			this.membersWorld = membersWorld;
			this.hash = computed;

			return !computed.equals(sentHash);
		}
	}

	boolean hasPendingChanges()
	{
		synchronized (lock)
		{
			return hash != null && !hash.equals(sentHash);
		}
	}

	/**
	 * The block to send, or null if nothing has been read yet. The snapshot is
	 * what {@link #confirmSent} must be handed back — confirming a later read
	 * would mark unsent state as delivered.
	 */
	Snapshot snapshot()
	{
		synchronized (lock)
		{
			if (hash == null)
			{
				return null;
			}
			return new Snapshot(
				quests, diaryTiers, combatTasks, combatTotals, diaryVarps, questCounts,
				questPoints, combatLevel, membersWorld, hash);
		}
	}

	/** Called only once the server has acknowledged the snapshot. */
	void confirmSent(Snapshot snapshot)
	{
		synchronized (lock)
		{
			sentHash = snapshot.hash;
		}
	}

	/** Throws away everything, unsent. Used on logout and on account switch. */
	void clear()
	{
		synchronized (lock)
		{
			quests = Collections.emptyMap();
			diaryTiers = Collections.emptyMap();
			combatTasks = Collections.emptyMap();
			combatTotals = Collections.emptyMap();
			diaryVarps = Collections.emptyMap();
			questCounts = Collections.emptyMap();
			questPoints = 0;
			combatLevel = 0;
			membersWorld = false;
			hash = null;
			sentHash = null;
		}
	}

	/**
	 * SHA-256 over a canonical rendering: sections in a fixed order, keys sorted
	 * inside each. Two blocks that mean the same thing hash the same.
	 */
	private static String computeHash(
		Map<String, String> quests,
		Map<String, Boolean> diaryTiers,
		Map<String, Boolean> combatTasks,
		Map<String, Integer> combatTotals,
		Map<String, Integer> diaryVarps,
		Map<String, Integer> questCounts,
		int questPoints,
		int combatLevel,
		boolean membersWorld)
	{
		StringBuilder canonical = new StringBuilder();
		append(canonical, "quests", quests);
		append(canonical, "diaryTiers", diaryTiers);
		append(canonical, "combatTasks", combatTasks);
		append(canonical, "combatTotals", combatTotals);
		append(canonical, "diaryVarps", diaryVarps);
		append(canonical, "questCounts", questCounts);
		canonical.append("questPoints=").append(questPoints).append(';');
		canonical.append("combatLevel=").append(combatLevel).append(';');
		canonical.append("membersWorld=").append(membersWorld).append(';');

		try
		{
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] bytes = digest.digest(canonical.toString().getBytes(StandardCharsets.UTF_8));

			StringBuilder hex = new StringBuilder(bytes.length * 2);
			for (byte b : bytes)
			{
				hex.append(Character.forDigit((b >> 4) & 0xF, 16));
				hex.append(Character.forDigit(b & 0xF, 16));
			}
			return hex.toString();
		}
		catch (NoSuchAlgorithmException e)
		{
			// SHA-256 is required of every Java platform; this cannot happen.
			throw new IllegalStateException("SHA-256 unavailable", e);
		}
	}

	private static void append(StringBuilder out, String section, Map<String, ?> values)
	{
		out.append(section).append('{');
		for (Map.Entry<String, ?> entry : new TreeMap<String, Object>(values).entrySet())
		{
			out.append(entry.getKey()).append('=').append(entry.getValue()).append(';');
		}
		out.append('}');
	}

	static final class Snapshot
	{
		final Map<String, String> quests;
		final Map<String, Boolean> diaryTiers;
		final Map<String, Boolean> combatTasks;
		final Map<String, Integer> combatTotals;
		final Map<String, Integer> diaryVarps;
		final Map<String, Integer> questCounts;
		final int questPoints;
		final int combatLevel;
		final boolean membersWorld;
		final String hash;

		private Snapshot(
			Map<String, String> quests,
			Map<String, Boolean> diaryTiers,
			Map<String, Boolean> combatTasks,
			Map<String, Integer> combatTotals,
			Map<String, Integer> diaryVarps,
			Map<String, Integer> questCounts,
			int questPoints,
			int combatLevel,
			boolean membersWorld,
			String hash)
		{
			this.quests = quests;
			this.diaryTiers = diaryTiers;
			this.combatTasks = combatTasks;
			this.combatTotals = combatTotals;
			this.diaryVarps = diaryVarps;
			this.questCounts = questCounts;
			this.questPoints = questPoints;
			this.combatLevel = combatLevel;
			this.membersWorld = membersWorld;
			this.hash = hash;
		}
	}
}
