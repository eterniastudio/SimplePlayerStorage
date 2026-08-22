# SimplePlayerStorage Phase 2

## Summary

This branch completes the Phase 2 production-hardening pass on the Minecraft 26.2 Fabric implementation: replay-safe shared transactions, version-2 persistence and recovery, exact/bulk interactions, rules and automation, storage-backed bounded crafting, advanced discovery/statistics UI, extension API, compatibility discovery, performance coverage, and CI/release documentation.

## Architecture and security

- All mutation payloads validate the active container/session, expected revision, positive monotonic operation ID, enum/index/quantity bounds, and destination capacity. The client never chooses an authoritative stored variant.
- `PlayerStorageData` version 2 preserves v1 tier, variants, quantities, favorites, and monotonic revisions. Per-entry decode quarantine prevents one malformed variant from discarding a record.
- Compressed NBT backups use server-generated path-safe IDs, rotation, safety gates before clear/repair/restore, and a one-snapshot-per-tick periodic scheduler with two-job async cap.
- Pickup/refill/crafting and menu actions share simulation-before-commit transfer services. Batch craft revalidates every iteration and obeys the server limit.
- `net.axther.simpleplayerstorage.api` exposes only defensive views and server-thread transactions; it does not expose mutable saved data or a pipe/block inventory.

## Player and operator changes

- Shift-right exact withdrawals; Ctrl-left bulk selection; Alt-click exact allow/deny and selected-hotbar refill toggles.
- Pickup modes plus configurable held `B` bypass; bounded hotbar refill; advanced query fields and inline sorting; in-game help and statistics.
- Storage-backed `1 / S / M` crafting to cursor, inventory, or storage.
- Integrity check/repair, backup create/list/inspect/restore, diagnostic export, and expanded validated server/client configuration.

## Compatibility and performance

- Central classloading-safe discovery covers EMI, REI, Mod Menu, Trinkets, and Fabric Permissions API with every integration optional.
- The executed 1,024-variant advanced search/sort regression measured 7,794 µs on Windows with Java 25.0.3; the test budget is 500,000 µs. See `PERFORMANCE.md`.
- Supported build matrix is Minecraft 26.2, Loader 0.19.3, Fabric API 0.158.0+26.2, and Java 25 only.

## Verification executed

- `clean build`: passed; 70 JUnit tests across 23 suites before the final bypass/rule additions.
- Targeted final tests: automation rule toggles, bypass sequencing, mutation payloads, formatting, and literal translations passed.
- `runGameTest`: dedicated Fabric server started with optional mods absent; all 4 required tests passed.
- `runClient`: reached and joined the integrated development world, loaded 1,589 recipes, migrated a saved v1 record to v2, and opened/closed storage without a crash. The process was intentionally stopped after smoke validation.

The final clean build and GameTest run should be recorded in the PR check results after the last commit.

## Manual screenshot list

1. Main storage with exact withdrawal overlay.
2. Blue bulk-selection outlines and Take button.
3. Craft controls and cursor/inventory/storage destination cycle.
4. Gear settings, help panel, and statistics panel.
5. Backup/integrity command output.

## Known limitations and deferred scope

- Rich list/reorder forms for deposit/refill rules are not bundled; quick exact rules are available in-game and the complete saved models/API support advanced integrations.
- EMI/REI/Mod Menu/Trinkets providers are extension points and discovery only in this artifact; no optional mod is bundled or required.
- Optional-mod combination runs and multiple GUI-scale screenshot passes require those mods/manual visual access and were not claimed here.
- Background auto-crafting, shared/team storage, remote terminals, pipe/block exposure, fluids/energy, and cross-server storage remain explicitly deferred.
