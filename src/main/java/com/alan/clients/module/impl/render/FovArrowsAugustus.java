package com.alan.clients.module.impl.render;

import com.alan.clients.component.impl.render.ProjectionComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import javax.vecmath.Vector4d;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * FovArrows，移植自 Augustus：
 * 当目标玩家/生物在视野外（或不在屏幕上）时，在屏幕边缘对应方向画一个标记，
 * 帮助快速转身定位。使用 ProjectionComponent 判断是否已在屏幕内，屏幕外才画。
 */
@ModuleInfo(aliases = {"FovArrows - Augustus"}, description = "屏幕外目标方向指示（移植自 Augustus）", category = Category.RENDER)
public final class FovArrowsAugustus extends Module {

    private final ColorValue color = new ColorValue("Color", this, new Color(255, 80, 80, 200));
    private final NumberValue range = new NumberValue("Range", this, 64.0, 8.0, 256.0, 1.0);
    private final NumberValue size = new NumberValue("Size", this, 8.0, 3.0, 20.0, 1.0);
    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, false);
    private final BooleanValue showInvis = new BooleanValue("Show Invis", this, false);

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        int sw = event.getScaledResolution().getScaledWidth();
        int sh = event.getScaledResolution().getScaledHeight();
        double cx = sw / 2.0;
        double cy = sh / 2.0;
        double radius = Math.min(cx, cy) - 24.0;
        if (radius <= 4.0) {
            return;
        }
        Color c = this.color.wo();
        double sz = this.size.wo().doubleValue();
        double maxSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        float yaw = aEg.thePlayer.pl;

        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || entity == aEg.thePlayer) {
                continue;
            }
            EntityLivingBase living = (EntityLivingBase) entity;
            if (living.deathTime != 0) {
                continue;
            }
            if (!this.showInvis.wo() && living.isInvisible()) {
                continue;
            }
            if (living instanceof EntityPlayer) {
                if (!this.players.wo()) {
                    continue;
                }
            } else if (!this.mobs.wo()) {
                continue;
            }
            if (aEg.thePlayer.getDistanceSqToEntity(living) > maxSq) {
                continue;
            }
            double ey = living.posY + living.getEyeHeight();
            Vector4d screenPos = ProjectionComponent.point(living.posX, ey, living.posZ);
            if (screenPos != null && screenPos.x >= 6.0 && screenPos.x <= sw - 6.0
                    && screenPos.y >= 6.0 && screenPos.y <= sh - 6.0 && screenPos.z > 0.0 && screenPos.z < 1.0) {
                continue;
            }
            double dx = living.posX - aEg.thePlayer.posX;
            double dz = living.posZ - aEg.thePlayer.posZ;
            double targetYaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
            double rel = wrap(targetYaw - yaw);
            double rad = Math.toRadians(rel);
            double x = cx + radius * Math.sin(rad);
            double y = cy - radius * Math.cos(rad);
            x = Math.max(sz, Math.min(sw - sz, x));
            y = Math.max(sz, Math.min(sh - sz, y));
            RenderUtil.e(x, y, sz, sz, c);
        }
    };

    private static double wrap(double angle) {
        angle = angle % 360.0;
        if (angle >= 180.0) {
            angle -= 360.0;
        }
        if (angle < -180.0) {
            angle += 360.0;
        }
        return angle;
    }
}