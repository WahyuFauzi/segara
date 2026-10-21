package io.segara.core.support;

import io.segara.core.port.TransactionRunner;

import java.util.function.Supplier;

public class DirectTransactionRunner implements TransactionRunner {

    @Override
    public <T> T execute(Supplier<T> work) {
        return work.get();
    }
}
