package com.cangshu.framework.manager;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 异步任务管理器：日志等旁路操作在虚拟线程池中延迟执行，不阻塞请求线程。
 */
@Slf4j
public class AsyncManager {

    private static final AsyncManager INSTANCE = new AsyncManager();

    private static final long DEFAULT_DELAY_MILLIS = 10;

    private static final int ASYNC_CORE_POOL_SIZE = 4;

    private final ScheduledExecutorService executor = new ScheduledThreadPoolExecutor(
            ASYNC_CORE_POOL_SIZE, Thread.ofVirtual().name("cangshu-async-", 0).factory());

    private AsyncManager() {
    }

    public static AsyncManager me() {
        return INSTANCE;
    }

    /** 延迟 10ms 执行任务（延迟是为了让请求线程先完成响应） */
    public void execute(Runnable task) {
        executor.schedule(wrap(task), DEFAULT_DELAY_MILLIS, TimeUnit.MILLISECONDS);
    }

    /** 关闭线程池 */
    public void shutdown() {
        executor.shutdown();
    }

    private Runnable wrap(Runnable task) {
        return () -> {
            try {
                task.run();
            } catch (Exception e) {
                log.error("异步任务执行失败", e);
            }
        };
    }
}