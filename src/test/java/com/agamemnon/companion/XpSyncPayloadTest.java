package com.agamemnon.companion;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * The plugin serialises with the Gson instance RuneLite injects; a plain one is
 * equivalent for checking the shape of the JSON.
 */
public class XpSyncPayloadTest
{
	private static final Gson GSON = new Gson();

	private static JsonObject serialise(XpSyncPayload payload)
	{
		// The instance method, not JsonParser.parseString: RuneLite ships Gson
		// 2.8.5 and the static overload only arrived in 2.8.6.
		return new JsonParser().parse(GSON.toJson(payload)).getAsJsonObject();
	}

	private static XpSyncPayload payload(long accountHash, Map<String, Integer> skills)
	{
		return new XpSyncPayload(
			accountHash,
			"3f2504e0-4f89-11d3-9a0c-0305e82c3301",
			"Zezinho",
			"NORMAL",
			"MEMBERS",
			1_756_100_000_000L,
			false,
			skills,
			128_500_000L);
	}

	@Test
	public void sendsAccountHashAsAStringNotANumber()
	{
		JsonObject json = serialise(payload(1234567890123456789L, Collections.emptyMap()));

		// A JSON number would be parsed as a double by any JavaScript consumer
		// and silently lose precision past 2^53.
		assertTrue(json.get("accountHash").getAsJsonPrimitive().isString());
		assertFalse(json.get("accountHash").getAsJsonPrimitive().isNumber());
	}

	@Test
	public void preservesTheFullSixtyFourBitHash()
	{
		long hash = 9223372036854775807L;
		JsonObject json = serialise(payload(hash, Collections.emptyMap()));

		assertEquals("9223372036854775807", json.get("accountHash").getAsString());
	}

	@Test
	public void carriesTheSchemaVersion()
	{
		JsonObject json = serialise(payload(1L, Collections.emptyMap()));
		assertEquals(XpSyncPayload.SCHEMA_VERSION, json.get("schemaVersion").getAsInt());
	}

	@Test
	public void carriesAbsoluteSkillValues()
	{
		Map<String, Integer> skills = new LinkedHashMap<>();
		skills.put("ATTACK", 4_300_000);
		skills.put("WOODCUTTING", 13_034_431);

		JsonObject json = serialise(payload(1L, skills));
		JsonObject serialisedSkills = json.getAsJsonObject("skills");

		assertEquals(4_300_000, serialisedSkills.get("ATTACK").getAsInt());
		assertEquals(13_034_431, serialisedSkills.get("WOODCUTTING").getAsInt());
	}

	@Test
	public void neverCarriesAnythingAboutOtherPlayers()
	{
		JsonObject json = serialise(payload(1L, Collections.emptyMap()));

		// The full field list is the wire contract. Anything new appearing here
		// is a deliberate decision, not an accident.
		assertEquals(
			"[accountHash, accountType, clientTimestamp, displayName, schemaVersion, "
				+ "sessionEnd, sessionId, skills, totalXp, worldType]",
			json.keySet().stream().sorted().collect(
				java.util.stream.Collectors.toList()).toString());
	}

	@Test
	public void toleratesNullSkills()
	{
		JsonObject json = serialise(payload(1L, null));
		assertEquals(0, json.getAsJsonObject("skills").size());
	}
}
