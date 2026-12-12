package rip.vantage.commons.util.time;

public class StopWatch {
    /**
     * 跨线程使用很常见（Netty 线程 aX()、主线程 T() 判断），裸 long 在 32 位 JVM 上还可能撕裂；
     * volatile 只加一次内存屏障，开销可忽略。
     */
    public volatile long millis;

    public StopWatch() {
        this.aX();
    }

    public boolean T(long var1) {
        return System.currentTimeMillis() - var1 >= this.millis;
    }

    public void aX() {
        this.millis = System.currentTimeMillis();
    }

    public long getElapsedTime() {
        return System.currentTimeMillis() - this.millis;
    }

    public void setMillis(long var1) {
        this.millis = var1;
    }
}
