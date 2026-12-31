package com.osrscompanion;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;
/** Local development entry point, not included in the distributed plugin. */
public final class RuneLedgerDevLauncher {
    public static void main(String[] args) throws Exception {
        ExternalPluginManager.loadBuiltin(CompanionPlugin.class);
        RuneLite.main(args);
    }
}
