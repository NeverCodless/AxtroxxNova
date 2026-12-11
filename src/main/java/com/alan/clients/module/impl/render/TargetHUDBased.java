package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.player.PlayerUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import java.awt.Color;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

/**
 * TargetHUD 公用底座：直接读取 Rise 原生 KillAura 的当前目标。
 * 三种布局（Bar / Rounded / Minimal）由子类选择，不是换颜色而已：
 * Bar 是长条血条，Rounded 是卡片式布局，Minimal 只有文字。
 */
public abstract class TargetHUDBased extends Module {

    protected final DragValue position = new DragValue("Position", this, new Vector2d(120.0, 120.0));
    protected final BooleanValue showArmor = new BooleanValue("Armor", this, true);
    protected final BooleanValue showDistance = new BooleanValue("Distance", this, true);

    private static final Color BG_ROUNDED = new Color(12, 12, 16, 190);
    private static final Color BG_BAR = new Color(0, 0, 0, 120);
    private static final Color BG_MINIMAL = new Color(0, 0, 0, 150);
    private static final Color TEXT_EXTRA = new Color(170, 170, 180);
    private static final int SHADOW = 0x5A000000;
    private static final Color HEALTH_HIGH = new Color(80, 220, 120);
    private static final Color HEALTH_MID = new Color(240, 200, 60);
    private static final Color HEALTH_LOW = new Color(230, 70, 70);

    private ModeValue style;
    private ColorValue color;
    private KillAura killAura;
    private EntityLivingBase lastTarget;
    private EntityLivingBase attackTarget;
    private long attackTargetTime;
    private float displayedHealth;
    private final Font nameFont = FontManager.MAIN.a(18, FontWeight.BOLD);
    private final Font healthFont = FontManager.MAIN.a(14, FontWeight.REGULAR);
    private final Font smallFont = FontManager.MAIN.a(12, FontWeight.REGULAR);

    // 渲染线程按“十分位”缓存血量和距离文本，避免每帧 String.format
    private int lastHealthKey = Integer.MIN_VALUE;
    private String healthText = "0.0";
    private int lastHealthInt = Integer.MIN_VALUE;
    private String healthIntText = "0";
    private int lastDistanceKey = Integer.MIN_VALUE;
    private String distanceText = "0.0m";

    protected TargetHUDBased(int rgb) {
        this.style = new ModeValue("Style", this)
                .add(new SubMode("Minimal"))
                .add(new SubMode("Bar"))
                .add(new SubMode("Rounded"))
                .add(new SubMode("Opai"))
                .setDefault("Minimal");
        this.color = new ColorValue("Color", this, new Color(rgb));
    }

    private EntityLivingBase currentTarget() {
        try {
            // 模块实例常驻，只查一次并缓存，避免每帧线性遍历模块表
            if (this.killAura == null) {
                this.killAura = Client.a.g().c(KillAura.class);
            }
            EntityLivingBase target = this.killAura == null ? null : this.killAura.jE;
            if (target != null && !target.isDead && target.getHealth() > 0.0F) {
                return target;
            }
            if ("Opai".equals(this.style.wo().getName()) && this.attackTarget != null
                    && !this.attackTarget.isDead && this.attackTarget.getHealth() > 0.0F
                    && System.currentTimeMillis() - this.attackTargetTime <= 3000L) {
                return this.attackTarget;
            }
            return null;
        } catch (Throwable throwable) {
            return null;
        }
    }

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (!event.isCancelled() && event.getLiving() instanceof EntityPlayer
                && aEg.thePlayer != null && aEg.theWorld != null) {
            this.attackTarget = event.getLiving();
            this.attackTargetTime = System.currentTimeMillis();
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.attackTarget = null;
        this.lastTarget = null;
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        EntityLivingBase target = this.currentTarget();
        if (target == null || target.isDead || target.getHealth() <= 0.0f) {
            this.lastTarget = null;
            return;
        }
        if (target != this.lastTarget) {
            this.lastTarget = target;
            this.displayedHealth = target.getHealth();
        }
        // 血条平滑，避免服务器跳血导致的血条抽搐
        this.displayedHealth += (target.getHealth() - this.displayedHealth) * 0.25f;

        double x = this.position.apP.x;
        double y = this.position.apP.y;
        String name = target.getName();
        int healthKey = Math.round(this.displayedHealth * 10.0F);
        if (healthKey != this.lastHealthKey) {
            this.lastHealthKey = healthKey;
            this.healthText = String.format("%.1f", healthKey / 10.0F);
        }
        int healthInt = (int) this.displayedHealth;
        if (healthInt != this.lastHealthInt) {
            this.lastHealthInt = healthInt;
            this.healthIntText = String.valueOf(healthInt);
        }
        float maxHealth = Math.max(1.0f, target.getMaxHealth());
        float fraction = Math.min(1.0f, Math.max(0.0f, this.displayedHealth / maxHealth));
        double targetDistance = this.showDistance.wo() ? PlayerUtil.v(target) : 0.0D;
        int distanceKey = (int) Math.round(targetDistance * 10.0D);
        if (distanceKey != this.lastDistanceKey) {
            this.lastDistanceKey = distanceKey;
            this.distanceText = String.format("%.1fm", distanceKey / 10.0F);
        }

        switch (this.style.wo().getName()) {
            case "Opai": {
                if (this.position.aHe.x != 176.0 || this.position.aHe.y != 50.0) {
                    this.position.n(new Vector2d(176.0, 50.0));
                }
                RenderUtil.roundedRectangle(x, y, 176.0, 50.0, 6.0, BG_ROUNDED);
                this.drawHead(target, x + 4.0, y + 4.0);
                this.nameFont.a(name, x + 40.0, y + 6.0, this.color.wo().getRGB());
                String health = this.healthIntText;
                this.healthFont.a(health, x + 168.0 - this.healthFont.getStringWidth(health), y + 7.0, -1);
                if (this.showArmor.wo()) {
                    this.drawArmor(target, x + 40.0, y + 23.0);
                }
                RenderUtil.d(x + 40.0, y + 41.0, 132.0, 5.0, BG_BAR);
                RenderUtil.d(x + 40.0, y + 41.0, 132.0 * fraction, 5.0, this.color.wo());
                if (this.showDistance.wo()) {
                    this.smallFont.a(this.distanceText, x + 148.0, y + 39.0, TEXT_EXTRA.getRGB());
                }
                break;
            }
            case "Rounded": {
                RenderUtil.roundedRectangle(x, y, 148.0, 48.0, 6.0, BG_ROUNDED);
                FontManager.MAIN.a(18, FontWeight.BOLD).a(name, x + 8, y + 7, this.color.wo().getRGB());
                FontManager.MAIN.a(14, FontWeight.REGULAR).a(healthText, x + 140 - FontManager.MAIN.a(14, FontWeight.REGULAR).getStringWidth(healthText), y + 9, -1);
                RenderUtil.d(x + 8, y + 26, 132.0, 7.0, BG_BAR);
                RenderUtil.d(x + 8, y + 26, 132.0 * fraction, 7.0, this.healthColor(fraction));
                String extra = (this.showArmor.wo() ? "ARMOR " + target.getTotalArmorValue() : "")
                        + (this.showDistance.wo() ? "  " + this.distanceText : "");
                FontManager.MAIN.a(12, FontWeight.REGULAR).a(extra, x + 8, y + 36, TEXT_EXTRA.getRGB());
                break;
            }
            case "Minimal": {
                String text = name + "  " + healthText;
                FontManager.MAIN.a(18, FontWeight.BOLD).a(text, x, y, this.color.wo().getRGB());
                FontManager.MAIN.a(18, FontWeight.BOLD).a(text, x + 1, y + 1, SHADOW);
                break;
            }
            default: {
                RenderUtil.d(x, y, 132.0, 34.0, BG_MINIMAL);
                RenderUtil.d(x + 2, y + 26, 128.0 * fraction, 6.0, this.healthColor(fraction));
                FontManager.MAIN.a(16, FontWeight.BOLD).a(name, x + 5, y + 5, this.color.wo().getRGB());
                FontManager.MAIN.a(12, FontWeight.REGULAR).a(healthText, x + 127 - FontManager.MAIN.a(12, FontWeight.REGULAR).getStringWidth(healthText), y + 8, -1);
                break;
            }
        }
    };

    private void drawHead(EntityLivingBase target, double x, double y) {
        if (target instanceof AbstractClientPlayer) {
            GlStateManager.enableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            aEg.getTextureManager().bindTexture(((AbstractClientPlayer) (target)).getLocationSkin());
            Gui.drawScaledCustomSizeModalRect((float)x, (float)y, 8.0F, 8.0F, 8.0F, 8.0F,
                    30, 30, 64.0F, 64.0F);
            GlStateManager.disableBlend();
            return;
        }
        RenderUtil.d(x, y, 30.0, 30.0, BG_BAR);
        String initial = target.getName().isEmpty() ? "?" : target.getName().substring(0, 1);
        this.nameFont.a(initial, x + 9.0, y + 6.0, this.color.wo().getRGB());
    }

    private void drawArmor(EntityLivingBase target, double x, double y) {
        if (!(target instanceof EntityPlayer)) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        GlStateManager.enableBlend();
        GlStateManager.enableRescaleNormal();
        RenderHelper.enableGUIStandardItemLighting();
        try {
            double itemX = x;
            for (int index = 3; index >= 0; --index) {
                ItemStack stack = ((EntityPlayer) (target)).inventory.armorInventory[index];
                if (stack != null) {
                    aEg.getRenderItem().b(stack, (int)itemX, (int)y);
                    aEg.getRenderItem().renderItemOverlays(aEg.fontRendererObj, stack, (int)itemX, (int)y);
                }
                itemX += 18.0;
            }
        } finally {
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.disableBlend();
            GlStateManager.popAttrib();
            GlStateManager.popMatrix();
        }
    }

    private Color healthColor(float fraction) {
        if (fraction > 0.66f) {
            return HEALTH_HIGH;
        }
        if (fraction > 0.33f) {
            return HEALTH_MID;
        }
        return HEALTH_LOW;
    }
}
