# SimplePlayerStorage implementation plan

## Repository audit

- Minecraft: 26.2 (stable; preserved)
- Fabric Loader: 0.19.3
- Fabric API: 0.158.0+26.2
- Fabric Loom: 1.18.0-alpha.16
- Mappings: official Mojang mappings; Fabric publishes no Yarn mappings for 26.2
- Java: 25
- Gradle: 9.7.0
- Existing package: `net.axther.simpleplayerstorage`
- Existing license: `LICENSE.txt` (preserved unchanged)

The initial template did not build from its declared environment. It omitted the
Gradle wrapper launchers/JAR, declared Java 21 although Loom 1.18 requires Java
25, used Gradle 9.2.1 although this Loom build targets the Gradle 9.7 plugin API,
and declared 1.21.11 Yarn mappings for Minecraft 26.2 even though no 26.2 Yarn
artifact exists.

## Milestones

1. **Complete** — Restore a reproducible Gradle 9.7/Java 25 wrapper build.
2. **Complete** — Immutable variants, independent capacities, simulation/commit operations, upgrades, and unit tests.
3. **Complete** — UUID-keyed global saved data, data versioning, defensive decoding, and corrupt-record retention.
4. **Complete** — Four sequential upgrade items, replaceable recipes, models, original textures, translations, and creative-tab entries.
5. **Complete** — Server-approved menu opening, bounded payloads, nonce/sync/revision validation, and real player/crafting/upgrade slots.
6. **Complete** — Native-style 12-column virtual grid, 2–4 visible rows, live search, stable sorting, mouse wheel, draggable scrollbar, tooltips, and capacity status.
7. **Complete** — Cursor/inventory/bulk transfers, exact remainders, favorites including empty favorites, vanilla crafting, exact refill, and safe close/clear behavior.
8. **Complete** — Validated server/client JSON configuration, in-screen client options, and permission-protected commands.
9. **Complete** — Packet/session hardening, configured variant-size limits, unit coverage, Fabric GameTests, dedicated GameTest server, and real-client smoke validation.
10. **Complete** — README, changelog, credits, architecture, clean build/release verification, and release report.

## Deferred optional integrations

EMI, REI, Mod Menu, player-model preview, offline-player command targeting,
shared storage, fluid storage, automation, and external storage-network bridges
remain optional and are not hard dependencies. The first release intentionally
uses no optional integration dependency.
