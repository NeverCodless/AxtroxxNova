package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

/**
 * Model，移植自 Augustus：
 * HUD 上渲染自己的玩家模型预览，可设置在屏幕的百分比位置、缩放，以及转身时的左右摆动（YawRot）。
 * 渲染复用 RenderManager.renderEntityWithPosYaw，并在前后保存/还原玩家朝向与 GL 状态；
 * 混淆环境没有 rotationPitchHead/setRenderNameTag，用 rotationPitch 与 setAlwaysRenderNameTag 等价替代。
 */
@ModuleInfo(aliases = {"Model - Augustus"}, description = "HUD 玩家模型预览（移植自 Augustus）", category = Category.RENDER)
public final class ModelAugustus extends Module {

    private final NumberValue xCoord = new NumberValue("X-Coord", this, 1.0, 0.0, 100.0, 1.0);
    private final NumberValue yCoord = new NumberValue("Y-Coord", this, 8.0, 0.0, 100.0, 1.0);
    private final NumberValue scale = new NumberValue("Scale", this, 30.0, 10.0, 100.0, 1.0);
    private final BooleanValue yawRot = new BooleanValue("Yaw Rot", this, true);

    private float currentYaw;
    private float previousYaw;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        this.previousYaw = this.currentYaw;
        this.currentYaw = aEg.thePlayer.pl;
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        ScaledResolution sr = event.getScaledResolution();
        float size = this.scale.wo().floatValue();
        float x = (float) (size / 2.0 + ((double) sr.getScaledWidth() - size) / 100.0 * this.xCoord.wo().doubleValue());
        float y = (float) (size * 2.0 + ((double) sr.getScaledHeight() - size * 2.0) / 100.0 * this.yCoord.wo().doubleValue());
        this.renderModel(x, y, size);
    };

    private void renderModel(float x, float y, float size) {
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableColorMaterial();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 50.0F);
        GlStateManager.scale(-size, size, size);
        GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);

        float renderYawOffset = aEg.thePlayer.renderYawOffset;
        float yaw = aEg.thePlayer.pl;
        float pitch = aEg.thePlayer.rotationPitch;
        float prevYawHead = aEg.thePlayer.prevRotationYawHead;
        float yawHead = aEg.thePlayer.rotationYawHead;

        GlStateManager.rotate(135.0F, 0.0F, 1.0F, 0.0F);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.rotate(-135.0F, 0.0F, 1.0F, 0.0F);

        aEg.thePlayer.renderYawOffset = 0.0F;
        aEg.thePlayer.pl = this.yawRot.wo()
                ? MathHelper.clamp_float(this.previousYaw - this.currentYaw, -8.0F, 8.0F)
                : 0.0F;
        aEg.thePlayer.rotationPitch = 0.0F;
        aEg.thePlayer.rotationYawHead = aEg.thePlayer.pl;
        aEg.thePlayer.prevRotationYawHead = aEg.thePlayer.pl;

        RenderManager rm = aEg.getRenderManager();
        float viewY = rm.playerViewY;
        boolean prevNameTag = aEg.thePlayer.getAlwaysRenderNameTag();
        rm.setPlayerViewY(180.0F);
        rm.setRenderShadow(false);
        aEg.thePlayer.setAlwaysRenderNameTag(false);
        try {
            rm.renderEntityWithPosYaw(aEg.thePlayer, 0.0, 0.0, 0.0, 0.0F, 1.0F);
        } finally {
            // 渲染中途抛错也要还原，否则下帧玩家朝向/阴影/名字牌状态残留
            aEg.thePlayer.setAlwaysRenderNameTag(prevNameTag);
            rm.setRenderShadow(true);
            rm.setPlayerViewY(viewY);
            aEg.thePlayer.renderYawOffset = renderYawOffset;
            aEg.thePlayer.pl = yaw;
            aEg.thePlayer.rotationPitch = pitch;
            aEg.thePlayer.prevRotationYawHead = prevYawHead;
            aEg.thePlayer.rotationYawHead = yawHead;
            GlStateManager.popMatrix();
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.disableTexture2D();
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        }
    }
}
