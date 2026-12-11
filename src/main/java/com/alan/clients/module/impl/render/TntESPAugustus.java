package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Sphere;

/**
 * TntESP，移植自 Augustus：
 * 对视野内的已点燃 TNT 画 8 格爆炸球，可选画出“对当前玩家致死半径”球，并在屏幕显示估算爆炸伤害。
 * 伤害按原版公式估算：格挡 -> 护甲 -> 抗性 -> 保护附魔 -> 吸收，考虑距离衰减与方块密度。
 * 与既有 TNTDangerZone(FDP) 的区别：本变体额外计算伤害/致死半径（后者只画固定半径圈）。
 */
@ModuleInfo(aliases = {"TntESP - Augustus"}, description = "TNT 爆炸球与伤害估算（移植自 Augustus）", category = Category.RENDER)
public final class TntESPAugustus extends Module {

    private static final DamageSource EXPLOSION = new ExplosionSource().setExplosion().setDifficultyScaled();

    private final ColorValue radiusColor = new ColorValue("Color", this, new Color(255, 255, 255, 40));
    private final BooleanValue deathCircle = new BooleanValue("Death Circle", this, true);
    private final ColorValue deathColor = new ColorValue("Death Color", this, new Color(255, 0, 0, 40),
            () -> this.deathCircle.wo());
    private final NumberValue smoothness = new NumberValue("Smoothness", this, 32.0, 8.0, 60.0, 1.0);
    private final BooleanValue displayDamage = new BooleanValue("Display Damage", this, true);
    private final NumberValue xCoord = new NumberValue("X-Coord", this, 50.0, 0.0, 100.0, 1.0,
            () -> this.displayDamage.wo());
    private final NumberValue yCoord = new NumberValue("Y-Coord", this, 45.0, 0.0, 100.0, 1.0,
            () -> this.displayDamage.wo());

    private final List<EntityTNTPrimed> visible = new ArrayList<>();
    private final Frustum frustum = new Frustum();
    // 复用 GLU 球体，避免每帧新建
    private final Sphere lineSphere = new Sphere();
    private final Sphere fillSphere = new Sphere();
    private double estimatedTotalDamage;
    private double lethalRadius;
    private String damageText;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        this.visible.clear();
        this.estimatedTotalDamage = 0.0;
        this.lethalRadius = 0.0;
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.getRenderViewEntity() == null) {
            return;
        }
        // 只有开启致死圈才反解半径，避免每 tick 跑 80 次减伤计算
        this.lethalRadius = this.deathCircle.wo() ? this.calculateLethalRadius() : 0.0;
        this.frustum.setPosition(aEg.getRenderViewEntity().posX, aEg.getRenderViewEntity().posY,
                aEg.getRenderViewEntity().posZ);
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityTNTPrimed) || entity.isDead) {
                continue;
            }
            if (!this.frustum.isBoundingBoxInFrustum(entity.getEntityBoundingBox().expand(9.0, 9.0, 9.0))) {
                continue;
            }
            EntityTNTPrimed tnt = (EntityTNTPrimed) entity;
            this.visible.add(tnt);
            this.estimatedTotalDamage += this.calculateExplosionDamage(tnt);
        }
        // 每 tick 只格式化一次，Render2D 每帧复用，避免每帧分配
        this.damageText = this.estimatedTotalDamage > 0.0
                ? String.format(Locale.ROOT, "§cDamage: §7%.3f", this.estimatedTotalDamage)
                : null;
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (this.visible.isEmpty()) {
            return;
        }
        int segments = this.smoothness.wo().intValue();
        Color main = this.radiusColor.wo();
        Color lethal = this.deathCircle.wo() ? this.deathColor.wo() : null;
        Sphere lines = this.lineSphere;
        lines.setDrawStyle(100011);
        Sphere fill = this.fillSphere;
        fill.setDrawStyle(100012);

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        GL11.glPushMatrix();
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDisable(GL11.GL_DEPTH_TEST);

            for (EntityTNTPrimed tnt : this.visible) {
                float pt = event.getPartialTicks();
                // 参考用 height/16 抬高球心，保持同样取值
                float lift = tnt.height / 16.0F;
                double x = tnt.lastTickPosX + (tnt.posX - tnt.lastTickPosX) * pt - RenderManager.bUO;
                double y = tnt.lastTickPosY + lift + (tnt.posY + lift - (tnt.lastTickPosY + lift)) * pt - RenderManager.bUP;
                double z = tnt.lastTickPosZ + (tnt.posZ - tnt.lastTickPosZ) * pt - RenderManager.bUQ;

                GL11.glPushMatrix();
                try {
                    GL11.glTranslated(x, y, z);
                    if (lethal != null && this.lethalRadius > 0.0) {
                        this.color(lethal);
                        lines.draw((float) this.lethalRadius, segments, segments);
                        fill.draw((float) this.lethalRadius, segments, segments);
                    }
                    this.color(main);
                    lines.draw(8.0F, segments, segments);
                    fill.draw(8.0F, segments, segments);
                } finally {
                    GL11.glPopMatrix();
                }
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (!this.displayDamage.wo() || this.damageText == null || aEg.thePlayer == null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        ScaledResolution sr = event.getScaledResolution();
        String text = this.damageText;
        int x = (int) ((sr.getScaledWidth() - aEg.fontRendererObj.getStringWidth(text)) / 100.0 * this.xCoord.wo().doubleValue());
        int y = (int) ((sr.getScaledHeight() - 9) / 100.0 * this.yCoord.wo().doubleValue());
        aEg.fontRendererObj.drawString(text, x, y, Color.WHITE.getRGB());
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.visible.clear();
        this.estimatedTotalDamage = 0.0;
        this.lethalRadius = 0.0;
        this.damageText = null;
    };

    private void color(Color c) {
        GL11.glColor4f(c.getRed() / 255.0F, c.getGreen() / 255.0F, c.getBlue() / 255.0F, c.getAlpha() / 255.0F);
    }

    private double calculateLethalRadius() {
        float full = 8.0F;
        EntityPlayer player = aEg.thePlayer;
        for (float i = 0.0F; i < 8.0F; i += 0.1F) {
            double ratio = i / full;
            if (ratio > 1.0) {
                continue;
            }
            double falloff = 1.0 - ratio;
            float raw = (float) (int) ((falloff * falloff + falloff) / 2.0 * 8.0 * full + 1.0);
            if (player.getHealth() - this.finalDamage(raw) > 0.0F) {
                return i;
            }
        }
        return 0.0;
    }

    private double calculateExplosionDamage(EntityTNTPrimed tnt) {
        float full = 8.0F;
        double centerY = tnt.posY + tnt.height / 16.0F;
        EntityPlayer player = aEg.thePlayer;
        double ratio = player.getDistance(tnt.posX, centerY, tnt.posZ) / full;
        if (ratio > 1.0) {
            return 0.0;
        }
        double dx = player.posX - tnt.posX;
        double dy = player.posY + player.getEyeHeight() - centerY;
        double dz = player.posZ - tnt.posZ;
        if (dx * dx + dy * dy + dz * dz == 0.0) {
            return 0.0;
        }
        double density = aEg.theWorld.getBlockDensity(new Vec3(tnt.posX, centerY, tnt.posZ),
                player.getEntityBoundingBox());
        double falloff = (1.0 - ratio) * density;
        float raw = (float) (int) ((falloff * falloff + falloff) / 2.0 * 8.0 * full + 1.0);
        return this.finalDamage(raw);
    }

    private float finalDamage(float f) {
        EntityPlayer player = aEg.thePlayer;
        if (!EXPLOSION.isUnblockable() && player.isBlocking() && f > 0.0F) {
            f = (1.0F + f) * 0.5F;
        }
        // 护甲减伤：保护点按 25 满点换算
        f = f * (25.0F - this.totalArmorPoints(player)) / 25.0F;
        f = this.applyResistance(player, f);
        if (f <= 0.0F) {
            return 0.0F;
        }
        // 保护附魔（含爆炸保护）按原版 EnchantmentHelper 汇总
        int protection = EnchantmentHelper.getEnchantmentModifierDamage(player.inventory.armorInventory, EXPLOSION);
        if (protection > 20) {
            protection = 20;
        }
        if (protection > 0) {
            f = f * (25 - protection) / 25.0F;
        }
        return Math.max(f - player.getAbsorptionAmount(), 0.0F);
    }

    private float applyResistance(EntityPlayer player, float f) {
        if (player.isPotionActive(Potion.resistance)) {
            PotionEffect effect = player.getActivePotionEffect(Potion.resistance);
            f = f * (25 - (effect.getAmplifier() + 1) * 5) / 25.0F;
        }
        return f;
    }

    private float totalArmorPoints(EntityPlayer player) {
        float points = 0.0F;
        for (ItemStack stack : player.inventory.armorInventory) {
            if (stack != null && stack.getItem() instanceof ItemArmor) {
                points += ((ItemArmor) stack.getItem()).damageReduceAmount;
            }
        }
        return points;
    }

    @Override
    public void onDisable() {
        this.visible.clear();
        this.estimatedTotalDamage = 0.0;
        this.lethalRadius = 0.0;
    }

    /** DamageSource 构造器是 protected，用子类拿到一个等价的 explosion 伤害源。 */
    private static final class ExplosionSource extends DamageSource {
        private ExplosionSource() {
            super("explosion");
        }
    }
}
