package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C16PacketClientStatus;

/**
 * ReverseAutoArmor，移植自 Augustus：
 * 打开背包后延迟逐个把 5–8 号护甲槽脱下（shift-click 或 Drop），可选自动开背包（Bot）。
 * 与 AutoArmor - Augustus 相反：这个专门卸甲。
 */
@ModuleInfo(aliases = {"ReverseAutoArmor - Augustus"}, description = "自动卸下护甲（移植自 Augustus）", category = Category.COMBAT)
public final class ReverseAutoArmorAugustus extends Module {

    private final NumberValue startDelay = new NumberValue("Start Delay", this, 200.0, 0.0, 400.0, 10.0);
    private final NumberValue delay = new NumberValue("Delay", this, 90.0, 0.0, 400.0, 10.0);
    private final BooleanValue drop = new BooleanValue("Drop", this, false);
    private final BooleanValue bot = new BooleanValue("Bot", this, false);

    private long inventoryOpenedAt;
    private long lastAction;
    private boolean openedByBot;

    @Override
    public void onEnable() {
        this.inventoryOpenedAt = System.currentTimeMillis();
        this.lastAction = 0L;
        this.openedByBot = false;
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.bot.wo() && aEg.currentScreen == null && aEg.thePlayer.ticksExisted == 10) {
            for (int i = 5; i < 9; i++) {
                if (aEg.thePlayer.inventoryContainer.getSlot(i).getStack() != null) {
                    PacketUtil.sendNoEvent(new C16PacketClientStatus(C16PacketClientStatus.EnumState.OPEN_INVENTORY_ACHIEVEMENT));
                    aEg.displayGuiScreen(new GuiInventory(aEg.thePlayer));
                    this.openedByBot = true;
                    break;
                }
            }
        }
        if (!(aEg.currentScreen instanceof GuiInventory)) {
            this.inventoryOpenedAt = System.currentTimeMillis();
            if (this.openedByBot) {
                this.openedByBot = false;
            }
            return;
        }
        if (System.currentTimeMillis() - this.inventoryOpenedAt < this.startDelay.wo().longValue()
                || System.currentTimeMillis() - this.lastAction < this.delay.wo().longValue()) {
            return;
        }
        boolean any = false;
        for (int i = 5; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(i).getStack();
            if (stack == null) {
                continue;
            }
            any = true;
            this.lastAction = System.currentTimeMillis();
            if (this.drop.wo()) {
                aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, i, 1, 4, aEg.thePlayer);
            } else {
                aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, i, 0, 1, aEg.thePlayer);
            }
            return;
        }
        if (!any && this.openedByBot) {
            aEg.thePlayer.closeScreen();
            this.openedByBot = false;
        }
    };

    @Override
    public void onDisable() {
        this.openedByBot = false;
    }
}