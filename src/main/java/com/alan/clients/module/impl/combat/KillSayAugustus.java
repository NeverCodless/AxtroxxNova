package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.KillEvent;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.BoundsNumberValue;
import com.alan.clients.value.impl.StringValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

/**
 * KillSay，移植自 Augustus：
 * 击杀目标后按模板发出提示，支持 {name}（目标名）与 {kills}（本次会话击杀数）占位符。
 * 默认仅本地提示；可切换为发送到服务器（谨慎，避免刷屏）。
 */
@ModuleInfo(aliases = {"KillSay - Augustus"}, description = "击杀提示/连杀数（移植自 Augustus）", category = Category.COMBAT)
public final class KillSayAugustus extends Module {

    private final StringValue message = new StringValue("Message", this, "Killed {name}! ({kills})");
    private final BooleanValue onlyPlayers = new BooleanValue("Only Players", this, true);
    private final BooleanValue sendToServer = new BooleanValue("Send To Server", this, false);
    private final BoundsNumberValue delay = new BoundsNumberValue("Delay (ms)", this, 0, 0, 0, 4000, 50);
    private final BooleanValue inInventory = new BooleanValue("In Inventory", this, false);

    private int kills;
    private volatile String pending;
    private volatile long sendAt;

    @EventLink
    public final Listener<KillEvent> onKill = event -> {
        Entity entity = event.getEntity();
        if (entity == null) {
            return;
        }
        if (this.onlyPlayers.wo() && !(entity instanceof EntityPlayer)) {
            return;
        }
        String template = this.message.wo();
        if (template == null || template.isEmpty()) {
            return;
        }
        this.kills++;
        // 入队延迟发送，对齐参考的 Delay/InInv；Delay 默认 0 即下一 tick 立即发
        this.pending = template.replace("{name}", entity.getName()).replace("{kills}", String.valueOf(this.kills));
        this.sendAt = System.currentTimeMillis() + this.delay.wv().longValue();
    };

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        String text = this.pending;
        if (text == null || aEg.thePlayer == null) {
            return;
        }
        if (!this.inInventory.wo() && aEg.currentScreen != null) {
            return;
        }
        if (System.currentTimeMillis() < this.sendAt) {
            return;
        }
        this.pending = null;
        if (this.sendToServer.wo()) {
            aEg.thePlayer.sendChatMessage(text);
        } else {
            ChatUtil.b(text);
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.kills = 0;

    @Override
    public void onEnable() {
        this.kills = 0;
        this.pending = null;
    }

    @Override
    public void onDisable() {
        this.kills = 0;
        this.pending = null;
    }
}