package com.alan.clients.util;

import com.alan.clients.util.interfaces.InstanceAccess;

/**
 * 把状态修改调度到主线程执行。
 *
 * PacketReceiveEvent / PacketSendEvent 在 Netty 线程派发（原版 checkThreadAndEnqueue
 * 要到 processPacket 才切线程，而自定义事件在它之前），此时直接改 thePlayer 的
 * motion/position 属于跨线程写，会和主线程的物理步进打架，表现为被击退后位移被"吃掉"
 * 或抖动。凡是收包监听器里要写玩家/世界状态的，都应当经过这里。
 */
public final class MainThreadUtil implements InstanceAccess {

    private MainThreadUtil() {
    }

    public static void run(Runnable task) {
        if (task == null || aEg == null) {
            return;
        }
        if (aEg.isCallingFromMinecraftThread()) {
            task.run();
        } else {
            aEg.addScheduledTask(task);
        }
    }
}