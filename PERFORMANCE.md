# Performance

## Targets and safeguards

- Exact insert/extract uses hash lookup and does not scan all variants.
- Search and sorting may scan the current player's entries, but query length, expression complexity, page entries, and encoded page bytes are bounded.
- Automatic pickup evaluates only the picked-up entity; hotbar refill checks online players with saved rules and never scans every stored entry for exact-variant rules.
- Periodic backups snapshot at most one player per tick. Compressed file I/O runs on one virtual thread with at most two in-flight jobs.
- Batch crafting revalidates each recipe iteration and is capped by `batchCraftLimit`.

## Executed measurement

Measured on 2026-08-22 on Windows, Java 25.0.3, Gradle 9.7, Minecraft 26.2 mappings. `StoragePerformanceTest` warmed the query once, then parsed, filtered, name-sorted, and paged 1,024 distinct vanilla variants.

| Scenario | Result | Regression budget |
|---|---:|---:|
| Advanced search + sort, 1,024 variants | 7,794 µs | 500,000 µs |

This is a development regression measurement, not a universal latency guarantee. Run it with:

```powershell
.\gradlew.bat test --tests net.axther.simpleplayerstorage.performance.StoragePerformanceTest --info
```

Do not update the recorded result without executing the benchmark on the stated environment and recording the new environment.
