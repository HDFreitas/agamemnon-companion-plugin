package com.agamemnon.companion;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Holds the static quest-requirements catalog and decides whether it is worth
 * sending.
 *
 * Distinct from {@link AchievementState}: that block is the player's progress.
 * This one is Jagex's journal table and barely moves between client updates.
 * Hashing it means a login after an unchanged game build costs one request
 * that the server can skip, rather than rewriting ~40 KB every time.
 */
final class QuestCatalogState
{
	/** Bump when journal parsing changes so clients re-upload stale catalogs. */
	static final int PARSER_REVISION = 3;

	private final Object lock = new Object();

	private Map<String, QuestRequirements.Entry> entries = Collections.emptyMap();
	private String hash;
	private String sentHash;

	boolean record(Map<String, QuestRequirements.Entry> next)
	{
		String computed = computeHash(next);
		synchronized (lock)
		{
			this.entries = Collections.unmodifiableMap(new LinkedHashMap<>(next));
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

	Snapshot snapshot()
	{
		synchronized (lock)
		{
			if (hash == null)
			{
				return null;
			}
			return new Snapshot(entries, hash);
		}
	}

	void confirmSent(Snapshot snapshot)
	{
		synchronized (lock)
		{
			sentHash = snapshot.hash;
		}
	}

	void clear()
	{
		synchronized (lock)
		{
			entries = Collections.emptyMap();
			hash = null;
			sentHash = null;
		}
	}

	private static String computeHash(Map<String, QuestRequirements.Entry> entries)
	{
		StringBuilder canonical = new StringBuilder("questCatalog{v")
			.append(PARSER_REVISION)
			.append(';');
		for (Map.Entry<String, QuestRequirements.Entry> entry :
			new TreeMap<>(entries).entrySet())
		{
			QuestRequirements.Entry value = entry.getValue();
			canonical.append(entry.getKey()).append('=')
				.append(value.kind).append('/')
				.append(value.displayName).append('/')
				.append(value.members).append('/')
				.append(value.questPoints).append('/')
				.append(value.combatLevel).append('/')
				.append(value.boostable).append('/')
				.append(value.difficulty).append('/')
				.append(value.length).append('/');
			for (QuestRequirements.SkillReq skill : value.skills)
			{
				canonical.append(skill.skill).append(':').append(skill.level).append(',');
			}
			canonical.append('/');
			for (String quest : value.quests)
			{
				canonical.append(quest).append(',');
			}
			canonical.append(';');
		}
		canonical.append('}');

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
			throw new IllegalStateException("SHA-256 unavailable", e);
		}
	}

	static final class Snapshot
	{
		final Map<String, QuestRequirements.Entry> entries;
		final String hash;

		private Snapshot(Map<String, QuestRequirements.Entry> entries, String hash)
		{
			this.entries = entries;
			this.hash = hash;
		}
	}
}
