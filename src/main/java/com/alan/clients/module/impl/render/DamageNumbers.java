package com.alan.clients.module.impl.render;

import com.alan.clients.component.impl.render.ProjectionComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import javax.vecmath.Vector4d;
import net.minecraft.entity.EntityLivingBase;

/** 攻击后读取目标血量差，在实体上方显示浮动伤害数字。 */
@ModuleInfo(aliases = {"DamageNumbers"}, description = "浮动伤害数字（战斗反馈）", category = Category.RENDER)
public final class DamageNumbers extends Module {
    private static final Font FONT = FontManager.MAIN.a(17, FontWeight.BOLD);
    private static final int LIFETIME = 900;
    private final List<Pending> pending = new ArrayList<>();
    private final List<Popup> popups = new ArrayList<>();

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (event.isCancelled() || event.getLiving() == null || aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.pending.size() >= 16) {
            this.pending.remove(0);
        }
        this.pending.add(new Pending(event.getLiving(), event.getLiving().getHealth(), System.currentTimeMillis()));
    };

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.pending.clear();
            this.popups.clear();
            return;
        }
        long now = System.currentTimeMillis();
        for (int i = this.pending.size() - 1; i >= 0; --i) {
            Pending hit = this.pending.get(i);
            if (hit.target == null || hit.target.worldObj != aEg.theWorld || hit.target.isDead) {
                if (hit.target != null && hit.target.isDead && hit.target.getHealth() < hit.beforeHealth) {
                    this.addPopup(hit.target, hit.beforeHealth - hit.target.getHealth());
                }
                this.pending.remove(i);
                continue;
            }
            float damage = hit.beforeHealth - hit.target.getHealth();
            if (damage > 0.05F && (hit.target.hurtTime > 0 || hit.target.isDead)) {
                this.addPopup(hit.target, damage);
                this.pending.remove(i);
            } else if (now - hit.createdAt > 750L) {
                this.pending.remove(i);
            }
        }
        this.popups.removeIf(popup -> now - popup.createdAt >= LIFETIME);
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (this.popups.isEmpty() || aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        long now = System.currentTimeMillis();
        float partialTicks = event.getPartialTicks();
        for (Popup popup : this.popups) {
            EntityLivingBase target = popup.target;
            if (target == null || target.worldObj != aEg.theWorld) {
                continue;
            }
            double x = target.lastTickPosX + (target.posX - target.lastTickPosX) * partialTicks;
            double y = target.lastTickPosY + (target.posY - target.lastTickPosY) * partialTicks + target.height + 0.35;
            double z = target.lastTickPosZ + (target.posZ - target.lastTickPosZ) * partialTicks;
            Vector4d screen = ProjectionComponent.point(x, y, z);
            if (screen == null) {
                continue;
            }
            float progress = (now - popup.createdAt) / (float)LIFETIME;
            int alpha = (int)(255.0F * Math.max(0.0F, 1.0F - progress));
            String text = popup.text;
            float width = FONT.getStringWidth(text);
            float drawX = (float)screen.x - width / 2.0F;
            float drawY = (float)screen.y - progress * 26.0F;
            int color = popup.damage >= 8.0F ? 0xFFCC44 : popup.damage >= 4.0F ? 0xFF8844 : 0xFF5555;
            color = (Math.max(0, alpha) << 24) | (color & 0xFFFFFF);
            FONT.b(text, drawX + 1.0F, drawY + 1.0F, (Math.max(0, alpha / 2) << 24));
            FONT.b(text, drawX, drawY, color);
        }
    };

    private void addPopup(EntityLivingBase target, float damage) {
        if (this.popups.size() >= 64) {
            this.popups.remove(0);
        }
        this.popups.add(new Popup(target, damage));
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.pending.clear();
        this.popups.clear();
    };

    @Override
    public void onDisable() {
        this.pending.clear();
        this.popups.clear();
    }

    private static final class Pending {
        private final EntityLivingBase target;
        private final float beforeHealth;
        private final long createdAt;

        private Pending(EntityLivingBase target, float beforeHealth, long createdAt) {
            this.target = target;
            this.beforeHealth = beforeHealth;
            this.createdAt = createdAt;
        }
    }

    private static final class Popup {
        private final EntityLivingBase target;
        private final float damage;
        private final String text;
        private final long createdAt = System.currentTimeMillis();

        private Popup(EntityLivingBase target, float damage) {
            this.target = target;
            this.damage = damage;
            // 伤害值在弹窗生命周期内不变，格式化一次即可，别放在每帧渲染里
            this.text = damage >= 1.0F ? String.valueOf(Math.round(damage)) : String.format(java.util.Locale.ROOT, "%.1f", damage);
        }
    }
}