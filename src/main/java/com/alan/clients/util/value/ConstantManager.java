package com.alan.clients.util.value;

import com.alan.clients.Client;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.BackendS2CEvent;

public class ConstantManager
{
    @EventLink
    public Listener<BackendS2CEvent> aHd;
    public static double aHb;
    public static float J;


    public ConstantManager() {
        this.aHd = (Listener<BackendS2CEvent>)(var1 -> {
            if (var1.dd() instanceof rip.vantage.commons.packet.impl.server.protection.S2CPacketAuthentication) {
                final rip.vantage.commons.packet.impl.server.protection.S2CPacketAuthentication b = (rip.vantage.commons.packet.impl.server.protection.S2CPacketAuthentication)var1.dd();
                // 鉴权校验只用于从后端同步角度常量。校验失败绝不能杀进程：
                // 旧实现在 IntegrityGuard 校验不通过时直接 System.exit(1)/halt(1)，
                // 换机器/换系统/断网都会让客户端一启动就退出。
                if (!rip.vantage.security.IntegrityGuard.a(b, b.isSuccess())) {
                    System.out.println("[Axtroxx] EC91 (auth packet rejected, continuing in local mode)");
                }
                double d = b.getB();
                float f = b.getC();
                // 只在后端给出合理值时才覆盖，避免 0 值把角度换算搞崩
                if (d != 0.0 && !Double.isNaN(d) && !Double.isInfinite(d)) {
                    ConstantManager.aHb = d;
                }
                if (f != 0.0F && !Float.isNaN(f) && !Float.isInfinite(f)) {
                    ConstantManager.J = f;
                }
            }
        });
        Client.a.e().b((Object)this);
    }

    static {
        ConstantManager.aHb = 6.283185307179586;
        ConstantManager.J = 180.0f;
    }

}
