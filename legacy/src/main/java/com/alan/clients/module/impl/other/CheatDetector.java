package com.alan.clients.module.impl.other;

import com.alan.clients.Client;
import com.alan.clients.anticheat.alert.AlertManager;
import com.alan.clients.anticheat.data.PlayerData;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import lombok.Generated;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;

@ModuleInfo(aliases = "module.other.cheatdetector.name", description = "module.other.cheatdetector.description", category = Category.PLAYER)
public final class CheatDetector extends Module {
    private final AlertManager alertManager = new AlertManager();
    public ModeValue alertType = new ModeValue("Alert Type", this).add(new SubMode("ClientSide")).add(new SubMode("ServerSide")).setDefault("ClientSide");
    @EventLink
    public final Listener<PreMotionEvent> onPreMotionEvent = var0 -> Client.a.n().incrementTick();
    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceiveEvent = var0 -> {
        for (PlayerData data : Client.a.n().playerMap.values()) {
            if (data != null) {
                try {
                    data.handle(var0.getPacket());
                } catch (NullPointerException ignored) {
                }
            }
        }
    };

    public CheatDetector() {
    }

    @Override
    public void onDisable() {
        Client.a.n().playerMap.clear();
    }

    @Override
    public void onEnable() {
        if (aEg.theWorld != null) {
            Client.a.n().playerMap.clear();
            for (Entity entity : aEg.theWorld.playerEntities) {
                if (entity instanceof EntityOtherPlayerMP && entity != aEg.thePlayer) {
                    Client.a.n().H().b((EntityOtherPlayerMP)entity);
                }
            }
        }
    }

    @Generated
    public AlertManager getAlertManager() {
        return this.alertManager;
    }
}
