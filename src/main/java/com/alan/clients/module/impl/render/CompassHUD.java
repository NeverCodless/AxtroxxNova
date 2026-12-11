package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import java.awt.Color;
import net.minecraft.util.MathHelper;

/** 朝向罗盘 HUD：八方向 + 角度，可选俯仰角。 */
@ModuleInfo(aliases = {"Compass HUD"}, description = "朝向与角度 HUD", category = Category.RENDER)
public final class CompassHUD extends Module {
    private static final String[] DIRECTIONS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static final Font FONT = FontManager.MAIN.a(14, FontWeight.MEDIUM);
    private static final Color BACKGROUND = new Color(12, 14, 18, 180);
    private final DragValue position = new DragValue("Position", this, new Vector2d(5.0, 250.0));
    private final BooleanValue showPitch = new BooleanValue("Pitch", this, false);
    private final BooleanValue background = new BooleanValue("Background", this, true);
    private String text = "-";
    private int lastDirection = -1;
    private int lastDegree = -1;
    private int lastPitch = -1;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        float yaw = MathHelper.wrapAngleTo180_float(aEg.thePlayer.pl);
        int degree = (int)Math.floor((yaw + 180.0F) % 360.0F);
        int direction = Math.floorMod(Math.round(degree / 45.0F), 8);
        int pitch = Math.round(aEg.thePlayer.rotationPitch);
        if (degree != this.lastDegree || direction != this.lastDirection || pitch != this.lastPitch) {
            this.lastDegree = degree;
            this.lastDirection = direction;
            this.lastPitch = pitch;
            this.text = String.format("%s  %d°", DIRECTIONS[direction], degree)
                    + (this.showPitch.wo() ? String.format("  P%d°", pitch) : "");
        }
        double width = FONT.getStringWidth(this.text) + 10.0;
        if (this.position.aHe.x != width || this.position.aHe.y != 18.0) {
            this.position.n(new Vector2d(width, 18.0));
        }
        if (this.background.wo()) {
            RenderUtil.roundedRectangle(this.position.apP.x, this.position.apP.y, width, 18.0, 4.0, BACKGROUND);
        }
        FONT.a(this.text, this.position.apP.x + 5.0, this.position.apP.y + 3.0, this.rz().rA().getRGB());
    };
}