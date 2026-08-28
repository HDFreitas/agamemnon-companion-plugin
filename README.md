# Agamemnon Companion

Sends data about **your own account only** to the [Agamemnon Companion](https://companion.tpbrothers.com.br) dashboard over HTTPS, so you can track XP, slayer, farming and achievements in a browser.

Every feature is **off by default**. Nothing leaves your client until you turn a toggle on and paste in a token.

## What is sent, and where

All data goes to `companion.tpbrothers.com.br` over HTTPS. Each category has its own opt-in toggle in the plugin settings.

### XP sync (`Sync my XP`)

When enabled, once per sync interval (default 60 seconds):

- Experience in each of the 24 skills (absolute values, not deltas)
- Total experience
- Display name
- Account type (normal, ironman, and so on)
- World type (members, PvP, and so on)
- Account hash (the identifier the game client uses for your account)
- A random session id, generated fresh each time you log in
- Client timestamp and whether the session is ending

### Slayer (`Sync my slayer task`)

When enabled, when your slayer task changes:

- Monster name and id
- Task location
- Amount remaining and amount assigned
- Slayer points and task streak

### Farming (`Sync my farming patches`)

When enabled, when you walk past a farming patch and its state changes:

- Patch id
- Raw varbit value observed
- Timestamp of the observation

The server decodes growth stage and estimates harvest time. The plugin does not calculate harvest times.

### Quests and achievements (`Sync my quests and achievements`)

When enabled, when quest or achievement state changes (debounced):

- Quest completion state for every quest
- Quest points, combat level, and whether you are on a members world
- Achievement diary varps (raw, tier-level completion on the dashboard)
- Combat achievement completion state
- A hashed catalog of journal quest requirements (sent only when the game catalog changes)

### What is never sent

Nothing about any other player. The plugin never reads nearby players, NPCs, chat, your location, your bank, or your inventory.

XP syncing is skipped on Leagues, Deadman, beta and tournament worlds, where experience is not comparable to the main game.

## Deleting your data

Your token can erase everything the server holds about your account:

```
curl -X DELETE https://companion.tpbrothers.com.br/api/v1/players/YOUR_ACCOUNT_HASH \
  -H "Authorization: Bearer YOUR_TOKEN"
```

That removes your player record, every snapshot, every session, farming patches, slayer history, achievements, and the token itself. It cascades and cannot be undone.

If you do not know your account hash:

```
curl https://companion.tpbrothers.com.br/api/v1/me -H "Authorization: Bearer YOUR_TOKEN"
```

## Setup

1. Open [companion.tpbrothers.com.br](https://companion.tpbrothers.com.br) and mint an API token (admin setup on the server).
2. Paste the token into the plugin's **API token** setting.
3. Turn on the sync toggles you want (`Sync my XP`, slayer, farming, achievements).

The token links itself to whichever account first syncs with it, and that link is permanent. Use a different token for a different account. A token that is never used goes stale after 24 hours.

If the server rejects your token, the plugin notifies you once and stops trying until you change the setting.

## Settings

| Setting | Default | Meaning |
|---|---|---|
| Sync my XP | off | Sends XP and session data on the sync interval. |
| API token | empty | Token from your dashboard. |
| Sync interval | 60s | Seconds between XP syncs, 30–300. |
| Sync my slayer task | off | Sends slayer task updates when the task changes. |
| Sync my farming patches | off | Sends patch observations when you walk past them. |
| Sync my quests and achievements | off | Sends quest, diary and combat achievement state. |

There is deliberately no setting for the server address. A free-text URL field would turn the plugin into a general-purpose exfiltration channel, which is not appropriate for a Plugin Hub plugin. For local development only, pass `-Dagamemnon.baseUrl=http://localhost:3000/api/v1`.

## Building

```bash
./gradlew test
```

Requires a JDK. Lombok 1.18.38 or newer is needed to build on JDK 24 and above.

To run a development client against a local API:

```bash
./gradlew runClient
./gradlew runClient -PbaseUrl=http://localhost:3000/api/v1
```

## How it works

The plugin keeps local copies of XP, slayer, farming and achievement state on the client thread. Background tasks send changes over HTTPS using the injected `OkHttpClient` with `enqueue` only — no blocking, no network on the client thread.

It sends **absolute XP values, not gains**. The server computes deltas. A lost request costs nothing: the next sync carries the full picture, and nothing is marked as sent until the server confirms it.

Scheduled tasks are cancelled when the plugin stops. A final flush runs on logout or plugin shutdown to close the session cleanly.

## License

BSD 2-Clause. See [LICENSE](LICENSE).
