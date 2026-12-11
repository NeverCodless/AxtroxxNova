package com.alan.clients.security.impl;

import com.alan.clients.security.CrashCheck;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

public final class TeleportCheck extends CrashCheck {
    public TeleportCheck() {
        super("Large Teleport", "Detects ridiculous teleports");
    }

    @Override
    public boolean handle(Packet<?> packet) {
        return !(packet instanceof S08PacketPlayerPosLook)
            ? false
            : Math.abs(((S08PacketPlayerPosLook) (packet)).x) > 1.0E9 || Math.abs(((S08PacketPlayerPosLook) (packet)).y) > 1.0E9 || Math.abs(((S08PacketPlayerPosLook) (packet)).z) > 1.0E9;
    }
}
