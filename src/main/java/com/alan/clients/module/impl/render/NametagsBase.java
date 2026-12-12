package com.alan.clients.module.impl.render;

import com.alan.clients.component.impl.combat.TargetComponent;
import com.alan.clients.component.impl.render.ProjectionComponent;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.List;
import javax.vecmath.Vector4d;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;

/**
 * Nametags 公用底座：自绘头顶名牌（名字 + 血量），支持缩放。
 * 与现有多模式 NameTags 并存，这个走统一的 ProjectionComponent 投影。
 */
public abstract class NametagsBase extends Module {
    private static final Color NAME_BG = new Color(0, 0, 0, 130);

    protected BooleanValue showHealth;
    protected NumberValue scale;

    protected NametagsBase(boolean showHealthDefault, double scaleDefault) {
        this.showHealth = new BooleanValue("Show Health", this, showHealthDefault);
        this.scale = new NumberValue("Scale", this, scaleDefault, 0.5, 2.0, 0.05);
    }

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        List<EntityLivingBase> entities = TargetComponent.renderCached(true, false, false, false, false);
        float scaleValue = this.scale.wo().floatValue();

        int drawn = 0;
        for (EntityLivingBase entity : entities) {
            if (drawn++ >= 32) {
                break;
            }
            if (entity == aEg.thePlayer || entity.isDead) {
                continue;
            }
            Vector4d rect = ProjectionComponent.e(entity);
            if (rect == null) {
                continue;
            }
            String text = entity.getDisplayName().getFormattedText();
            if (this.showHealth.wo()) {
                text += " §7" + Math.round(entity.getHealth()) + "§f❤";
            }
            float centerX = (float) (rect.x + (rect.z - rect.x) / 2.0);
            float top = (float) rect.y - 10.0F;
            // 这里的宽度是未缩放的字体宽度，缩放交给下面的矩阵，避免二次放大
            float halfWidth = aEg.fontRendererObj.getStringWidth(text) / 2.0F;

            GlStateManager.pushMatrix();
            GlStateManager.translate(centerX, top, 0.0F);
            GlStateManager.scale(scaleValue, scaleValue, 1.0F);
            RenderUtil.d(-halfWidth - 2.0, -2.0, halfWidth * 2.0 + 4.0, 10.0, NAME_BG);
            aEg.fontRendererObj.b(text, -halfWidth, 0.0F, Color.WHITE.getRGB());
            GlStateManager.popMatrix();
        }
    };
}
