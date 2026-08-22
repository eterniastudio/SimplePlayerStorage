# Architecture

## Storage and item identity

`PlayerStorageData` is the UI-independent aggregate. A `LinkedHashMap<StoredVariantKey, StoredEntry>` provides deterministic iteration and constant-time exact-variant lookup. `StoredVariantKey` wraps Fabric Transfer API `ItemVariant`; it is immutable, serializable, and excludes quantity. Entries keep a count-one prototype, separate `long` quantity, bounded timestamps/counters, and deposit sequence.

Variant and total-item limits are checked independently. `simulateInsert` and `simulateExtract` run the same calculations as their committing counterparts without changing quantities or revisions. Every successful mutation increments a monotonically increasing revision; aggregate variant and item totals are updated incrementally.

Favorites are a separate set. An extracted-to-zero favorite remains remembered without occupying variant capacity and is exposed only by favorite filtering so the player can remove it.

## Persistence

`PlayerStorageDatabase` is a single Minecraft `SavedData` instance obtained from the server-global data storage. It is keyed by UUID, not player name or entity lifetime. The database is marked dirty only when a record is created, cleared, or its revision changes.

The encoded root has `dataVersion: 2` and a map of UUID strings to player records. Decode failures are isolated per player and entry. Invalid UUID keys and malformed values are retained and re-emitted. Version 1 fields migrate without changing tier, variants, quantities, favorites, or revision monotonicity.

Compressed registry-aware NBT backups live beneath the world root. Pre-destructive writes are synchronous gates; periodic work snapshots one record per tick and uses a bounded off-thread writer. Restore advances revision beyond the previous live record.

Capacity configuration is read at operation time. Reducing capacity cannot remove entries: over-capacity data remains readable and withdrawable, while every new insertion is rejected until both usage values are within the configured limits.

## Menu and transfer safety

`StorageMenu` owns only real vanilla slots: result, 3×3 crafting input, armor, main inventory, hotbar, offhand, and one upgrade input. Digital entries are a rendered virtual grid backed by `StoragePage`; no slot is allocated per stored variant.

Transfers execute only on the logical server thread. Destination space is calculated before extraction. Bulk deposit first applies every source stack to a storage snapshot, then commits the exact plan while leaving remainders in their source slots. An unexpected direct-inventory remainder is reinserted into storage. Cursor operations mutate the server menu cursor only after storage accepts or extracts the exact amount.

Crafting uses `AbstractCraftingMenu`, the vanilla recipe manager, and `ResultSlot`, preserving dimensions and remainders. Empty ingredient slots refill exact consumed variants from inventory then storage. Batch actions re-evaluate each iteration, enforce `batchCraftLimit`, and simulate output acceptance.

## Networking and trust boundary

Custom payloads are:

| Direction | Payload | Purpose |
|---|---|---|
| C→S | `OpenStorageRequest` | Request server-approved menu opening |
| C→S | `StorageQueryRequest` | Search, sort, filter, offset, and bounded page size |
| C→S | `StorageActionRequest` | Server-defined action ordinal and page index |
| C→S | `FavoriteToggleRequest` | Toggle the server-issued page entry |
| C→S | `PickupModeRequest` | Change automatic-pickup mode |
| C→S | `ExactWithdrawalRequest` | Bounded multi-stack withdrawal |
| C→S | `BulkWithdrawalRequest` | Bounded page selection |
| C→S | `CraftBatchRequest` | Bounded craft mode and destination |
| S→C | `StoragePageResponse` | Page plus revision and capacity summary |
| S→C | `StorageStatusResponse` | Translated success/rejection feedback |
| S→C opening data | `StorageOpenData` | Random session nonce and initial page |

Mutation packets contain container ID, random session nonce, expected revision, and positive monotonic operation ID. A bounded expiring replay cache rejects duplicates and out-of-order actions. The server validates ordinals, indices, quantities, limits, and destination acceptance; clients never submit an authoritative extraction variant.

Queries are length/page-size bounded, debounced client-side, and rate-limited server-side. Search metadata is cached per immutable variant for the menu session. Page encoding is capped at 96 entries, each inserted variant has a configurable serialized-size ceiling, and a page also has a 900 KB component-data budget.

Stale or missed state is recovered by sending a fresh authoritative page. No optimistic client mutation is canonical.

## Logical-side separation

Common registration, storage, commands, menu code, and payload codecs live under `src/main`. Minecraft screen, keymapping, rendering, and client config code live under `src/client`. The common initializer never references a client class, so the artifact is safe to load on a dedicated server.

## Automation and extensions

Pickup routing runs after vanilla delay/ownership checks and moves only accepted quantities. Refill checks online players with rules at end-of-tick and skips non-inventory menus. Both use shared simulation-before-commit services.

`net.axther.simpleplayerstorage.api` is the supported boundary. It provides defensive views, server-thread transactions, read-only listeners, custom rule predicates, and isolated compatibility providers. Internal maps and `SavedData` mutation are not exposed. Optional discovery uses mod IDs only, preventing absent/client class linkage on dedicated servers.
