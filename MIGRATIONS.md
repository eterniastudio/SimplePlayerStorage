# Data migrations

The canonical saved-data version is 2. Version 1 records migrate in place when the global database loads.

Version 1 tier, revision, deposit sequence, exact item variants, quantities, and favorites are retained. Version 2 initializes missing rule lists, refill rules, pickup mode, timestamps, and compact statistics to disabled or empty defaults. Migration is idempotent and logs checked, migrated, current, failed, and quarantined counts.

Malformed player records remain as raw dynamic data. Malformed individual entries are quarantined while valid entries continue loading. The serializer re-emits retained material so a routine save does not silently erase recovery evidence.

Before upgrading a production world:

1. Stop the server and copy the complete world directory.
2. Keep backups enabled and verify `simpleplayerstorage/backups` is writable.
3. Start once, review the migration report, then run `/simpleplayerstorage integrity check <player>` on important records.
4. Do not downgrade a world after version 2 data has been saved unless restoring the full pre-upgrade world copy.
