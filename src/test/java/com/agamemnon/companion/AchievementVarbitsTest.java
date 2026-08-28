package com.agamemnon.companion;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Quest;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Checks the generated table against the constants it was generated from, so a
 * stale table or a bad rename is caught rather than shipped.
 */
public class AchievementVarbitsTest
{
	private static int idOf(Class<?> holder, String name) throws Exception
	{
		Field field = holder.getDeclaredField(name);
		field.setAccessible(true);
		return field.getInt(null);
	}

	@Test
	public void everyCombatTaskPointsAtTheVarbitItWasNamedFor() throws Exception
	{
		Class<?> varbits = Class.forName("net.runelite.api.gameval.VarbitID");

		for (AchievementVarbits.Entry entry : AchievementVarbits.COMBAT_TASKS)
		{
			// Only the shared prefix was stripped, so this reverses exactly.
			assertEquals(entry.name, idOf(varbits, "CA_TASK_" + entry.name), entry.id);
		}
	}

	/**
	 * CA_TASK_ is shared with the interface's own settings. Reporting
	 * CA_TASK_FILTER_COMPLETED — which filter the player picked in the UI — as
	 * a completed achievement would be a plain lie about their account.
	 */
	@Test
	public void interfaceSettingsAreNotReportedAsAchievements()
	{
		for (AchievementVarbits.Entry entry : AchievementVarbits.COMBAT_TASKS)
		{
			assertTrue(
				"interface setting leaked into the task table: " + entry.name,
				!entry.name.startsWith("FILTER_")
					&& !entry.name.equals("POPUP")
					&& !entry.name.equals("RECOMPLETION_NOTIFICATIONS"));
		}
	}

	@Test
	public void everyDiaryTierPointsAtTheVarbitItWasNamedFor() throws Exception
	{
		Class<?> varbits = Class.forName("net.runelite.api.gameval.VarbitID");

		for (AchievementVarbits.Entry entry : AchievementVarbits.DIARY_TIERS)
		{
			// ARDOUGNE_EASY came from ARDOUGNE_DIARY_EASY_COMPLETE.
			int split = entry.name.lastIndexOf('_');
			String original = entry.name.substring(0, split) + "_DIARY_"
				+ entry.name.substring(split + 1) + "_COMPLETE";
			assertEquals(entry.name, idOf(varbits, original), entry.id);
		}
	}

	@Test
	public void everyDiaryVarpPointsAtTheVarpItWasNamedFor() throws Exception
	{
		Class<?> varps = Class.forName("net.runelite.api.gameval.VarPlayerID");

		for (AchievementVarbits.Entry entry : AchievementVarbits.DIARY_VARPS)
		{
			assertEquals(entry.name, idOf(varps, entry.name), entry.id);
		}
	}

	@Test
	public void theTableIsTheExpectedSize()
	{
		// Guards against an extraction that silently produced nothing.
		assertEquals(471, AchievementVarbits.COMBAT_TASKS.length);
		assertEquals(77, AchievementVarbits.COMBAT_TOTALS.length);
		assertEquals(45, AchievementVarbits.DIARY_TIERS.length);
		assertEquals(10, AchievementVarbits.DIARY_VARPS.length);
		assertEquals(4, AchievementVarbits.QUEST_COUNTS.length);
		assertEquals(Quest.values().length, AchievementVarbits.QUEST_KINDS.length);
	}

	@Test
	public void namesAreUniqueWithinEachTable()
	{
		for (AchievementVarbits.Entry[] table : new AchievementVarbits.Entry[][]{
			AchievementVarbits.COMBAT_TASKS,
			AchievementVarbits.COMBAT_TOTALS,
			AchievementVarbits.DIARY_TIERS,
			AchievementVarbits.DIARY_VARPS,
			AchievementVarbits.QUEST_COUNTS,
		})
		{
			Set<String> names = new HashSet<>();
			for (AchievementVarbits.Entry entry : table)
			{
				assertTrue("duplicate " + entry.name, names.add(entry.name));
			}
		}

		Set<String> kinds = new HashSet<>();
		for (AchievementVarbits.KindEntry entry : AchievementVarbits.QUEST_KINDS)
		{
			assertTrue("duplicate " + entry.name, kinds.add(entry.name));
		}
	}

	@Test
	public void diaryTiersCoverTheFourDifficulties()
	{
		Set<String> tiers = new HashSet<>();
		for (AchievementVarbits.Entry entry : AchievementVarbits.DIARY_TIERS)
		{
			tiers.add(entry.name.substring(entry.name.lastIndexOf('_') + 1));
		}

		assertEquals(new HashSet<>(java.util.Arrays.asList(
			"EASY", "MEDIUM", "HARD", "ELITE")), tiers);
	}

	/**
	 * The game keeps its own tally, and it disagrees with counting the enum:
	 * RuneLite's Quest values mix miniquests in and the game does not count
	 * those, so a hand count reads high.
	 */
	@Test
	public void questCountsComeFromTheGameItself() throws Exception
	{
		Class<?> varbits = Class.forName("net.runelite.api.gameval.VarbitID");
		for (AchievementVarbits.Entry entry : AchievementVarbits.QUEST_COUNTS)
		{
			assertEquals(entry.name, idOf(varbits, entry.name), entry.id);
		}
	}

	@Test
	public void questStatesComeFromTheApiRatherThanATable()
	{
		// Quest.getState(client) answers directly, so states are not tabulated.
		assertTrue(Quest.values().length > 200);
	}

	/**
	 * Kinds come from DBTableID.Quest.Row prefixes (QUEST_ / MINIQUEST_ /
	 * SUBQUEST_), joined to the Quest enum by id. That join is what lets the
	 * dashboard's Done chip agree with the game's quest tally instead of
	 * counting miniquests as quests.
	 */
	@Test
	public void everyQuestKindMatchesTheDbRowPrefix() throws Exception
	{
		Class<?> rowClass = Class.forName("net.runelite.api.gameval.DBTableID$Quest$Row");
		Map<Integer, String> kindById = new HashMap<>();
		for (Field field : rowClass.getDeclaredFields())
		{
			if (field.getType() != int.class)
			{
				continue;
			}
			field.setAccessible(true);
			String name = field.getName();
			String kind = name.substring(0, name.indexOf('_'));
			kindById.put(field.getInt(null), kind);
		}

		Map<String, String> kindByName = new HashMap<>();
		for (AchievementVarbits.KindEntry entry : AchievementVarbits.QUEST_KINDS)
		{
			kindByName.put(entry.name, entry.kind);
		}

		for (Quest quest : Quest.values())
		{
			String expected = kindById.get(quest.getId());
			assertNotNull("no DB row for " + quest.name(), expected);
			assertEquals(quest.name(), expected, kindByName.get(quest.name()));
		}
	}
}
