package com.alan.clients.module.impl.ghost;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import net.minecraft.client.gui.inventory.GuiContainer;
import org.lwjgl.input.Mouse;

@ModuleInfo(aliases = "module.ghost.guiclicker.name", description = "module.ghost.guiclicker.description", category = Category.GHOST)
public class GuiClicker extends Module {
    public int mouseDownTicks;
    private long lastErrorLog;
    @EventLink
    public final Listener<PreMotionEvent> onPreMotionEvent = var1 -> {
        if (aEg.currentScreen instanceof GuiContainer) {
            // getEventX/Y 只在鼠标事件轮询那一刻有效，这里每 tick 调用必须用当前光标坐标
            int i = Mouse.getX() * ((GuiContainer) (aEg.currentScreen)).width / aEg.displayWidth;
            int j = ((GuiContainer) (aEg.currentScreen)).height - Mouse.getY() * ((GuiContainer) (aEg.currentScreen)).height / Math.max(1, aEg.displayHeight) - 1;

            try {
                if (Mouse.isButtonDown(0)) {
                    this.mouseDownTicks++;
                    if (this.mouseDownTicks > 2 && Math.random() > 0.1) {
                        ((GuiContainer) (aEg.currentScreen)).mouseClicked(i, j, 0);
                    }
                } else if (Mouse.isButtonDown(1)) {
                    this.mouseDownTicks++;
                    if (this.mouseDownTicks > 2 && Math.random() > 0.1) {
                        ((GuiContainer) (aEg.currentScreen)).mouseClicked(i, j, 1);
                    }
                } else {
                    this.mouseDownTicks = 0;
                }
            } catch (Exception exception) {
                // 持续异常时每 tick 打一次堆栈会刷屏并拖慢主线程，最多 5 秒一次
                long now = System.currentTimeMillis();
                if (now - this.lastErrorLog > 5000L) {
                    this.lastErrorLog = now;
                    exception.printStackTrace();
                }
            }
        } else {
            this.mouseDownTicks = 0;
        }
    };

    public GuiClicker() {
    }
}
