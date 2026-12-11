package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.network.play.client.C03PacketPlayer;

/**
 * AntiFire，移植自 Augustus：
 * 着火时发送额外 C03 包，加快客户端侧灭火判定。
 */
@ModuleInfo(aliases = {"AntiFire - Augustus"}, description = "着火时快速发包（移植自 Augustus）", category = Category.PLAYER)
public final class AntiFireAugustus extends Module {

    private final BooleanValue onlyOnGround = new BooleanValue("OnlyOnGround", this, false);
    private final NumberValue maxPacketsPerTick = new NumberValue("MaxPacketsPerTick", this, 20.0, 0.0, 100.0, 1.0);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || !aEg.thePlayer.isBurning()) {
            return;
        }
        if (this.onlyOnGround.wo() && !aEg.thePlayer.onGround) {
            return;
        }
        for (int i = 0; i < this.maxPacketsPerTick.wo().intValue(); i++) {
            PacketUtil.sendNoEvent(new C03PacketPlayer(aEg.thePlayer.onGround));
        }
    };
}
