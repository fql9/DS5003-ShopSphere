package com.shop.service;

import org.springframework.stereotype.Component;

import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Serializes checkout requests with the same user/key inside this application instance.
 * SQLite is configured as the local single-writer database, so a fixed stripe set avoids
 * unbounded per-key lock retention while keeping unrelated checkouts independent.
 */
@Component
public class CheckoutKeyLock {

    private static final int STRIPE_COUNT = 256;
    private final ReentrantLock[] stripes = new ReentrantLock[STRIPE_COUNT];

    public CheckoutKeyLock() {
        for (int i = 0; i < stripes.length; i++) {
            stripes[i] = new ReentrantLock();
        }
    }

    public <T> T withLock(Long userId, String checkoutKey, Supplier<T> action) {
        int hash = 31 * userId.hashCode() + checkoutKey.hashCode();
        ReentrantLock lock = stripes[Math.floorMod(hash, stripes.length)];
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }
}
