package com.osrscompanion;
import net.runelite.client.config.*;
@ConfigGroup(CompanionConfig.GROUP)
public interface CompanionConfig extends Config {
 String GROUP="runeledger-sync";
 String WARNING="This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers";
 @ConfigItem(keyName="enabled",name="Enable RuneLedger sync",description="Master switch. Sends your own RuneScape name and selected observations over HTTPS to RuneLedger; no game credentials. See the README.",warning=WARNING,position=0)
 default boolean enabled(){return false;}
 @ConfigItem(keyName="patchSync",name="Farming patches",description="Share your own herb growth observations from Time Tracking.",warning=WARNING,position=1)
 default boolean patchSync(){return false;}
 @ConfigItem(keyName="bankSync",name="Bank inventory",description="Share your item IDs, names and quantities when the normal bank is visible. Never your PIN.",warning=WARNING,position=2)
 default boolean bankSync(){return false;}
 @ConfigItem(keyName="lootSync",name="Loot events",description="Share your observed non-PvP loot. Requires Loot Tracker.",warning=WARNING,position=3)
 default boolean lootSync(){return false;}
 @ConfigItem(keyName="collectionSync",name="Collection unlocks",description="Share new collection-log item names from exact game-generated notifications, not ordinary chat.",warning=WARNING,position=4)
 default boolean collectionSync(){return false;}
 @ConfigItem(keyName="progressSync",name="Skill & achievement progress",description="Share your actual skill levels, XP, combat achievement task counters and tier statuses, and quest points. Changes only.",warning=WARNING,position=5)
 default boolean progressSync(){return false;}
}
