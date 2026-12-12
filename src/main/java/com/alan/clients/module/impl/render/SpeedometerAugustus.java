package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * Speedometer，移植自 Augustus：
 * 屏幕显示当前水平移动速度（blocks/秒），按每 tick 位移折算（×20），并过滤传送造成的异常峰值。
 */
@ModuleInfo(aliases = {"Speedometer - Augustus"}, description = "显示移动速度（blocks/秒）", category = Category.RENDER)
public final class SpeedometerAugustus extends Module {

    private final NumberValue posX = new NumberValue("PosX", this, 2.0, 0.0, 100.0, 0.5);
    private final NumberValue posY = new NumberValue("PosY", this, 10.0, 0.0, 100.0, 0.5);
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 2.0, 0.1);
    private final BooleanValue vertical = new BooleanValue("Vertical Only", this, false);

    private double lastX;
    private double lastZ;
    private boolean primed;
    private double bps;
    private int textKey = Integer.MIN_VALUE;
    private String text = "0.00 b/s";

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        double x = aEg.thePlayer.posX;
        double z = aEg.thePlayer.posZ;
        if (!this.primed) {
            this.lastX = x;
            this.lastZ = z;
            this.primed = true;
            return;
        }
        double dx = x - this.lastX;
        double dz = z - this.lastZ;
        double step = Math.sqrt(dx * dx + dz * dz);
        if (this.vertical.wo()) {
            // motionY 已是"每 tick"速度；这里不能再乘 20，否则下面统一换算时会放大 20 倍
            step = Math.abs(aEg.thePlayer.motionY);
        }
        // 传送/瞬移造成的异常位移直接归零，避免刷出巨大数值
        this.bps = step > 10.0 ? 0.0 : step * 20.0;
        this.lastX = x;
        this.lastZ = z;
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings.hideGUI) {
            return;
        }
        // 帧率高于 tick 率，速度在相邻帧之间通常没变；按百分位缓存格式化结果
        int key = (int) Math.round(this.bps * 100.0);
        if (key != this.textKey) {
            this.textKey = key;
            this.text = String.format(java.util.Locale.ROOT, "%.2f b/s", key / 100.0);
        }
        String text = this.text;
        int width = event.getScaledResolution().getScaledWidth();
        int height = event.getScaledResolution().getScaledHeight();
        double drawX = (width - 80.0) * (this.posX.wo().doubleValue() / 100.0);
        double drawY = (height - 12.0) * (this.posY.wo().doubleValue() / 100.0);
        Font font = FontManager.MAIN.a((int) (14.0 * this.scale.wo().floatValue()), FontWeight.REGULAR);
        font.a(text, drawX, drawY, 0xFFFFFFFF);
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.primed = false;
        this.bps = 0.0;
    };

    @Override
    public void onEnable() {
        this.primed = false;
    }
}