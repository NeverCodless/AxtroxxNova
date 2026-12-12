package com.alan.clients.protection;

import com.alan.clients.Client;
import com.alan.clients.compat.ProtectionToggles;
import com.alan.clients.module.api.manager.ModuleManager;
import com.alan.clients.protection.check.ProtectionCheck;
import com.alan.clients.protection.check.api.McqBFVadWB;
import com.alan.clients.protection.check.impl.McqBGGeaWB;
import com.alan.clients.protection.check.impl.ProxyClearCheck;
import com.alan.clients.protection.check.impl.ProtectionThreadCheck;
import java.io.InputStream;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import lombok.Generated;
import sun.misc.Unsafe;

public final class ProtectionManager {
    private List<String> inputArguments;
    private ProtectionCheck[] checks;
    private Thread checkThread;
    private boolean initialized;

    public ProtectionManager() {
    }

    public void init() {
        //add code
        if (!ProtectionToggles.checks()) {
            return;
        }
        // Android(Pojav)/无 Unsafe 的 JVM 上这些检查毫无意义且会 hang/崩，直接跳过
        if (System.getProperty("java.vm.name", "").toLowerCase().contains("dalvik")
                || System.getProperty("java.runtime.name", "").toLowerCase().contains("android")) {
            return;
        }

        try {
            this.inputArguments = ManagementFactory.getRuntimeMXBean().getInputArguments();
            this.checks = new ProtectionCheck[]{new ProtectionThreadCheck(), new McqBGGeaWB(), new ProxyClearCheck()};
            this.runChecks(McqBFVadWB.INITIALIZE);
            if (this.checks.length == 0) {
                Client.a.a((ModuleManager)null);
            }

            this.checkThread = new Thread(() -> {
                while (true) {
                    try {
                        this.runChecks(McqBFVadWB.REPETITIVE);
                        Thread.sleep(1000L);
                    } catch (Throwable throwable1) {
                        this.oc();
                    }
                }
            });
            // 常驻巡检线程设成守护：否则关游戏后这个死循环会一直吊着 JVM 不退出
            this.checkThread.setDaemon(true);
            this.checkThread.start();
            if (this.initialized) {
                this.oc();
            } else {
                this.initialized = true;
            }

            this.runChecks(McqBFVadWB.POST_INITIALIZE);
        } catch (Throwable throwable) {
            this.oc();
        }
    }

    public void runChecks(McqBFVadWB mcqBFVadWB) {
        try {
            for (ProtectionCheck protectionCheck : this.checks) {
                if (protectionCheck.getTrigger() == mcqBFVadWB && protectionCheck.check()) {
                    this.hang();
                }
            }
        } catch (Throwable throwable) {
            this.oc();
        }
    }

    public void hang() {
        // 原实现是纯 CPU 空转，会把机器卡死；改成 sleep 循环，至少不抢 CPU
        while (true) {
            try {
                Thread.sleep(60000L);
            } catch (InterruptedException interruptedexception) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    public void oc() {
        if (!this.isTampered()) {
            this.oe();
        }

        while (true) {
            try {
                char[] achar = new char[]{'t', 'h', 'e', 'U', 'n', 's', 'a', 'f', 'e'};
                Field field = Unsafe.class.getDeclaredField(new String(achar));
                field.setAccessible(true);
                Unsafe unsafe = (Unsafe)field.get(null);
                long i = 0L;

                while (true) {
                    unsafe.setMemory(i, Long.MAX_VALUE, (byte)-128);
                    i++;
                }
            } catch (Throwable throwable) {
                this.oc();
                this.hang();
            }
        }
    }

    private boolean isTampered() {
        //add code
        if (!ProtectionToggles.nameProbes()) {
            return true;
        }

        try {
            try {
                this.getClass().getDeclaredMethod("crash");
            } catch (NoSuchMethodException nosuchmethodexception) {
                return true;
            }

            String s = "/" + this.getClass().getName().replace('.', '/') + ".class";
            InputStream inputstream = this.getClass().getResourceAsStream(s);
            if (inputstream == null) {
                return true;
            }

            byte[] abyte = org.apache.commons.io.IOUtils.toByteArray(inputstream);
            inputstream.close();
            if (abyte.length < 50) {
                return false;
            }

            HashSet hashset = new HashSet();

            for (byte b0 : abyte) {
                hashset.add(b0);
            }

            return hashset.size() >= 5;
        } catch (Throwable throwable) {
            return true;
        }
    }

    private void oe() {
        try {
            System.exit(-1);
        } catch (Throwable throwable2) {
        }

        try {
            Runtime.getRuntime().halt(-1);
        } catch (Throwable throwable1) {
        }

        try {
            Class oclass = Class.forName("sun.misc.Unsafe");
            Field field = oclass.getDeclaredField(new String(new char[]{'t', 'h', 'e', 'U', 'n', 's', 'a', 'f', 'e'}));
            field.setAccessible(true);
            Object object = field.get(null);
            oclass.getMethod("putLong", long.class, long.class).invoke(object, 0L, 0L);
        } catch (Throwable throwable) {
        }

        this.hang();
    }

    @Generated
    public List<String> getInputArguments() {
        return this.inputArguments;
    }

    @Generated
    public ProtectionCheck[] getChecks() {
        return this.checks;
    }

    @Generated
    public Thread oh() {
        return this.checkThread;
    }

    @Generated
    public boolean oi() {
        return this.initialized;
    }
}
