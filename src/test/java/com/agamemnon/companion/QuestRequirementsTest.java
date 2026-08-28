package com.agamemnon.companion;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import net.runelite.api.gameval.DBTableID;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

@RunWith(MockitoJUnitRunner.class)
public class QuestRequirementsTest
{
	@Mock
	private Client client;

	@Test
	public void readsFlattenedSkillAndQuestColumns()
	{
		int row = Quest.LUNAR_DIPLOMACY.getId();

		lenient().when(client.getDBTableField(anyInt(), anyInt(), anyInt())).thenReturn(null);
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_DISPLAYNAME), eq(0)))
			.thenReturn(new Object[]{"Lunar Diplomacy"});
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_MEMBERS), eq(0)))
			.thenReturn(new Object[]{true});
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_REQUIREMENTS_BOOSTABLE), eq(0)))
			.thenReturn(new Object[]{false});
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_DIFFICULTY), eq(0)))
			.thenReturn(new Object[]{2});
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_LENGTH), eq(0)))
			.thenReturn(new Object[]{3});
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_REQUIREMENT_STATS), eq(0)))
			.thenReturn(new Object[]{6, 65, 12, 61, 14, 60, 8, 55, 11, 49, 1, 40, 15, 5});
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_REQUIREMENT_QUESTS), eq(0)))
			.thenReturn(new Object[]{
				Quest.THE_FREMENNIK_TRIALS.getId(),
				Quest.SHILO_VILLAGE.getId(),
				Quest.LOST_CITY.getId(),
				Quest.RUNE_MYSTERIES.getId(),
			});

		Map<String, QuestRequirements.Entry> catalog = QuestRequirements.readAll(client);
		QuestRequirements.Entry entry = catalog.get("LUNAR_DIPLOMACY");

		assertEquals(7, entry.skills.size());
		assertSkill(entry, "MAGIC", 65);
		assertSkill(entry, "CRAFTING", 61);
		assertSkill(entry, "MINING", 60);
		assertSkill(entry, "WOODCUTTING", 55);
		assertSkill(entry, "FIREMAKING", 49);
		assertSkill(entry, "DEFENCE", 40);
		assertSkill(entry, "HERBLORE", 5);

		assertEquals(4, entry.quests.size());
		assertTrue(entry.quests.contains("THE_FREMENNIK_TRIALS"));
		assertTrue(entry.quests.contains("SHILO_VILLAGE"));
		assertTrue(entry.quests.contains("LOST_CITY"));
		assertTrue(entry.quests.contains("RUNE_MYSTERIES"));
	}

	@Test
	public void stillReadsSingleSkillAndQuestTuples()
	{
		int row = Quest.EAGLES_PEAK.getId();

		lenient().when(client.getDBTableField(anyInt(), anyInt(), anyInt())).thenReturn(null);
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_DISPLAYNAME), eq(0)))
			.thenReturn(new Object[]{"Eagles' Peak"});
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_MEMBERS), eq(0)))
			.thenReturn(new Object[]{true});
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_REQUIREMENTS_BOOSTABLE), eq(0)))
			.thenReturn(new Object[]{true});
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_DIFFICULTY), eq(0)))
			.thenReturn(new Object[]{0});
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_LENGTH), eq(0)))
			.thenReturn(new Object[]{1});
		when(client.getDBTableField(eq(row), eq(DBTableID.Quest.COL_REQUIREMENT_STATS), eq(0)))
			.thenReturn(new Object[]{Skill.HUNTER, 27});

		QuestRequirements.Entry entry = QuestRequirements.readAll(client).get("EAGLES_PEAK");

		assertEquals(1, entry.skills.size());
		assertSkill(entry, "HUNTER", 27);
		assertTrue(entry.quests.isEmpty());
	}

	private static void assertSkill(QuestRequirements.Entry entry, String skill, int level)
	{
		for (QuestRequirements.SkillReq req : entry.skills)
		{
			if (req.skill.equals(skill))
			{
				assertEquals(level, req.level);
				return;
			}
		}
		throw new AssertionError("missing skill requirement: " + skill);
	}
}
