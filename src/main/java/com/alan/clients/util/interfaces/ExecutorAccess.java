package com.alan.clients.util.interfaces;

import com.alan.clients.util.ThreadUtil;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public interface ExecutorAccess {
    /**
     * 后台任务线程池一律用守护线程：Minecraft 1.8.9 退出不调 System.exit，
     * 默认 ThreadFactory 产出非守护线程，关游戏时只要池里还有线程 JVM 就不会退出。
     * 线程名带前缀，jstack/崩溃报告里能直接认出是本客户端的后台任务。
     */
    Executor aMR = Executors.newFixedThreadPool(
            Math.max(1, Math.min(2, Runtime.getRuntime().availableProcessors() - 1)),
            ThreadUtil.daemon("Axtroxx-Worker"));
}
