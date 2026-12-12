package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.gui.inventory.GuiContainer;
import org.lwjgl.input.Mouse;

/**
 * InventoryClicker，移植自 Myau：
 * 在箱子/背包界面按住左键超过 N tick 后，每个 tick 重复触发当前槽位的点击。
 * 直接调用 GuiContainer.mouseClicked（此版本是 public），不需要 Mixin/反射。
 */
@ModuleInfo(aliases = {"InventoryClicker"}, description = "容器内长按左键连续点击（移植自 Myau）", category = Category.PLAYER)
public final class InventoryClicker extends Module {

    private final NumberValue delay = new NumberValue("Ticks", this, 2.0, 0.0, 20.0, 1.0);
    private int ticks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.currentScreen == null) {
            this.ticks = 0;
            return;
        }
        if (!(aEg.currentScreen instanceof GuiContainer)) {
            this.ticks = 0;
            return;
        }
        if (!Mouse.isButtonDown(0)) {
            this.ticks = 0;
            return;
        }
        if (++this.ticks <= this.delay.wo().intValue()) {
            return;
        }
        // 必须用 Mouse.getX/getY（当前光标）；getEventX/getEventY 只在事件轮询时有效，
        // 每 tick 调用会拿到 0 或上一次事件的过期坐标，导致点错槽位。
        int mouseX = Mouse.getX() * ((GuiContainer) (aEg.currentScreen)).width / aEg.displayWidth;
        int mouseY = ((GuiContainer) (aEg.currentScreen)).height - Mouse.getY() * ((GuiContainer) (aEg.currentScreen)).height / Math.max(1, aEg.displayHeight) - 1;
        ((GuiContainer) (aEg.currentScreen)).mouseClicked(mouseX, mouseY, 0);
    };

    @Override
    public void onDisable() {
        this.ticks = 0;
    }
}
