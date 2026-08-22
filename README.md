# Simple Player Storage

Simple Player Storage gives every player a private, server-owned digital inventory. It stores exact item variants, supports search and sorting, includes a 3×3 crafting grid, and upgrades permanently from Basic through Netherite.

This is an unofficial spiritual successor to [KidsDontPlay/PlayerStorage](https://github.com/KidsDontPlay/PlayerStorage). It is an original Fabric implementation and is not endorsed by the original developer.

## Requirements

- Minecraft 26.2
- Fabric Loader 0.19.3 or newer compatible 0.19.x release
- Fabric API 0.158.0+26.2
- Java 25
- No Cloth Config, Mod Menu, EMI, or REI dependency

Install Fabric Loader and Fabric API, then place the built `simpleplayerstorage-1.0.0.jar` in the `mods` directory on both the server and every connecting client.

## Using storage

Press `I` by default. The key is rebindable under the **Simple Player Storage** controls category. A server may disable this key or vanilla-inventory replacement.

Storage starts at Basic automatically on first use:

| Tier | Distinct variants | Total items |
|---|---:|---:|
| Basic | 64 | 512 |
| Iron | 128 | 2,048 |
| Gold | 256 | 8,192 |
| Diamond | 512 | 32,768 |
| Netherite | 1,024 | 131,072 |

Both limits apply independently. Matching items can still enter when the variant limit is exactly full, while partial insertion preserves the exact remainder. A server configuration that lowers a limit never deletes contents; over-capacity storage becomes withdrawal-only until usage is back within both limits.

### Mouse controls

| Action | Result |
|---|---|
| Left-click stored entry | Withdraw one vanilla stack to cursor |
| Right-click stored entry | Withdraw half a stack, rounded up |
| Ctrl-click stored entry | Withdraw one item |
| Shift + withdrawal | Send accepted items directly to inventory |
| Left-click grid while carrying a stack | Deposit as much as fits |
| Right-click grid while carrying a stack | Deposit one item |
| Shift-click a player inventory slot | Deposit that slot |
| Ctrl+Shift-click a player slot | Deposit all exact matches from main inventory and hotbar |
| Middle-click stored entry | Toggle favorite |
| Mouse wheel or drag scrollbar | Scroll the virtual grid |

**Deposit Inventory** moves the main 27 slots. Shift-click includes the hotbar. A server can configure normal clicks to include the hotbar too. Armor, offhand, crafting, and upgrade slots are excluded from bulk deposit.

The crafting result is calculated by the logical server. Recipe remainders use vanilla behavior, exact consumed variants can refill from digital storage, and **Clear Crafting Grid** returns ingredients to storage, then inventory, then safely drops only as a last fallback.

### Search and sorting

Search is case-insensitive and live-filtered:

- `red apple` — both words must match name, identifier, tooltip, or tags.
- `apple | stone` — either branch may match.
- `@namespace` — match a mod namespace.
- `#text` — match tooltip text.
- `$tag` — match an item tag identifier.

The left rail changes visible rows, cycles name/quantity/namespace/recent sorting, reverses direction, filters favorites, and opens client options. Sort mode and direction persist in the client profile. Right-click the search field to clear it; Escape unfocuses search before closing the screen.

## Upgrades and recipes

Place the next sequential module in the upgrade slot and press **Apply**. The server consumes exactly one item only after the tier change succeeds.

- Iron: chest center, iron ingots on cardinal slots, redstone in corners.
- Gold: ender chest center, gold ingots on cardinal slots, comparators in corners.
- Diamond: any shulker box center, diamonds on cardinal slots, amethyst shards in corners.
- Netherite: nether star center, netherite ingots on cardinal slots, echo shards in corners.

Recipes are ordinary data-pack JSON under `data/simpleplayerstorage/recipe` and may be replaced by a pack.

## Configuration

Server settings are generated at `config/simpleplayerstorage-server.json`. They cover per-tier capacities, opening policy, vanilla-inventory replacement policy, nested containers, deposit-all hotbar behavior, crafting refill, favorites, search length, serialized variant size, operator permission level, and rejected-packet logging.

Client settings are generated at `config/simpleplayerstorage-client.json` and are also available from the gear button in storage. They cover inventory replacement, session search memory, compact counts, visible rows, favorite priority, search autofocus, and persisted sort preferences.

Invalid server values are repaired and rewritten. A malformed server config is retained as a timestamped `.bak` file before defaults are used. Run `/simpleplayerstorage reload` after editing safe server settings.

## Operator commands

Commands use the configured permission level and target online players:

```text
/simpleplayerstorage info [player]
/simpleplayerstorage tier get <player>
/simpleplayerstorage tier set <player> <basic|iron|gold|diamond|netherite>
/simpleplayerstorage capacity <player>
/simpleplayerstorage clear <player> confirm
/simpleplayerstorage reload
```

The clear command requires the literal confirmation and logs the operator, target name, UUID, removed variants, and removed item count.

## Persistence, compatibility, and backups

The server stores one UUID-keyed database in global saved data, independent of player entity NBT. It therefore survives death, respawn, logout, dimension travel, and normal server restarts without player-copy hooks. Records are never keyed by player name.

Exact Fabric `ItemVariant` identity includes the item and complete data components: damage, enchantments, names, potions, container contents, and modded components remain distinct. Nested containers are allowed by default and can be disabled. Component-rich variants are size-checked before insertion.

Back up the entire world before changing mods or upgrading a production server. The storage database is part of world saved data and uses `dataVersion: 2`; malformed per-player records and entries are retained for recovery rather than crashing or silently deleting the whole database.

See [ARCHITECTURE.md](ARCHITECTURE.md) for the trust model, [API.md](API.md) for server integrations, and [PHASE_2_IMPLEMENTATION_PLAN.md](PHASE_2_IMPLEMENTATION_PLAN.md) for the Phase 2 audit and migration plan.

## Building and verification

Use Java 25 and the included wrapper:

```powershell
.\gradlew.bat clean build
.\gradlew.bat runGameTest
.\gradlew.bat runClient
```

The development client/server configurations do not require optional integration mods.
