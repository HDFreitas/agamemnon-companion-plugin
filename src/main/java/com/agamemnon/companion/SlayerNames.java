package com.agamemnon.companion;

import javax.annotation.Nullable;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.gameval.DBTableID;

/**
 * Resolves slayer task and area ids to readable names using the game's own
 * data tables.
 *
 * Deliberately not a hardcoded lookup table: those go stale the moment Jagex
 * adds a task, and the client already ships the mapping. When an id does not
 * resolve, the caller sends the raw id and the server keeps it — inventing a
 * name would be worse than admitting the gap.
 *
 * Every method here reads client data and must be called on the client thread.
 */
@Slf4j
final class SlayerNames
{
	private SlayerNames()
	{
	}

	@Nullable
	static String monster(Client client, int monsterId)
	{
		return lookup(
			client,
			DBTableID.SlayerTask.ID,
			DBTableID.SlayerTask.COL_ID,
			DBTableID.SlayerTask.COL_NAME_UPPERCASE,
			monsterId);
	}

	@Nullable
	static String location(Client client, int locationId)
	{
		return lookup(
			client,
			DBTableID.SlayerArea.ID,
			DBTableID.SlayerArea.COL_AREA_ID,
			DBTableID.SlayerArea.COL_AREA_TEXT,
			locationId);
	}

	/**
	 * Finds the row whose key column holds {@code value} and returns the first
	 * string in the requested column.
	 */
	@Nullable
	private static String lookup(Client client, int table, int keyColumn, int valueColumn, int value)
	{
		if (value <= 0)
		{
			return null;
		}

		try
		{
			java.util.List<Integer> rows =
				client.getDBRowsByValue(table, keyColumn, 0, value);

			if (rows == null || rows.isEmpty())
			{
				return null;
			}

			Object[] field = client.getDBTableField(rows.get(0), valueColumn, 0);
			if (field == null || field.length == 0 || !(field[0] instanceof String))
			{
				return null;
			}

			String name = ((String) field[0]).trim();
			return name.isEmpty() ? null : name;
		}
		catch (RuntimeException e)
		{
			// A table shape that changed under us is not worth breaking the
			// sync over; the raw id still goes to the server.
			log.debug("could not resolve slayer name from table {} value {}", table, value, e);
			return null;
		}
	}
}
