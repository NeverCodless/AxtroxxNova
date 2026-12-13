package com.alan.clients.util;

public class ThreadUtil {
    public ThreadUtil() {
    }

    public static void k(long var0) {
        try {
            Thread.sleep(var0);
        } catch (InterruptedException interruptedexception) {
        }
    }

    /**
     * 后台线程统一用守护线程：Minecraft 1.8.9 退出不调 System.exit，
     * 只要有一个非守护池线程活着，关掉游戏后 java 进程就不会结束。
     */
    public static java.util.concurrent.ThreadFactory daemon(String name) {
        return runnable -> daemonThread(name, runnable);
    }

    /** 一次性后台任务统一入口：守护线程 + 可读线程名。 */
    public static Thread daemonThread(String name, Runnable runnable) {
        Thread thread = new Thread(runnable, name);
        thread.setDaemon(true);
        return thread;
    }
}