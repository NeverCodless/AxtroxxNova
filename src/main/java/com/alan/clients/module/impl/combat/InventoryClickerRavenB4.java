package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiInventory;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * InventoryClicker，移植自 RavenB4 AutoClicker 的背包分支：
 * 背包/箱子打开时按住左键+Shift，按 Inventory CPS 直接调用当前屏幕 mouseClicked shift-click。
 * 随机延迟 ±20%；与战斗 AutoClicker 分开，避免GUI外误点。
 */
@ModuleInfo(aliases = {"InventoryClicker - RavenB4"}, description = "背包 Shift 连点（移植自 RavenB4）", category = Category.COMBAT)
public final class InventoryClickerRavenB4 extends Module {

    private final NumberValue inventoryCps = new NumberValue("Inventory CPS", this, 12.0, 1.0, 20.0, 0.5);
    private final BooleanValue randomize = new BooleanValue("Randomize", this, true);

    private double nextClick;
    private long lastFrameNanos;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        long now = System.nanoTime();
        double dt = this.lastFrameNanos == 0L ? 0.05 : (now - this.lastFrameNanos) / 1.0E9;
        this.lastFrameNanos = now;
        if (aEg.thePlayer == null || aEg.currentScreen == null
                || !(aEg.currentScreen instanceof GuiInventory || aEg.currentScreen instanceof GuiChest)
                || !Mouse.isButtonDown(0) || !Keyboard.isKeyDown(42) && !Keyboard.isKeyDown(54)) {
            this.nextClick = 0.0;
            return;
        }
        this.nextClick -= dt;
        if (this.nextClick > 0.0) {
            return;
        }
        int x = Mouse.getX() * aEg.currentScreen.width / aEg.displayWidth;
        int y = aEg.currentScreen.height - Mouse.getY() * aEg.currentScreen.height / Math.max(1, aEg.displayHeight) - 1;
        try {
            aEg.currentScreen.mouseClicked(x, y, 0);
        } catch (Exception ignored) {
        }
        double cps = this.inventoryCps.wo().doubleValue();
        if (this.randomize.wo()) {
            cps *= 0.8 + ThreadLocalRandom.current().nextDouble() * 0.4;
        }
        this.nextClick = 1.0 / Math.max(0.1, cps);
    };

    @Override
    public void onDisable() {
        this.nextClick = 0.0;
    }
}