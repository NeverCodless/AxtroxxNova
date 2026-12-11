package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.client.q;
import net.minecraft.network.play.server.S2DPacketOpenWindow;

/**
 * GommeMode Old，移植自 Augustus Old 模式：
 * 持剑延迟后右键一次并发送 /language，5 秒内收到 45 槽窗口时取消并立即关窗。
 * 与 GommeMode2 - Augustus（New/NewNew/Old 合体）独立。
 */
@ModuleInfo(aliases = {"GommeMode Old - Augustus"}, description = "Old 语言窗口流程（Augustus Old 变体）", category = Category.COMBAT)
public final class GommeModeOldAugustus extends Module {

    private final NumberValue startDelay = new NumberValue("Start Delay", this, 2000.0, 0.0, 10000.0, 50.0);
    private final BooleanValue sameStack = new BooleanValue("Same Stack", this, true);

    private boolean activated;
    private long activatedAt;
    private long windowListenAt;
    private int lastSlot = -1;
    private ItemStack lastHeld;

    @Override
    public void onEnable() {
        this.activated = false;
        this.activatedAt = System.currentTimeMillis();
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (this.activated && (aEg.thePlayer.inventory.currentItem != this.lastSlot
                || aEg.thePlayer.isBlocking()
                || this.sameStack.wo() && held != this.lastHeld)
                && held != null && held.getItem() instanceof ItemSword) {
            this.activated = false;
            this.activatedAt = System.currentTimeMillis();
        }
        if (!this.activated && held != null && held.getItem() instanceof ItemSword && aEg.currentScreen == null
                && System.currentTimeMillis() - this.activatedAt >= this.startDelay.wo().longValue()) {
            aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
            aEg.thePlayer.stopUsingItem();
            aEg.thePlayer.sendChatMessage("/language");
            this.activated = true;
            this.windowListenAt = System.currentTimeMillis();
        }
        this.lastHeld = held;
        this.lastSlot = aEg.thePlayer.inventory.currentItem;
    };

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (!(event.getPacket() instanceof S2DPacketOpenWindow)
                || System.currentTimeMillis() - this.windowListenAt > 5000L || ((S2DPacketOpenWindow) (event.getPacket())).getSlotCount() != 45) {
            return;
        }
        event.setCancelled(true);
        PacketUtil.sendNoEvent(new q(((S2DPacketOpenWindow) (event.getPacket())).getWindowId()));
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.activated = false;
        this.activatedAt = System.currentTimeMillis();
    };
}