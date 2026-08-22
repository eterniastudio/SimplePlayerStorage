package net.axther.simpleplayerstorage.api;

@FunctionalInterface
public interface ListenerRegistration extends AutoCloseable {
    @Override
    void close();
}
