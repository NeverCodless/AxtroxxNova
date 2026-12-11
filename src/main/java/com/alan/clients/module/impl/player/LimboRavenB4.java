package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;

/**
 * Limbo，移植自 RavenB4：
 * 发送空方块放置包让服务端把玩家送进 limbo，发送后模块自动关闭。
 */
@ModuleInfo(aliases = {"Limbo - RavenB4"}, description = "进入 limbo（移植自 RavenB4）", category = Category.PLAYER)
public final class LimboRavenB4 extends Module {

    private final BooleanValue lock = new BooleanValue("Lock", this, false);
    private boolean sent;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (this.sent || aEg.thePlayer == null) {
            return;
        }
        this.sent = true;
        PacketUtil.send(new C08PacketPlayerBlockPlacement());
        this.toggle();
    };

    @Override
    public void onEnable() {
        this.sent = false;
        if (this.lock.wo()) {
            ChatUtil.d("Disable 'Lock' to enable Limbo.");
            this.toggle();
        }
    }

    @Override
    public void onDisable() {
        this.sent = false;
    }
}
