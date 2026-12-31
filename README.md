# RuneLedger Sync

A free, read-only RuneLite companion that optionally synchronizes the local player's own OSRS observations with a paired RuneLedger phone interface. Private beta; not yet released on Plugin Hub. RuneLedger is unofficial and is not affiliated with Jagex or RuneLite.

## Features
- Herb patch observations from the existing Time Tracking plugin; readiness is an estimate, not a claim about unseen patches.
- Own visible normal-bank snapshot (item ID, name, quantity).
- Own non-PvP loot events, and new collection-log item names from exact game-generated notifications.
- Real skill levels, XP, quest points and completed Combat Achievement counters/tier flags.

Every category and the master switch are disabled by default. No clan chat or other player data, input injection, game actions, login credentials, bank PIN, screenshots or combat automation. The plugin sends no information to Jagex or the OSRS Wiki and does not change other plugins' settings.

## Pairing and privacy
1. Open the private RuneLedger beta page at https://runeledger-sync.runeledger-cloud.workers.dev/pilot. Beta enrollment is invitation-only while hosting and privacy controls are tested. No payment is required.
2. In RuneLite, enable RuneLedger Sync and choose the categories to share. Open its **R** sidebar (the pairing code is not a game password).
3. Enter the single-use pairing code while logged in to the intended normal-world character. The server assigns a write-only, revocable device token. The token is held in the plugin's own local data directory through RuneLite's Filepath utility, not sent through RuneLite's synchronized settings. This local token is not OS-encrypted; revoke it from the paired phone if the local machine is compromised.
4. Observations are batched and sent on changes only, no more than one observation request per minute, with exponential backoff on failures. Unchanged snapshots do not generate extra calls. No player identity except the currently paired character is sent.
5. Disable the master or individual category to stop future collection. Disconnect locally to remove the saved device token. Revoke through the phone interface to invalidate both credentials and delete active server records; Cloudflare's backups expire separately. Scope is one account per invitation-only beta; no public signup at this time.

The only network destination is the fixed HTTPS origin above. Cloudflare's server necessarily receives the connecting IP address when a request is made; the plugin never reads or includes an IP address in the observation payload. No third-party scripts or code are downloaded. The service stores the selected observations, linked to the private device pairing, and does not publish leaderboards or sell data. The beta stores data until revoked and does not provide third-party chat sharing. Source tokens cannot read the bank or other account data. All significant connected functions are intended to stay free.

The queue is deliberately bounded in memory during the beta; unsent drops can be lost if the client exits or the queue overflows. This release is not designed to run on seasonal, beta, tournament or Deadman worlds. It does not backfill collection entries. Exact client event coverage needs continued testing.

## Build and verify locally

Use Java 11 and the Gradle wrapper:
- ./gradlew build
- ./gradlew run starts a separate developer client with an isolated data directory.
- Follow RuneLite's official Jagex Account login instructions: https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts.

Smoke tests check herb mapping, loot aggregation, collection messages and XP/achievement validation. The review candidate was built against RuneLite 1.13.10 and tested in a real developer client with the permanent HTTPS beta: one-time pairing, a visible bank snapshot, actual skill progress, a herb patch and ordinary NPC loot all synchronized successfully to a private mobile browser. A local data-directory creation bug found during the test was corrected and the final build passed the same smoke tests. Collection-message parsing was validated with synthetic events; a new natural collection unlock and achievement change have not been live-tested. Native push notifications and clan functionality are not claimed.

Sources: RuneLite core Time Tracking, Loot Tracker, ChatCommands and public RuneLite gameval APIs. The adapted herb mappings retain third-party BSD notices in THIRD_PARTY_NOTICES.txt. See https://github.com/runelite/runelite/wiki/Plugin-Hub-Review and https://github.com/runelite/plugin-hub.
