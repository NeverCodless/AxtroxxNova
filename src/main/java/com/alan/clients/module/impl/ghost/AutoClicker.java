package com.alan.clients.module.impl.ghost;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.ghost.autoclicker.DragClickSimulationsAutoClicker;
import com.alan.clients.module.impl.ghost.autoclicker.NormalAutoClicker;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.ClickEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import rip.vantage.commons.util.time.StopWatch;

@ModuleInfo(aliases = "module.ghost.autoclicker.name", description = "module.ghost.autoclicker.description", category = Category.GHOST)
public class AutoClicker extends Module {
    private final ModeValue mode = new ModeValue("Mode", this)
        .add(new NormalAutoClicker("Normal", this))
        .add(new DragClickSimulationsAutoClicker("Drag Click Simulations", this))
        .setDefault("Normal");
    private final BooleanValue jitter = new BooleanValue("Jitter", this, false);
    private final StopWatch stopWatch = new StopWatch();
    private double directionX;
    private double directionY;
    @EventLink
    public final Listener<ClickEvent> onClick = var1 -> {
        this.stopWatch.aX();
        this.directionX = (Math.random() - 0.5) * 4.0;
        this.directionY = (Math.random() - 0.5) * 4.0;
    };
    @EventLink
    public final Listener<Render3DEvent> onRender3D = var1 -> {
        // leftClickCounter=-1 会跳过原版的"按住左键延迟破坏"，属于持久字段，关闭时必须复位
        aEg.leftClickCounter = -1;
        if (!this.stopWatch.T(100L) && this.jitter.wo() && aEg.gameSettings.cgK.isKeyDown()) {
            // 进服第一秒 getDebugFPS() 还是 0：除零会得到 Infinity 并写进摄像机偏移，必须先兜下限
            float fps = Math.max(1.0F, (float) Minecraft.getDebugFPS());
            EntityRenderer.bIp = (float)((Math.random() - 0.5) * 400.0 / fps * this.directionX);
            EntityRenderer.bIq = (float)((Math.random() - 0.5) * 400.0 / fps * this.directionY);
        }
    };

    @Override
    public void onEnable() {
        // 重置原版左键计数，避免上一次残留导致第一下挖掘无效
        if (aEg != null) {
            aEg.leftClickCounter = 0;
        }
    }

    @Override
    public void onDisable() {
        if (aEg != null) {
            aEg.leftClickCounter = 0;
        }
        EntityRenderer.bIp = 0.0F;
        EntityRenderer.bIq = 0.0F;
    }

    public AutoClicker() {
    }
}
