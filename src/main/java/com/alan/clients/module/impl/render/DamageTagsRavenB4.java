package com.alan.clients.module.impl.render;

import com.alan.clients.component.impl.render.ProjectionComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.vecmath.Vector4d;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.player.EntityPlayer;

/**
 * DamageTags，移植自 RavenB4：
 * 追踪附近生物血量变化，在头顶漂浮显示伤害/治疗数值，随时间上浮并淡出。
 * 数值以世界坐标经 {@link ProjectionComponent#point} 投影到屏幕，再做居中绘制。
 */
@ModuleInfo(aliases = {"DamageTags - RavenB4"}, description = "头顶漂浮伤害数值（移植自 RavenB4）", category = Category.RENDER)
public final class DamageTagsRavenB4 extends Module {

    private static final Random RANDOM = new Random();
    private static final long FADE = 200L;

    private final NumberValue lifetime = new NumberValue("Lifetime (ms)", this, 1000.0, 300.0, 3000.0, 50.0);
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 2.0, 0.1);
    private final BooleanValue showHeal = new BooleanValue("Show Heal", this, true);
    private final BooleanValue showHurt = new BooleanValue("Show Hurt", this, true);
    private final BooleanValue showInvis = new BooleanValue("Show Invis", this, false);
    private final BooleanValue showMobs = new BooleanValue("Show Mobs", this, true);
    private final BooleanValue traditionalColor = new BooleanValue("Traditional Health Color", this, true);

    private final Map<Integer, Float> lastHealth = new HashMap<>();
    private final List<Tag> tags = new ArrayList<>();

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || entity == aEg.thePlayer) {
                continue;
            }
            EntityLivingBase living = (EntityLivingBase) entity;
            if (!this.showInvis.wo() && living.isInvisible()) {
                continue;
            }
            if (aEg.thePlayer.getDistanceSqToEntity(living) > 2500.0) {
                continue;
            }
            if (living instanceof EntityPlayer) {
                // 玩家始终追踪
            } else if (!(this.showMobs.wo() && isMob(living))) {
                continue;
            }
            float hp = living.getHealth() + living.getAbsorptionAmount();
            Float lastBox = this.lastHealth.get(living.getEntityId());
            float last = lastBox != null ? lastBox : hp;
            if (hp != last) {
                this.tags.add(new Tag(hp - last, living.posX, living.posY + living.getEyeHeight(), living.posZ,
                        hp - last < 0.0F && living.deathTime != 0, now));
            }
            if (living.deathTime <= 0) {
                this.lastHealth.put(living.getEntityId(), hp);
            } else {
                this.lastHealth.remove(living.getEntityId());
            }
        }
        long life = this.lifetime.wo().longValue();
        this.tags.removeIf(t -> now - t.createdAt > life);
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (this.tags.isEmpty() || aEg.thePlayer == null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        long now = System.currentTimeMillis();
        long life = this.lifetime.wo().longValue();
        float sc = this.scale.wo().floatValue();
        Font font = FontManager.MAIN.a((int) (16.0F * sc), FontWeight.REGULAR);
        for (Tag tag : this.tags) {
            if (!tag.visible(this.showHeal.wo(), this.showHurt.wo())) {
                continue;
            }
            long age = now - tag.createdAt;
            if (age < 0L || age > life) {
                continue;
            }
            double p = Math.max(0.0, Math.min(1.0, (double) age / (double) life));
            double rise = tag.rise * (1.0 - Math.pow(1.0 - p, 2.0));
            Vector4d screen = ProjectionComponent.point(tag.x, tag.y + rise, tag.z);
            if (screen == null) {
                continue;
            }
            int alpha = 255;
            if (age > life - FADE) {
                alpha = (int) (255.0 * (1.0 - (double) (age - (life - FADE)) / (double) FADE));
            }
            if (alpha <= 4) {
                continue;
            }
            int rgb = this.color(tag);
            int argb = (alpha << 24) | (rgb & 0xFFFFFF);
            double drawX = screen.x - font.getStringWidth(tag.text) / 2.0;
            double drawY = screen.y - 4.0;
            font.a(tag.text, drawX, drawY, argb);
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.lastHealth.clear();
        this.tags.clear();
    };

    @Override
    public void onDisable() {
        this.lastHealth.clear();
        this.tags.clear();
    }

    private int color(Tag tag) {
        if (!this.traditionalColor.wo()) {
            return tag.delta >= 0.0 ? 0x5BFF8A : 0xFF5555;
        }
        if (tag.delta > 0.0) {
            return 0x26C281;
        }
        if (tag.delta < -6.0 || tag.fatal) {
            return 0xFF2626;
        }
        if (tag.delta < -3.0) {
            return 0xFFD020;
        }
        return 0xFF5A2A;
    }

    private static boolean isMob(Entity e) {
        return e instanceof EntityMob || e instanceof EntityGolem || e instanceof EntitySlime;
    }

    private static double range(double a, double b) {
        return a + (b - a) * RANDOM.nextDouble();
    }

    private static int sign() {
        return RANDOM.nextBoolean() ? 1 : -1;
    }

    private static final class Tag {
        final long createdAt;
        final boolean fatal;
        final String text;
        final double rise;
        final double delta;
        final double x, y, z;

        Tag(double delta, double x, double y, double z, boolean fatal, long now) {
            this.delta = delta;
            this.x = x + sign() * range(0.15, 0.65);
            this.y = y - range(0.1, 0.45);
            this.z = z + sign() * range(0.15, 0.65);
            this.fatal = fatal;
            this.createdAt = now;
            this.rise = range(0.35, 0.7);
            String value = String.format(java.util.Locale.ROOT, "%.1f", Math.abs(delta));
            this.text = (delta > 0.0 ? "+" : "") + value;
        }

        boolean visible(boolean heal, boolean hurt) {
            return this.delta > 0.0 ? heal : hurt;
        }
    }
}