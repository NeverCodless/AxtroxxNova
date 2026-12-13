package com.alan.clients.module.impl.render;

import com.alan.clients.component.impl.combat.TargetComponent;
import com.alan.clients.component.impl.render.ProjectionComponent;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import java.awt.Color;
import java.util.List;
import javax.vecmath.Vector4d;
import net.minecraft.entity.EntityLivingBase;

/**
 * Indicators 公用底座：在实体头顶画血量条，可选护甲条。
 * 血量颜色按比例红→绿插值，一眼能看出残血目标。
 */
public abstract class IndicatorsBase extends Module {

    protected BooleanValue showArmor;

    protected IndicatorsBase(boolean showArmorDefault) {
        this.showArmor = new BooleanValue("Armor", this, showArmorDefault);
    }

    private static final Color HEALTH_BG = new Color(0, 0, 0, 140);
    private static final Color ARMOR_BG = new Color(0, 0, 0, 120);
    private static final Color ARMOR_COLOR = new Color(120, 180, 255, 220);
    // 血量色按 1/32 量化缓存，血条每帧每实体都要用，不能每帧 new Color
    private static final Color[] HEALTH_COLORS = new Color[33];

    private static Color healthColor(float health) {
        int index = Math.round(health * 32.0F);
        Color color = HEALTH_COLORS[index];
        if (color == null) {
            color = new Color((int) (255 * (1.0F - health)), (int) (255 * health), 60, 220);
            HEALTH_COLORS[index] = color;
        }
        return color;
    }

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        List<EntityLivingBase> entities = TargetComponent.renderCached(true, false, false, false, false);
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
            float width = 40.0F;
            float x = (float) (rect.x + (rect.z - rect.x) / 2.0) - width / 2.0F;
            float y = (float) rect.y - 12.0F;
            // getMaxHealth() 对个别自定义实体可能为 0：除零会得到 NaN 宽度，整个血条画不出来
            float maxHealth = entity.getMaxHealth();
            float health = maxHealth <= 0.0F ? 0.0F : Math.max(0.0F, Math.min(1.0F, entity.getHealth() / maxHealth));

            RenderUtil.d(x - 1.0, y - 1.0, width + 2.0, 5.0, HEALTH_BG);
            RenderUtil.d(x, y,
                    width * health, 3.0,
                    healthColor(health));

            if (this.showArmor.wo() && entity.getTotalArmorValue() > 0) {
                RenderUtil.d(x - 1.0, y + 4.0, width + 2.0, 4.0, ARMOR_BG);
                RenderUtil.d(x, y + 4.0, width * Math.min(1.0F, entity.getTotalArmorValue() / 20.0F), 2.0,
                        ARMOR_COLOR);
            }
        }
    };
}
