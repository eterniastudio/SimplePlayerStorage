# Simple Player Storage

Simple Player Storage gives every player a private, server-owned digital inventory. It stores exact item variants, supports search and sorting, includes a 3×3 crafting grid, and upgrades permanently from Basic through Netherite.

This is an unofficial spiritual successor to [KidsDontPlay/PlayerStorage](https://github.com/KidsDontPlay/PlayerStorage). It is an original Fabric implementation and is not endorsed by the original developer.

## Requirements

- Minecraft 26.2
- Fabric Loader 0.19.3 or newer compatible 0.19.x release
- Fabric API 0.158.0+26.2
- Java 25
- No Cloth Config, Mod Menu, EMI, or REI dependency

Install Fabric Loader and Fabric API, then place `simpleplayerstorage-1.1.0.jar` in the `mods` directory on the server and connecting clients.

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
| Ctrl + left-click stored entry | Toggle bulk selection |
| Ctrl + right-click stored entry | Withdraw one item |
| Shift + right-click stored entry | Open exact-amount withdrawal |
| Left-click grid while carrying a stack | Deposit as much as fits |
| Right-click grid while carrying a stack | Deposit one item |
| Shift-click a player inventory slot | Deposit that slot |
| Ctrl+Shift-click a player slot | Deposit all exact matches from main inventory and hotbar |
| Middle-click stored entry | Toggle favorite |
| Alt + left/right stored entry | Toggle exact allow/deny deposit rule |
| Alt + middle stored entry | Toggle selected-hotbar refill template |
| Mouse wheel or drag scrollbar | Scroll the virtual grid |

**Deposit Inventory** moves the main 27 slots. Shift-click includes the hotbar. A server can configure normal clicks to include the hotbar too. Armor, offhand, crafting, and upgrade slots are excluded from bulk deposit.

The logical server calculates crafting. Exact consumed variants refill from inventory then storage. The `1`, `S`, and `M` controls craft once, one output stack, or the configured maximum; cycle `C/I/S` for cursor, inventory, or storage output. Each iteration revalidates the recipe and destination, while vanilla remainder behavior is preserved.

### Search and sorting

Search is case-insensitive and live-filtered:

- `red apple` — both words must match name, identifier, tooltip, or tags.
- `apple | stone` — either branch may match.
- `@namespace` — match a mod namespace.
- `#text` — match tooltip text.
- `$tag` — match an item tag identifier.
- `id:minecraft:apple`, `mod:minecraft`, `tag:minecraft:foods` — structured filters.
- `count:>64`, `is:favorite`, `has:custom_data` — quantity, state, and component filters.
- `sort:count order:desc` — inline server-side ordering.

The left rail changes rows, sorting, direction, and favorite filtering. The gear panel links to settings, controls help, and live local statistics.

## Automation and rules

Deposit rules support exact variants, identifiers, tags, namespaces, names/tooltips, component traits, favorites, and existing variants. Rules have allow/deny actions, priority, enable state, and stop-processing behavior; explicit denies win. Automatic pickup can be off, existing variants only, rule matches only, or all eligible items, and routes only the storage-accepted portion.

Hold the configurable `B` key to invert the current player pickup mode temporarily. An enabled mode becomes bypassed; an off mode temporarily accepts all otherwise eligible items. The state is ephemeral, sequence-checked, and cleared on disconnect; it never overrides the server's global automation disable.

Hotbar refill is off by default and server controlled. Alt + middle-click a stored entry to bind/unbind it to the currently selected hotbar slot (target one full stack, refill at eight or fewer). The saved rule model also supports item/tag selectors, custom thresholds, targets, cooldowns, and recursion protection. Armor, crafting, upgrade, arbitrary container, and unknown mod equipment slots are excluded.

## Upgrades and recipes

Place the next sequential module in the upgrade slot and press **Apply**. The server consumes exactly one item only after the tier change succeeds.

- Iron: chest center, iron ingots on cardinal slots, redstone in corners.
- Gold: ender chest center, gold ingots on cardinal slots, comparators in corners.
- Diamond: any shulker box center, diamonds on cardinal slots, amethyst shards in corners.
- Netherite: nether star center, netherite ingots on cardinal slots, echo shards in corners.

Recipes are ordinary data-pack JSON under `data/simpleplayerstorage/recipe` and may be replaced by a pack.

## Configuration

Server settings are generated at `config/simpleplayerstorage-server.json`. They cover capacities, policies, automation/rule limits, batch crafting, backups/retention/interval, replay bounds, bulk/query/index limits, statistics, diagnostics, and feedback rate limits.

Client settings cover tabs, search history/suggestions, exact/compact counts, favorite/recent priority, reduced animation, sounds, autofocus, large-action confirmations, rows, details, and inventory replacement. Unknown fields survive rewrites when practical; malformed files are retained as timestamped backups.

Invalid server values are repaired and rewritten. A malformed server config is retained as a timestamped `.bak` file before defaults are used. Run `/simpleplayerstorage reload` after editing safe server settings.

## Operator commands

Commands use the configured permission level and target online players:

```text
/simpleplayerstorage info [player]
/simpleplayerstorage tier get <player>
/simpleplayerstorage tier set <player> <basic|iron|gold|diamond|netherite>
/simpleplayerstorage capacity <player>
/simpleplayerstorage clear <player> confirm
/simpleplayerstorage integrity check [player]
/simpleplayerstorage integrity repair <player> confirm
/simpleplayerstorage backup create|list|inspect|restore ...
/simpleplayerstorage export <player>
/simpleplayerstorage reload
```

The clear command requires the literal confirmation and logs the operator, target name, UUID, removed variants, and removed item count.

## Persistence, compatibility, and backups

The server stores one UUID-keyed database in global saved data, independent of player entity NBT. It therefore survives death, respawn, logout, dimension travel, and normal server restarts without player-copy hooks. Records are never keyed by player name.

Exact Fabric `ItemVariant` identity includes the item and complete data components: damage, enchantments, names, potions, container contents, and modded components remain distinct. Nested containers are allowed by default and can be disabled. Component-rich variants are size-checked before insertion.

Back up the entire world before changing mods or upgrading a production server. The storage database is part of world saved data and uses `dataVersion: 2`; malformed per-player records and entries are retained for recovery rather than crashing or silently deleting the whole database.

See [ARCHITECTURE.md](ARCHITECTURE.md), [API.md](API.md), [RECOVERY.md](RECOVERY.md), [MIGRATIONS.md](MIGRATIONS.md), [COMPATIBILITY.md](COMPATIBILITY.md), and [PERFORMANCE.md](PERFORMANCE.md).

## Building and verification

Use Java 25 and the included wrapper:

```powershell
.\gradlew.bat clean build
.\gradlew.bat runGameTest
.\gradlew.bat runClient
```

The development client/server configurations do not require optional integration mods.
