package com.agamemnon.companion;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Proves the generated patch table against RuneLite's own FarmingWorld.
 *
 * The table is generated, so most of it cannot drift. The exception is the five
 * coordinate checks in {@link FarmingPatches#inBounds}: those are transcribed
 * from bytecode, and a transcription is only worth what it has been checked
 * against. So they are checked against the real thing, at every coordinate of
 * every region where they are actually consulted.
 */
public class FarmingPatchesTest
{
	/** Region ids are (x >> 6) << 8 | (y >> 6), so this inverts that. */
	private static int regionBaseX(int regionId)
	{
		return (regionId >>> 8) << 6;
	}

	private static int regionBaseY(int regionId)
	{
		return (regionId & 0xFF) << 6;
	}

	private static final class Area
	{
		final int regionId;
		final Object region;
		final int bounds;

		Area(int regionId, Object region, int bounds)
		{
			this.regionId = regionId;
			this.region = region;
			this.bounds = bounds;
		}
	}

	/**
	 * Rebuilds RuneLite's region multimap and pairs each entry with the bounds
	 * id the generator assigned it. The ids follow the sorted order of the
	 * anonymous class names, which is what generate.py uses.
	 */
	private static List<Area> boundedAreas() throws Exception
	{
		ClassLoader cl = FarmingPatchesTest.class.getClassLoader();
		Class<?> worldCls = cl.loadClass(
			"net.runelite.client.plugins.timetracking.farming.FarmingWorld");
		Class<?> regionCls = cl.loadClass(
			"net.runelite.client.plugins.timetracking.farming.FarmingRegion");
		Class<?> multimapCls = cl.loadClass("com.google.common.collect.Multimap");

		Constructor<?> ctor = worldCls.getDeclaredConstructor();
		ctor.setAccessible(true);
		Object world = ctor.newInstance();

		Field regionsField = worldCls.getDeclaredField("regions");
		regionsField.setAccessible(true);
		Object regions = regionsField.get(world);

		Map<?, ?> asMap = (Map<?, ?>) multimapCls.getMethod("asMap").invoke(regions);

		// The generator numbers the bounds classes 1..n in sorted name order.
		Set<String> names = new java.util.TreeSet<>();
		for (Object value : asMap.values())
		{
			for (Object region : (Collection<?>) value)
			{
				if (!region.getClass().equals(regionCls))
				{
					names.add(region.getClass().getName());
				}
			}
		}

		List<String> ordered = new ArrayList<>(names);
		List<Area> areas = new ArrayList<>();

		for (Map.Entry<?, ?> entry : asMap.entrySet())
		{
			int regionId = (Integer) entry.getKey();
			for (Object region : (Collection<?>) entry.getValue())
			{
				boolean overrides = !region.getClass().equals(regionCls);
				int bounds = overrides
					? ordered.indexOf(region.getClass().getName()) + 1
					: 0;
				areas.add(new Area(regionId, region, bounds));
			}
		}

		return areas;
	}

	@Test
	public void boundsChecksMatchRuneLiteEverywhereTheyAreConsulted() throws Exception
	{
		Method isInBounds = Class
			.forName("net.runelite.client.plugins.timetracking.farming.FarmingRegion")
			.getMethod("isInBounds", WorldPoint.class);

		int compared = 0;
		int bounded = 0;

		for (Area area : boundedAreas())
		{
			if (area.bounds == 0)
			{
				continue;
			}
			bounded++;

			// Every tile of the region the player would have to be standing in
			// for this check to run, on all four planes.
			int baseX = regionBaseX(area.regionId);
			int baseY = regionBaseY(area.regionId);

			for (int plane = 0; plane < 4; plane++)
			{
				for (int x = baseX; x < baseX + 64; x++)
				{
					for (int y = baseY; y < baseY + 64; y++)
					{
						boolean expected = (Boolean) isInBounds.invoke(
							area.region, new WorldPoint(x, y, plane));
						boolean actual = FarmingPatches.inBounds(area.bounds, x, y, plane);

						if (expected != actual)
						{
							throw new AssertionError(String.format(
								"bounds %d disagrees at (%d, %d, plane %d) in region %d:"
									+ " RuneLite says %s, we say %s",
								area.bounds, x, y, plane, area.regionId, expected, actual));
						}
						compared++;
					}
				}
			}
		}

		// Guards against the loop silently doing nothing. Seventeen entries,
		// because the five bounds-checked regions are each reachable from
		// several neighbouring region ids.
		assertEquals("every bounds-checked entry should have been exercised", 17, bounded);
		assertTrue("expected a real sweep, got " + compared, compared > 250_000);
	}

	@Test
	public void unboundedAreasAlwaysMatch()
	{
		// Bounds id 0 means the region id alone settles it, which is what the
		// base FarmingRegion does.
		assertTrue(FarmingPatches.inBounds(0, 0, 0, 0));
		assertTrue(FarmingPatches.inBounds(0, 3200, 3200, 3));
	}

	@Test
	public void faladorAndPortSarimSplitTheirSharedRegion()
	{
		// Region 12083 holds both, and the split is the line y = 3272.
		FarmingPatches.Patch[] north = FarmingPatches.forLocation(12083, 3050, 3300, 0);
		FarmingPatches.Patch[] south = FarmingPatches.forLocation(12083, 3050, 3250, 0);

		assertTrue(ids(north).contains("FALADOR_2"));
		assertTrue(!ids(north).contains("PORT_SARIM"));

		assertTrue(ids(south).contains("PORT_SARIM"));
		assertTrue(!ids(south).contains("FALADOR_2"));
	}

	@Test
	public void aRegionWithNoPatchesReturnsNothing()
	{
		assertEquals(0, FarmingPatches.forLocation(0, 0, 0, 0).length);
		// A real region with nothing growable in it. Lumbridge does not
		// qualify: its allotment is readable from three region ids around it.
		assertEquals(0, FarmingPatches.forLocation(12849, 3200, 3140, 0).length);
	}

	@Test
	public void theFarmingGuildIsReadableFromItsNeighbours()
	{
		// Its patches are registered under six region ids, not just its own.
		assertTrue(FarmingPatches.forLocation(4922, 1249, 3726, 0).length > 0);
		assertTrue(FarmingPatches.forLocation(4665, 1180, 3560, 0).length > 0);
	}

	@Test
	public void everyPatchIdIsUniqueWithinALocation()
	{
		// Two areas can be readable at once; they must not both claim a patch.
		for (int regionId : new int[]{11317, 12083, 4922}) {
			FarmingPatches.Patch[] patches =
				FarmingPatches.forLocation(regionId, regionBaseX(regionId) + 32,
					regionBaseY(regionId) + 32, 0);
			assertEquals(patches.length, new HashSet<>(ids(patches)).size());
		}
	}

	@Test
	public void theTableCoversEveryRegionRuneLiteKnows() throws Exception
	{
		Set<Integer> expected = new HashSet<>();
		for (Area area : boundedAreas())
		{
			expected.add(area.regionId);
		}

		assertEquals(expected.size(), FarmingPatches.regionCount());
	}

	@Test
	public void patchesCarryARealVarbit()
	{
		FarmingPatches.Patch[] patches = FarmingPatches.forLocation(12083, 3050, 3300, 0);
		assertTrue(patches.length > 0);
		for (FarmingPatches.Patch patch : patches)
		{
			assertNotNull(patch.id);
			assertTrue("varbit should be a real id, got " + patch.varbit, patch.varbit > 0);
		}
	}

	private static List<String> ids(FarmingPatches.Patch[] patches)
	{
		List<String> out = new ArrayList<>();
		for (FarmingPatches.Patch patch : patches)
		{
			out.add(patch.id);
		}
		return out;
	}
}
