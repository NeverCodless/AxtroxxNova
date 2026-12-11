package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Tracers，移植自 Augustus：
 * 从玩家视线起点向每个（可选）玩家/生物头部画一条 3D 追踪线，便于定位目标方位。
 */
@ModuleInfo(aliases = {"Tracers - Augustus"}, description = "到实体的 3D 追踪线（移植自 Augustus）", category = Category.RENDER)
public final class TracersAugustus extends Module {

    private final ColorValue color = new ColorValue("Color", this, new Color(80, 200, 255, 200));
    private final NumberValue lineWidth = new NumberValue("Width", this, 1.5, 0.5, 5.0, 0.5);
    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, false);
    private final BooleanValue showInvis = new BooleanValue("Show Invis", this, false);
    // 最大渲染距离：超过则不画（对齐参考 MaximumRenderDistance；0 表示不限制）
    private final NumberValue maxRenderDistance = new NumberValue("Maximum Render Distance", this, 0.0, 0.0, 500.0, 10.0);

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        float pt = event.getPartialTicks();
        Color c = this.color.wo();
        float width = this.lineWidth.wo().floatValue();
        double eyeX = aEg.thePlayer.posX;
        double eyeY = aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight();
        double eyeZ = aEg.thePlayer.posZ;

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
            double x = living.lastTickPosX + (living.posX - living.lastTickPosX) * pt;
            double y = living.lastTickPosY + (living.posY - living.lastTickPosY) * pt;
            double z = living.lastTickPosZ + (living.posZ - living.lastTickPosZ) * pt;
            double maxDistance = this.maxRenderDistance.wo().doubleValue();
            if (maxDistance > 0.0) {
                double dx = x - eyeX;
                double dy = y - eyeY;
                double dz = z - eyeZ;
                if (dx * dx + dy * dy + dz * dz > maxDistance * maxDistance) {
                    continue;
                }
            }
            RenderUtil.drawLine(eyeX, eyeY, eyeZ, x, y + living.getEyeHeight(), z, c, width);
        }
    };
}