package com.minilink.async;

import com.minilink.model.ClickEvent;
import com.minilink.repository.ClickRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;

public final class ClickEventExecutor {
    private static final Logger logger = LoggerFactory.getLogger(ClickEventExecutor.class);
    private static final ClickRepository clickRepository = new ClickRepository();
    private static final LongAdder rejectedCount = new LongAdder();
    private static volatile ThreadPoolExecutor executor;

    private ClickEventExecutor() {}

    public static synchronized void init() {
        if (executor != null && !executor.isShutdown()) {
            return;
        }
        AtomicInteger threadIndex = new AtomicInteger(1);
        ThreadFactory factory = r -> {
            Thread t = new Thread(r, "click-logger-" + threadIndex.getAndIncrement());
            t.setDaemon(false);
            return t;
        };

        executor = new ThreadPoolExecutor(
                2,                               // corePoolSize
                4,                               // maxPoolSize
                60L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(1000),  // giới hạn RAM hàng đợi
                factory,
                new ThreadPoolExecutor.AbortPolicy()
        );
        logger.info("ClickEventExecutor initialized (core=2, max=4, queue=1000)");
    }

    public static void submit(ClickEvent event) {
        ThreadPoolExecutor pool = executor;
        if (pool == null || pool.isShutdown()) {
            rejectedCount.increment();
            logger.warn("ClickEventExecutor is not running, dropping click for urlId={}", event.urlId());
            return;
        }
        try {
            pool.execute(() -> {
                try {
                    clickRepository.save(event);
                } catch (Exception e) {
                    logger.error("Failed to save click event for urlId={}", event.urlId(), e);
                }
            });
        } catch (RejectedExecutionException e) {
            rejectedCount.increment();
            logger.warn("Click queue full, rejected click for urlId={} (totalRejected={})",
                    event.urlId(), rejectedCount.sum());
        }
    }

    public static synchronized void shutdown() {
        if (executor == null || executor.isShutdown()) {
            return;
        }
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        logger.info("ClickEventExecutor stopped (totalRejected={})", rejectedCount.sum());
    }

    public static long getRejectedCount() {
        return rejectedCount.sum();
    }

    public static int getPendingCount() {
        ThreadPoolExecutor pool = executor;
        return pool == null ? 0 : pool.getQueue().size();
    }

    public static int getActiveThreads() {
        ThreadPoolExecutor pool = executor;
        return pool == null ? 0 : pool.getActiveCount();
    }
}