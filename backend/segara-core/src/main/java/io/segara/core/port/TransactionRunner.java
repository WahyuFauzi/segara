package io.segara.core.port;

import java.util.function.Supplier;

/**
 * Runs a unit of work inside one database transaction. Implemented by the app
 * module with Spring's transaction manager; core stays framework-free.
 */
public interface TransactionRunner {

    <T> T execute(Supplier<T> work);
}
