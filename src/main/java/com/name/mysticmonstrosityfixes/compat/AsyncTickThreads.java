package com.name.mysticmonstrosityfixes.compat;

/**
 * Identifies the worker threads created by the Async mod ({@code harimt}). Async names its entity
 * tick pool {@code Async-Tick-Pool-Thread-<n>} in {@code ParallelProcessor.setupThreadPool}.
 */
public final class AsyncTickThreads {
    private static final String TICK_POOL_THREAD_PREFIX = "Async-Tick-Pool-Thread-";

    private AsyncTickThreads() {
    }

    public static boolean isAsyncTickThread(Thread thread) {
        return thread != null && thread.getName().startsWith(TICK_POOL_THREAD_PREFIX);
    }
}
