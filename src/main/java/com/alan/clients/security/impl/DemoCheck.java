package com.alan.clients.security.impl;

import com.alan.clients.security.CrashCheck;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S2BPacketChangeGameState;

public final class DemoCheck extends CrashCheck {
    public DemoCheck() {
        super("Demo Check", "Server attempted to prevent gameplay with a demo screen");
    }

    @Override
    public boolean handle(Packet<?> packet) {
        return !(packet instanceof S2BPacketChangeGameState)
            ? false
            : ((S2BPacketChangeGameState) (packet)).getGameState() == 5 && ((S2BPacketChangeGameState) (packet)).func_149137_d() == 0.0F;
    }
}
