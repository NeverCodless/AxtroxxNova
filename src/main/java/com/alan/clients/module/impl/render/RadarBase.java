package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.awt.Color;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

/**
 * Radar 公用底座：以玩家为中心画附近实体的相对位置。
 * Circle 用圆形底盘，Square 用方形扫描框，两者坐标换算不同。
 */
public abstract class RadarBase extends Module {

    protected final DragValue position = new DragValue("Position", this, new Vector2d(260.0, 120.0));
    protected final NumberValue range = new NumberValue("Range", this, 32.0, 8.0, 128.0, 1.0);
    protected final BooleanValue players = new BooleanValue("Players", this, true);
    protected final BooleanValue mobs = new BooleanValue("Mobs", this, false);

    private ModeValue style;
    private ColorValue color;

    protected RadarBase(int rgb) {
        this.style = new ModeValue("Style", this)
                .add(new SubMode("Circle"))
                .add(new SubMode("Square"))
                .setDefault("Circle");
        this.color = new ColorValue("Color", this, new Color(rgb));
    }

    private static final Color BASE_FILL = new Color(10, 10, 14, 150);
    private static final Color GRID_COLOR = new Color(255, 255, 255, 40);
    private static final Color RING_COLOR = new Color(255, 255, 255, 45);
    private static final Color INNER_RING_COLOR = new Color(255, 255, 255, 25);
    private static final Color MOB_DOT = new Color(200, 200, 200);

    // 生物列表每 5 帧重建，坐标仍逐帧读取；雷达是 2D 小地图，短缓存观感无差别
    private final java.util.List<EntityLivingBase> cache = new java.util.ArrayList<>();
    private int cacheFrames;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        if (this.cacheFrames++ % 5 == 0) {
            this.cache.clear();
            for (Entity entity : aEg.theWorld.loadedEntityList) {
                if (entity instanceof EntityLivingBase && entity != aEg.thePlayer && !entity.isDead) {
                    this.cache.add(((EntityLivingBase) (entity)));
                }
            }
        }
        double cx = this.position.apP.x + 55.0;
        double cy = this.position.apP.y + 55.0;
        double diameter = 110.0;

        if ("Square".equals(this.style.wo().getName())) {
            RenderUtil.d(cx - 55.0, cy - 55.0, diameter, diameter, BASE_FILL);
            RenderUtil.d(cx - 55.0, cy - 0.5, diameter, 1.0, GRID_COLOR);
            RenderUtil.d(cx - 0.5, cy - 55.0, 1.0, diameter, GRID_COLOR);
        } else {
            RenderUtil.polygonCentered(cx, cy, diameter, 360, true, BASE_FILL);
            RenderUtil.polygonCentered(cx, cy, diameter, 360, false, RING_COLOR);
            RenderUtil.polygonCentered(cx, cy, diameter / 2.0, 360, false, INNER_RING_COLOR);
        }

        double max = this.range.wo().doubleValue();
        double scale = 55.0 / max;
        double yaw = Math.toRadians(aEg.thePlayer.pl);

        for (EntityLivingBase living : this.cache) {
            if (living.worldObj != aEg.theWorld || living.isDead) {
                continue;
            }
            Entity entity = living;
            boolean isPlayer = entity instanceof net.minecraft.entity.player.EntityPlayer;
            if (isPlayer && !this.players.wo()) {
                continue;
            }
            if (!isPlayer && !this.mobs.wo()) {
                continue;
            }
            double dx = entity.posX - aEg.thePlayer.posX;
            double dz = entity.posZ - aEg.thePlayer.posZ;
            if (Math.hypot(dx, dz) > max) {
                continue;
            }
            // yaw=0 朝 +Z：forward 取 dz，right 取 dx
            double forward = -Math.sin(yaw) * dx + Math.cos(yaw) * dz;
            double right = Math.cos(yaw) * dx + Math.sin(yaw) * dz;
            double px = cx + right * scale;
            double py = cy - forward * scale;
            if ("Circle".equals(this.style.wo().getName()) && Math.hypot(px - cx, py - cy) > 55.0) {
                continue;
            }
            Color dot = isPlayer ? this.color.wo() : MOB_DOT;
            RenderUtil.polygonCentered(px, py, 4.0, 360, true, dot);
        }
    };
}
