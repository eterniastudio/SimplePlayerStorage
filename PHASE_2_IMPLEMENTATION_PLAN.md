# SimplePlayerStorage Phase 2 implementation plan

## Audited baseline

- Branch: `es/phase-2`; Phase 1 checkpoint: `5827c7c`.
- Minecraft 26.2, Fabric Loader 0.19.3, Fabric API 0.158.0+26.2, Loom 1.18.0-alpha.16, Gradle 9.7.0, Java 25.
- Official Mojang mappings are used because Fabric publishes no Yarn artifact for Minecraft 26.2.
- Baseline verification on 2026-08-22: clean build and 24 JUnit tests passed; dedicated Fabric GameTest server passed all four required tests. A Phase 1 client smoke run immediately before this audit joined a world and opened the storage and settings overlay.
- Saved data is server-global `SavedData`, keyed by UUID, at root `dataVersion: 1`. Player records contain tier, revision, deposit sequence, exact `ItemVariant` entries, quantities, and favorites.

Existing version-1 BASIC through NETHERITE records decode through optional fields and do not require rewriting merely to remain usable. Phase 2 will migrate them to version 2 only when the database is loaded and will preserve tier, exact variants, quantities, favorites, and revision monotonicity.

## Confirmed strengths

- No mutable `ItemStack` map keys and no client-provided authoritative item payloads.
- Common code has no client imports; the dedicated GameTest server loads the artifact.
- Page size, query size, individual variant encoding, and aggregate page component bytes are bounded.
- Configured capacity reductions preserve contents and make over-capacity records withdrawal-only.
- Malformed whole-player records are retained as raw dynamic data instead of crashing the database.

## Confirmed defects and gaps

1. Transfer orchestration is duplicated across cursor, quick-move, bulk-deposit, crafting-clear, refill, and upgrade paths. Results do not expose a shared source/destination transaction audit record.
2. Mutation requests use session nonce plus revision but have no bounded operation-ID replay cache. Duplicate packets are usually rejected only incidentally by revision changes.
3. `dataVersion` migration is a log-only entry point. Validation and quarantine are whole-record rather than per-entry, and there is no integrity report or repair backup.
4. No compressed rotating backup/restore/export tooling exists. Destructive clear currently has no automatic pre-clear backup.
5. Exact multi-stack withdrawal, bulk selection, deposit rules, automatic pickup, pinned-slot refill, storage-sourced recipe fill/batch craft, extended query syntax, timestamps/statistics, public API, optional compatibility adapters, CI, and benchmark documentation are absent.

No unresolved Phase 1 item-loss or duplication defect was reproduced during the audit. Phase 2 transaction consolidation and operation IDs are therefore the first production changes.

## Missing test coverage to add

- Randomized storage invariants and version-1 migration fixtures.
- Shared transaction results, rollback/conservation, duplicate and out-of-order operation IDs.
- Integrity validation, compressed backups, retention, UUID/path validation, restore, and pre-destructive backups.
- Rule parsing/evaluation, automatic pickup partial acceptance, refill cooldown/recursion, advanced query parsing, timestamps, and statistics.
- Exact/bulk withdrawal and crafting-plan simulations, public API defensive views, 1,024-entry search/serialization measurements, and expanded GameTests.

## Planned architecture changes

1. Add a `transaction` package with immutable transaction requests/results and storage/inventory transfer services used by every new automation path and progressively adopted by the menu.
2. Add a bounded per-menu `OperationTracker`; every mutation payload carries a positive operation ID and replay/out-of-order validation happens before mutation.
3. Evolve `PlayerStorageData` to codec version-2 fields for timestamps, statistics, deposit rules, pickup mode, and refill templates. Keep all new fields optional in the codec so v1 records remain readable.
4. Add record integrity reports and a `StorageBackupService` that writes registry-aware compressed NBT beneath the world directory using server-generated IDs only.
5. Add independent rule/query parsers and cached metadata, event-driven pickup/refill services, server-side API facades, optional compatibility discovery, diagnostics, and CI/resource validation.

## Feature order

1. Transactions, operation IDs, integrity, invariant tests.
2. Data version 2, legacy migration, backup/restore/export commands.
3. Exact and bulk interaction protocols plus detail/help/navigation UI.
4. Deposit-rule model/editor protocol, persistence, and tests.
5. Automatic pickup and refill services with safe event scheduling.
6. Storage-sourced crafting plans, bounded batch crafting, and destination simulation.
7. Advanced query parser, recent timestamps, statistics, and search-index measurements.
8. Public API, optional compatibility discovery/adapters, debug statistics, CI, and documentation.
9. Full build, tests, GameTests, client/dedicated validation, milestone commits, and pull-request preparation.

## Migration and recovery rules

- Increment database `DATA_VERSION` from 1 to 2 and migrate exactly one version at a time.
- Decode v1 fields unchanged; initialize automation to disabled, rules/refill lists empty, and statistics/timestamps to safe defaults.
- Never lower a tier, quantity, favorite, or revision during migration.
- Recalculate totals from validated positive entries; merge only equal immutable variants.
- Back up v1 raw records before destructive repair or restore. A routine successful optional-field migration is idempotent and does not repeatedly rewrite current records.
- Quarantine unsafe data with its diagnostic context and preserve the original representation whenever individual recovery is possible.
