package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Radar，移植自 Raven：
 * 在 HUD 上画圆形雷达，显示范围内其他玩家相对自己的位置。
 * Rotate 开启时随视角旋转（面朝方向朝上），关闭时固定北朝上。
 */
@ModuleInfo(aliases = {"Radar - Raven"}, description = "圆形玩家雷达（移植自 Raven）", category = Category.RENDER)
public final class RadarRaven extends Module {

    private static final Color BACKGROUND = new Color(0, 0, 0, 110);
    private static final Color SELF_DOT = new Color(255, 255, 255, 230);
    private static final Color FRIEND_DOT = new Color(0, 255, 0, 230);
    private static final Color ENEMY_DOT = new Color(255, 60, 60, 230);

    private final DragValue position = new DragValue("Position", this, new Vector2d(200.0, 200.0));
    private final NumberValue range = new NumberValue("Range", this, 64.0, 16.0, 128.0, 1.0);
    private final NumberValue size = new NumberValue("Size", this, 90.0, 60.0, 160.0, 2.0);
    private final BooleanValue rotate = new BooleanValue("Rotate", this, true);

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        double diameter = this.size.wo().doubleValue();
        double originX = this.position.apP.x;
        double originY = this.position.apP.y;
        double centerX = originX + diameter / 2.0;
        double centerY = originY + diameter / 2.0;
        RenderUtil.roundedRectangle(originX, originY, diameter, diameter, diameter / 2.0, BACKGROUND);

        double max = this.range.wo().doubleValue();
        double maxSq = max * max;
        // 半径留 4px 边距，圆点不会压到边框
        double scale = (diameter / 2.0 - 4.0) / max;
        // 这个 jar 里 yaw 字段被混淆成 pl
        double yaw = Math.toRadians(aEg.thePlayer.pl);
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        // 右方向 = (-forwardZ, forwardX)，与 Minecraft 的朝向定义一致
        double rightX = -forwardZ;
        double rightZ = forwardX;

        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.isDead || !player.isEntityAlive()
                    || Client.a.getBotManager().a(player)) {
                continue;
            }
            double dx = player.posX - aEg.thePlayer.posX;
            double dz = player.posZ - aEg.thePlayer.posZ;
            if (dx * dx + dz * dz > maxSq) {
                continue;
            }
            double screenX;
            double screenUp;
            if (this.rotate.wo()) {
                screenX = dx * rightX + dz * rightZ;
                screenUp = dx * forwardX + dz * forwardZ;
            } else {
                // 固定北朝上：屏幕上方是 -Z
                screenX = dx;
                screenUp = -dz;
            }
            double dotX = centerX + screenX * scale;
            double dotY = centerY - screenUp * scale;
            RenderUtil.color(FriendManager.isFriend(player.getName()) ? FRIEND_DOT : ENEMY_DOT);
            RenderUtil.rectangle(dotX - 1.5, dotY - 1.5, 3.0, 3.0);
        }

        RenderUtil.color(SELF_DOT);
        RenderUtil.rectangle(centerX - 1.5, centerY - 1.5, 3.0, 3.0);
        RenderUtil.color(Color.WHITE);
    };
}
