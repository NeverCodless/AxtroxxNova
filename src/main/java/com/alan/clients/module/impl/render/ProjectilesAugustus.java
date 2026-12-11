package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.item.EntityExpBottle;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityEgg;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityPotion;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

/**
 * Projectiles，移植自 Augustus：
 * 预测“世界中已经在飞的投掷物”（箭/雪球/蛋/末影珍珠/经验瓶/喷溅药水/火球）的落点轨迹并画线，
 * 帮你在对枪/扔药时预判对方投掷物落点。
 * 与 Trajectories 不同：Trajectories 预测“你手持即将扔出”的物品；本模块预测“已经飞出去”的实体。
 * 参考用专用 ProjectileSimulator + 高斯模糊描边；这里用与 Trajectories 同源的 Vec3 步进 + 方块射线，
 * 每步命中方块即停（不穿墙画线），按类型套用重力/阻力近似。
 */
@ModuleInfo(aliases = {"Projectiles - Augustus"}, description = "预测飞行中投掷物落点（移植自 Augustus）", category = Category.RENDER)
public final class ProjectilesAugustus extends Module {

    private static final int MAX_STEPS = 120;

    private final ColorValue color = new ColorValue("Color", this, new Color(21, 121, 230, 200));
    private final NumberValue lineWidth = new NumberValue("Line Width", this, 3.0, 1.0, 12.0, 1.0);
    private final NumberValue maxDistance = new NumberValue("Max Distance", this, 64.0, 8.0, 256.0, 4.0);
    private final BooleanValue arrow = new BooleanValue("Arrow", this, true);
    private final BooleanValue snowball = new BooleanValue("Snowball", this, true);
    private final BooleanValue egg = new BooleanValue("Egg", this, true);
    private final BooleanValue enderPearl = new BooleanValue("Ender Pearl", this, true);
    private final BooleanValue xpBottle = new BooleanValue("XP Bottle", this, true);
    private final BooleanValue potion = new BooleanValue("Potion", this, true);
    private final BooleanValue fireball = new BooleanValue("Fireball", this, true);

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        double maxSq = this.maxDistance.wo().doubleValue() * this.maxDistance.wo().doubleValue();
        Color lineColor = ColorUtil.withAlpha(this.color.wo(), 200);
        float width = this.lineWidth.wo().floatValue();
        float pt = event.getPartialTicks();

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glEnable(GL11.GL_LINE_SMOOTH);

        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!this.matches(entity)) {
                continue;
            }
            double dx = entity.posX - aEg.thePlayer.posX;
            double dy = entity.posY - aEg.thePlayer.posY;
            double dz = entity.posZ - aEg.thePlayer.posZ;
            if (dx * dx + dy * dy + dz * dz > maxSq) {
                continue;
            }
            this.simulate(entity, lineColor, width, pt);
        }

        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };

    private boolean matches(Entity entity) {
        if (entity.ticksExisted < 0 || entity.onGround) {
            return false;
        }
        if (entity instanceof EntityArrow) {
            return this.arrow.wo();
        }
        if (entity instanceof EntityFireball) {
            return this.fireball.wo();
        }
        if (entity instanceof EntityEnderPearl) {
            return this.enderPearl.wo();
        }
        if (entity instanceof EntityExpBottle) {
            return this.xpBottle.wo();
        }
        if (entity instanceof EntityPotion) {
            return this.potion.wo();
        }
        if (entity instanceof EntitySnowball) {
            return this.snowball.wo();
        }
        if (entity instanceof EntityEgg) {
            return this.egg.wo();
        }
        return false;
    }

    private void simulate(Entity entity, Color lineColor, float width, float pt) {
        // 1.8.9 近似：箭 0.05 重力；火球无重力、较大阻力；其它投掷物 0.03 重力；阻力统一 0.99/0.95
        double gravity;
        double drag;
        if (entity instanceof EntityArrow) {
            gravity = 0.05;
            drag = 0.99;
        } else if (entity instanceof EntityFireball) {
            gravity = 0.0;
            drag = 0.95;
        } else if (entity instanceof EntityThrowable) {
            gravity = 0.03;
            drag = 0.99;
        } else {
            return;
        }
        // 起点用插值坐标，贴合实体在两 tick 间的实际渲染位置，避免 20tps 抖动
        Vec3 pos = new Vec3(
                entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * pt,
                entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * pt,
                entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * pt);
        double mx = entity.motionX;
        double my = entity.motionY;
        double mz = entity.motionZ;
        for (int i = 0; i < MAX_STEPS; i++) {
            Vec3 next = pos.addVector(mx, my, mz);
            MovingObjectPosition hit = aEg.theWorld.rayTraceBlocks(pos, next, false, true, false);
            if (hit != null) {
                RenderUtil.drawLine(pos.xCoord, pos.yCoord, pos.zCoord,
                        hit.hitVec.xCoord, hit.hitVec.yCoord, hit.hitVec.zCoord, lineColor, width);
                return;
            }
            RenderUtil.drawLine(pos.xCoord, pos.yCoord, pos.zCoord,
                    next.xCoord, next.yCoord, next.zCoord, lineColor, width);
            pos = next;
            mx *= drag;
            my = my * drag - gravity;
            mz *= drag;
            if (pos.yCoord < 0.0) {
                return;
            }
        }
    }
}
