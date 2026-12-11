package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.render.NotificationComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/** 附近玩家手持末影珍珠时提示，同一玩家按冷却去重。 */
@ModuleInfo(aliases = {"EnderPearlNotify"}, description = "末影珍珠手持提示（Augustus 参考）", category = Category.COMBAT)
public final class EnderPearlNotify extends Module {
    private final BooleanValue deadPlayers = new BooleanValue("Dead Players", this, true);
    private final BooleanValue chat = new BooleanValue("Chat", this, true);
    private final BooleanValue toast = new BooleanValue("Toast", this, true);
    private final NumberValue cooldown = new NumberValue("Delay (ms)", this, 4000.0, 500.0, 10000.0, 100.0);
    private final Map<String, Long> notified = new HashMap<>();
    private long nextScan;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < this.nextScan) {
            return;
        }
        this.nextScan = now + 100L;
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player instanceof EntityPlayerSP || player == null || (!this.deadPlayers.wo() && player.isDead)) {
                continue;
            }
            ItemStack held = player.getHeldItem();
            if (held == null || held.getItem() != Items.ender_pearl) {
                continue;
            }
            Long until = this.notified.get(player.getName());
            if (until != null && until > now) {
                continue;
            }
            this.notify(player.getName());
            this.notified.put(player.getName(), now + this.cooldown.wo().longValue());
        }
    };

    private void notify(String name) {
        String message = name + " has an Ender Pearl in their hand!";
        if (this.chat.wo()) {
            ChatUtil.b(message);
        }
        if (this.toast.wo()) {
            NotificationComponent.a("EnderPearl", message, 2000);
        }
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.notified.clear();

    @Override
    public void onDisable() {
        this.notified.clear();
    }
}