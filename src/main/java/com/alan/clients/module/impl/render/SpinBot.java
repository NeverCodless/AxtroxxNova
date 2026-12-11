package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * SpinBot：只旋转本地头部模型，不改服务端朝向与移动方向。
 * Augustus 原版还带静默旋转/点击容器，这里只移植纯视觉部分，避免和 KillAura/RotationComponent 抢控制权。
 */
@ModuleInfo(aliases = {"SpinBot"}, description = "本地头部旋转（OpenAugustus 参考）", category = Category.RENDER)
public final class SpinBot extends Module {
    private final NumberValue speed = new NumberValue("Speed", this, 180.0, 0.0, 720.0, 10.0);
    private final BooleanValue reverse = new BooleanValue("Reverse", this, false);
    private long lastFrame;

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (this.lastFrame != 0L) {
            // 背包/失焦时世界渲染会暂停，恢复后不能把整段暂停时间一次性补进头部角度。
            long elapsed = Math.min(100L, now - this.lastFrame);
            float degrees = (float)(elapsed / 1000.0 * this.speed.wo().doubleValue());
            if (this.reverse.wo()) {
                degrees = -degrees;
            }
            aEg.thePlayer.setRotationYawHead((aEg.thePlayer.getRotationYawHead() + degrees) % 360.0F);
        }
        this.lastFrame = now;
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> this.lastFrame = 0L;

    @Override
    public void onDisable() {
        this.lastFrame = 0L;
        if (aEg.thePlayer != null) {
            aEg.thePlayer.setRotationYawHead(aEg.thePlayer.pl);
        }
    }
}