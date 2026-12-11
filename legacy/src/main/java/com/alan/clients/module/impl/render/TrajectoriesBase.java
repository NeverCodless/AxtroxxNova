package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.BooleanValue;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

/**
 * Trajectories 公用底座：预测弓 / 末影珍珠 / 雪球 / 蛋 / 药水的抛物线。
 * 每 0.05 格做一次方块射线检测，命中即停，不会穿墙画线。
 */
public abstract class TrajectoriesBase extends Module {

    protected BooleanValue onlyAiming;
    protected ColorValue color;

    protected TrajectoriesBase(int rgb, boolean onlyAimingDefault) {
        this.color = new ColorValue("Color", this, new Color(rgb));
        this.onlyAiming = new BooleanValue("Only Aiming", this, onlyAimingDefault);
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null) {
            return;
        }
        double speed;
        double gravity;
        if (held.getItem() instanceof ItemBow) {
            speed = 3.0;
            gravity = 0.05;
        } else if (held.getItem() instanceof ItemPotion) {
            speed = 0.5;
            gravity = 0.05;
        } else if (held.getItem() == Items.ender_pearl || held.getItem() == Items.snowball
                || held.getItem() == Items.egg) {
            speed = 1.5;
            gravity = 0.03;
        } else {
            return;
        }
        if (this.onlyAiming.wo() && !aEg.thePlayer.isUsingItem() && !aEg.gameSettings.cgI.isKeyDown()) {
            return;
        }

        Vec3 eyes = aEg.thePlayer.getPositionEyes(1.0F);
        Vec3 look = aEg.thePlayer.getLook(1.0F);
        double mx = look.xCoord * speed;
        double my = look.yCoord * speed;
        double mz = look.zCoord * speed;
        Vec3 pos = eyes;

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glEnable(GL11.GL_LINE_SMOOTH);

        for (int i = 0; i < 90; i++) {
            Vec3 next = pos.addVector(mx, my, mz);
            MovingObjectPosition hit = aEg.theWorld.rayTraceBlocks(pos, next, false, true, false);
            if (hit != null) {
                RenderUtil.drawLine(pos.xCoord, pos.yCoord, pos.zCoord,
                        hit.hitVec.xCoord, hit.hitVec.yCoord, hit.hitVec.zCoord,
                        ColorUtil.withAlpha(this.color.wo(), 200), 2.0F);
                break;
            }
            RenderUtil.drawLine(pos.xCoord, pos.yCoord, pos.zCoord,
                    next.xCoord, next.yCoord, next.zCoord,
                    ColorUtil.withAlpha(this.color.wo(), 200), 2.0F);
            pos = next;
            mx *= 0.99;
            my = my * 0.99 - gravity;
            mz *= 0.99;
            if (pos.yCoord < 0.0) {
                break;
            }
        }

        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };
}
