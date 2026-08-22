# Architecture

## Storage and item identity

`PlayerStorageData` is the UI-independent aggregate. A `LinkedHashMap<StoredVariantKey, StoredEntry>` provides deterministic iteration and constant-time exact-variant lookup. `StoredVariantKey` wraps Fabric Transfer API `ItemVariant`; it is immutable, serializable, and excludes quantity. Each entry keeps one count-one prototype, a separate `long` quantity, and a deposit sequence used by recent sorting.

Variant and total-item limits are checked independently. `simulateInsert` and `simulateExtract` run the same calculations as their committing counterparts without changing quantities or revisions. Every successful mutation increments a monotonically increasing revision; aggregate variant and item totals are updated incrementally.

Favorites are a separate set. An extracted-to-zero favorite remains remembered without occupying variant capacity and is exposed only by favorite filtering so the player can remove it.

## Persistence

`PlayerStorageDatabase` is a single Minecraft `SavedData` instance obtained from the server-global data storage. It is keyed by UUID, not player name or entity lifetime. The database is marked dirty only when a record is created, cleared, or its revision changes.

The encoded root has `dataVersion: 1` and a map of UUID strings to player records. Decode failures are isolated per entry. Invalid UUID keys and malformed record values are retained as raw dynamic data and re-emitted on save. If the affected UUID later opens storage, the raw record is renamed to a `.corrupt-backup[-n]` key before a fresh Basic record is created. This preserves diagnostic and recovery material.

Capacity configuration is read at operation time. Reducing capacity cannot remove entries: over-capacity data remains readable and withdrawable, while every new insertion is rejected until both usage values are within the configured limits.

## Menu and transfer safety

`StorageMenu` owns only real vanilla slots: result, 3×3 crafting input, armor, main inventory, hotbar, offhand, and one upgrade input. Digital entries are a rendered virtual grid backed by `StoragePage`; no slot is allocated per stored variant.

Transfers execute only on the logical server thread. Destination space is calculated before extraction. Bulk deposit first applies every source stack to a storage snapshot, then commits the exact plan while leaving remainders in their source slots. An unexpected direct-inventory remainder is reinserted into storage. Cursor operations mutate the server menu cursor only after storage accepts or extracts the exact amount.

Crafting uses `AbstractCraftingMenu`, the vanilla recipe manager, and `ResultSlot`, preserving shift crafting and recipe remainders. Optional refill extracts only the exact consumed variant after the vanilla result operation. Closing or clearing resolves crafting input in storage → inventory → drop order, and returns the upgrade input through vanilla inventory fallback handling.

## Networking and trust boundary

Custom payloads are:

| Direction | Payload | Purpose |
|---|---|---|
| C→S | `OpenStorageRequest` | Request server-approved menu opening |
| C→S | `StorageQueryRequest` | Search, sort, filter, offset, and bounded page size |
| C→S | `StorageActionRequest` | Server-defined action ordinal and page index |
| C→S | `FavoriteToggleRequest` | Toggle the server-issued page entry |
| S→C | `StoragePageResponse` | Page plus revision and capacity summary |
| S→C | `StorageStatusResponse` | Translated success/rejection feedback |
| S→C opening data | `StorageOpenData` | Random session nonce and initial page |

Mutation packets contain the menu container ID, a random 64-bit session nonce, and an expected storage revision. The server verifies the currently open menu and rejects stale revisions, invalid action ordinals, and out-of-range page or real-slot indexes. The client never submits an authoritative `ItemStack`, component blob, quantity, or variant key for extraction.

Queries are length/page-size bounded, debounced client-side, and rate-limited server-side. Search metadata is cached per immutable variant for the menu session. Page encoding is capped at 96 entries, each inserted variant has a configurable serialized-size ceiling, and a page also has a 900 KB component-data budget.

Stale or missed state is recovered by sending a fresh authoritative page. No optimistic client mutation is canonical.

## Logical-side separation

Common registration, storage, commands, menu code, and payload codecs live under `src/main`. Minecraft screen, keymapping, rendering, and client config code live under `src/client`. The common initializer never references a client class, so the artifact is safe to load on a dedicated server.
