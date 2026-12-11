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
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.network.play.client.q;
import net.minecraft.network.play.server.S2DPacketOpenWindow;

/**
 * GommeMode2，移植自 Augustus：
 * 持剑延迟后右键一次并触发 /language（Old/New）或背包开关序列（NewNew），
 * 监听 5 秒内 45 槽服务端窗口并关闭/取消。New 模式持续恢复移动键，避免窗口卡输入。
 * 这是服务器特定行为，非通用战斗增益。
 */
@ModuleInfo(aliases = {"GommeMode2 - Augustus"}, description = "Gomme 服务器语言窗口流程（移植自 Augustus）", category = Category.COMBAT)
public final class GommeMode2Augustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("NewNew")).add(new SubMode("New")).add(new SubMode("Old")).setDefault("New");
    private final NumberValue startDelay = new NumberValue("Start Delay", this, 2000.0, 0.0, 10000.0, 50.0);
    private final BooleanValue sameStack = new BooleanValue("Same Stack", this, true);
    private final BooleanValue noStopMove = new BooleanValue("No Stop Move", this, true);

    private boolean activated;
    private long activatedAt;
    private long windowListenAt;
    private int lastSlot = -1;
    private ItemStack lastHeld;
    private volatile int pendingWindowId = Integer.MIN_VALUE;

    @Override
    public void onEnable() {
        this.activated = false;
        this.pendingWindowId = Integer.MIN_VALUE;
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (this.activated && (aEg.thePlayer.inventory.currentItem != this.lastSlot
                || aEg.thePlayer.isBlocking() || this.sameStack.wo() && held != this.lastHeld)) {
            this.activated = false;
            this.activatedAt = System.currentTimeMillis();
        }
        if (!this.activated && held != null && held.getItem() instanceof ItemSword && aEg.currentScreen == null
                && System.currentTimeMillis() - this.activatedAt >= this.startDelay.wo().longValue()) {
            aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
            aEg.thePlayer.stopUsingItem();
            if ("NewNew".equals(this.mode.wo().getName())) {
                PacketUtil.sendNoEvent(new C16PacketClientStatus(C16PacketClientStatus.EnumState.OPEN_INVENTORY_ACHIEVEMENT));
                aEg.displayGuiScreen(new GuiInventory(aEg.thePlayer));
                aEg.thePlayer.closeScreen();
            } else {
                aEg.thePlayer.sendChatMessage("/language");
            }
            this.activated = true;
            this.windowListenAt = System.currentTimeMillis();
        }
        if ("New".equals(this.mode.wo().getName()) && this.pendingWindowId != Integer.MIN_VALUE
                && aEg.thePlayer.openContainer.windowId == this.pendingWindowId) {
            aEg.displayGuiScreen(null);
            PacketUtil.sendNoEvent(new q(this.pendingWindowId));
            this.pendingWindowId = Integer.MIN_VALUE;
        }
        if ("New".equals(this.mode.wo().getName()) && this.noStopMove.wo() && aEg.currentScreen == null) {
            this.restoreMovementKeys();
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
        this.pendingWindowId = ((S2DPacketOpenWindow) (event.getPacket())).getWindowId();
        if ("Old".equals(this.mode.wo().getName())) {
            event.setCancelled(true);
            PacketUtil.sendNoEvent(new q(((S2DPacketOpenWindow) (event.getPacket())).getWindowId()));
        }
    };

    private void restoreMovementKeys() {
        this.restore(aEg.gameSettings.keyBindForward);
        this.restore(aEg.gameSettings.keyBindBack);
        this.restore(aEg.gameSettings.keyBindRight);
        this.restore(aEg.gameSettings.keyBindLeft);
        this.restore(aEg.gameSettings.keyBindSneak);
        this.restore(aEg.gameSettings.keyBindJump);
        this.restore(aEg.gameSettings.cgG);
    }

    private void restore(KeyBinding key) {
        KeyBinding.setKeyBindState(key.getKeyCode(), GameSettings.isKeyDown(key));
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.activated = false;
        this.pendingWindowId = Integer.MIN_VALUE;
        this.activatedAt = System.currentTimeMillis();
    };
}
