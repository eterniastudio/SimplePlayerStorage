# Backup and recovery

Backups are compressed, registry-aware NBT under `<world>/simpleplayerstorage/backups/<uuid>/`. Each contains the UUID, non-authoritative name, timestamp, reason, mod/Minecraft/data versions, tier, entries, quantities, preferences, automation rules, and statistics.

Useful commands:

```text
/simpleplayerstorage integrity check [player]
/simpleplayerstorage integrity repair <player> confirm
/simpleplayerstorage backup create <player>
/simpleplayerstorage backup list <player>
/simpleplayerstorage backup inspect <player> <backup-id>
/simpleplayerstorage backup restore <player> <backup-id> confirm
/simpleplayerstorage export <player>
```

Clear, repair, and restore require a successful safety backup when backups are enabled. Restore also backs up the current record first. Backup IDs are server-generated and path validated; never rename files while the server is running.

If a restore fails, leave the world stopped, copy the world again, and inspect the log plus diagnostic export. Do not hand-edit canonical item-component data as JSON. Restore a known compressed NBT backup or the complete world copy.
