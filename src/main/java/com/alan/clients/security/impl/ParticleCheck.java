package com.alan.clients.security.impl;

import com.alan.clients.security.CrashCheck;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S2APacketParticles;

public final class ParticleCheck extends CrashCheck {
    private int particles;

    public ParticleCheck() {
        super("ParticleCheck", "Server attempted to crash the client with a large amount of particles");
    }

    @Override
    public boolean handle(Packet<?> packet) {
        if (!(packet instanceof S2APacketParticles)) {
            return false;
        }
        this.particles = this.particles + ((S2APacketParticles) (packet)).getParticleCount();
        this.particles -= 6;
        this.particles = Math.min(this.particles, 150);
        return this.particles > 100
            || ((S2APacketParticles) (packet)).getParticleCount() < 1
            || Math.abs(((S2APacketParticles) (packet)).getParticleCount()) > 20
            || ((S2APacketParticles) (packet)).getParticleSpeed() < 0.0F
            || ((S2APacketParticles) (packet)).getParticleSpeed() > 1000.0F;
    }
}
