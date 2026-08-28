package com.agamemnon.companion;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/**
 * Starts a RuneLite client with this plugin loaded, for testing in the actual
 * game. Lives in the test source set so it never ships in the plugin jar.
 *
 * Point it at a local API with:
 *   -Dagamemnon.baseUrl=http://localhost:3000/api/v1
 *
 * Only a human logging in validates this end to end. Do not automate the game
 * client — that breaks Jagex's rules.
 */
public class AgamemnonCompanionLauncher
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(AgamemnonCompanionPlugin.class);
		RuneLite.main(args);
	}
}
