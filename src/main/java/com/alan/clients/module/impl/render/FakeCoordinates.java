package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;

/**
 * FakeCoordinates：只在 HUD 显示假坐标，不改玩家真实位置/发包。
 * OpenAugustus Protector 的随机坐标思路，改成独立可拖动模块。
 */
@ModuleInfo(aliases = {"FakeCoordinates"}, description = "HUD 假坐标（OpenAugustus Protector 参考）", category = Category.RENDER)
public final class FakeCoordinates extends Module {
    private final DragValue position = new DragValue("Position", this, new Vector2d(5.0, 80.0), false);
    private final BooleanValue randomize = new BooleanValue("Randomize", this, true);
    private final NumberValue range = new NumberValue("Range", this, 1000.0, 1.0, 1000000.0, 1.0);
    private final NumberValue updateDelay = new NumberValue("Update Delay", this, 5000.0, 500.0, 60000.0, 500.0);
    private String text = "XYZ: 0 / 0 / 0";
    private long nextUpdate;
    private int lastX;
    private int lastY;
    private int lastZ;
    private boolean hasPosition;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!this.randomize.wo() || now >= this.nextUpdate) {
            this.nextUpdate = now + this.updateDelay.wo().longValue();
            int x;
            int y;
            int z;
            if (this.randomize.wo()) {
                double radius = this.range.wo().doubleValue();
                x = (int)(ThreadLocalRandom.current().nextDouble(-radius, radius));
                y = (int)(ThreadLocalRandom.current().nextDouble(-64.0, 320.0));
                z = (int)(ThreadLocalRandom.current().nextDouble(-radius, radius));
            } else {
                x = (int)aEg.thePlayer.posX;
                y = (int)aEg.thePlayer.posY;
                z = (int)aEg.thePlayer.posZ;
            }
            // 非随机模式站在原地时无需逐帧拼字符串；坐标变化时才更新文本和拖动区域。
            if (!this.hasPosition || this.randomize.wo() || x != this.lastX || y != this.lastY || z != this.lastZ) {
                this.hasPosition = true;
                this.lastX = x;
                this.lastY = y;
                this.lastZ = z;
                this.text = "XYZ: " + x + " / " + y + " / " + z;
                float width = aEg.fontRendererObj.getStringWidth(this.text) + 4.0F;
                float height = aEg.fontRendererObj.height() + 4.0F;
                if (this.position.aHe.x != width || this.position.aHe.y != height) {
                    this.position.n(new Vector2d(width, height));
                }
            }
        }
        aEg.fontRendererObj.b(this.text, (float)this.position.apP.x, (float)this.position.apP.y, 0xFFFFFFFF);
    };
}