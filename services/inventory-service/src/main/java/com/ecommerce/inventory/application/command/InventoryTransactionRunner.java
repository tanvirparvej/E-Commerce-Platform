package com.ecommerce.inventory.application.command;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.function.Supplier;

/**
 * Executes inventory mutations inside a Spring-managed ACID database transaction,
 * allowing distributed Redisson locks to wrap the entire transaction boundary.
 */
@Component
public class InventoryTransactionRunner {

    @Transactional
    public <T> T runInTransaction(Supplier<T> action) {
        return action.get();
    }

    @Transactional
    public void runInTransaction(Runnable action) {
        action.run();
    }
}
