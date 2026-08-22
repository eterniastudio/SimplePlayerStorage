# SimplePlayerStorage Java API

The Phase 2 API is available from `net.axther.simpleplayerstorage.api`. It is marked experimental so methods may be added before 2.0, but consumers do not need to use implementation or saved-data classes.

## Threading and ownership

Call the API only from authorized server-side code on the owning `MinecraftServer` thread. Off-thread access throws `IllegalStateException`. The API is intentionally unavailable as a client mutation mechanism and does not expose a block inventory, pipe endpoint, mutable entry map, or `PersistentState` object.

Every mutation is an independent simulation-and-commit transaction. Always inspect `accepted()`, `remainder()`, and `rejectionId()`; never treat an earlier simulation as a reservation. Returned lists are immutable and every returned `ItemStack` is a defensive copy.

## Example

```java
MinecraftServer server = player.level().getServer();
SimplePlayerStorageApi api = SimplePlayerStorageApi.get(server);

PlayerStorageView view = api.getOrCreateView(player.getUUID());
StorageTransferResult simulation = api.transactions(player.getUUID())
        .simulateInsertion(stack, stack.getCount());
if (simulation.accepted() == stack.getCount()) {
    StorageTransferResult committed = api.transactions(player.getUUID())
            .insert(stack, stack.getCount());
    stack.shrink(Math.toIntExact(committed.accepted()));
}
```

Use `findView` for a non-creating lookup. `PlayerStorageView` is live and rechecks the server thread on every read. `registerChangeListener` returns an `AutoCloseable` registration; listeners are read-only, execute on the server thread, and should return quickly.

## Extension points

Custom deposit predicates are registered by identifier. A rule with match type `CUSTOM_PREDICATE` stores an operand such as `example:valuable minimum=10`; the predicate receives a defensive stack and the text after its identifier.

`StorageCompatibilityProvider` registers optional player-slot or recipe-viewer adapters. Put implementations that reference optional-mod classes in isolated compatibility packages and register them only after Fabric Loader confirms the mod is present. Duplicate identifiers fail fast.

## Compatibility policy

The `api` package is the supported integration boundary. Types under `storage`, `menu`, `network`, `transaction`, `api.internal`, and other implementation packages are not API. Phase 2 may add methods and records; incompatible changes to existing API signatures require release notes and a major-version change after 2.0.
