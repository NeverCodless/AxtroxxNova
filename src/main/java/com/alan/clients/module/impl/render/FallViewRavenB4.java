package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.block.Block;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;

/**
 * Fall View，移植自 RavenB4：
 * 俯视且脚下落差大于 4 格时，在屏幕中央显示下落距离、预计伤害与剩余血量。
 */
@ModuleInfo(aliases = {"Fall View - RavenB4"}, description = "下落伤害预览（移植自 RavenB4）", category = Category.RENDER)
public final class FallViewRavenB4 extends Module {

    private static final Font FONT = FontManager.MAIN.a(17, FontWeight.BOLD);

    private final BooleanValue disableWhileFlying = new BooleanValue("Disable while flying", this, true);
    private final BooleanValue onlyWhileSneaking = new BooleanValue("Only while sneaking", this, false);
    private final BooleanValue showDamage = new BooleanValue("Show damage", this, true);
    private final BooleanValue showDistance = new BooleanValue("Show distance", this, true);
    private final BooleanValue showRemainingHealth = new BooleanValue("Show remaining health", this, false);

    private String text;
    private int color;
    private double fallFrom;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.active()) {
            this.text = null;
            return;
        }
        double distance = this.distanceToGround(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
        if (distance < 4.0) {
            this.text = null;
            this.fallFrom = 0.0;
            return;
        }
        if (this.fallFrom > 0.0 && aEg.thePlayer.fallDistance > 0.0F) {
            distance = this.fallFrom;
        } else {
            this.fallFrom = distance;
        }

        double damage = Math.floor(distance - 3.0);
        PotionEffect jump = aEg.thePlayer.getActivePotionEffect(Potion.jump);
        if (jump != null) {
            damage -= jump.getAmplifier() + 1;
        }
        if (damage <= 0.0) {
            this.text = null;
            return;
        }
        PotionEffect resistance = aEg.thePlayer.getActivePotionEffect(Potion.resistance);
        if (resistance != null) {
            damage *= 1.0 - 0.2 * (resistance.getAmplifier() + 1);
        }
        ItemStack boots = aEg.thePlayer.getEquipmentInSlot(1);
        if (boots != null) {
            int level = EnchantmentHelper.getEnchantmentLevel(Enchantment.featherFalling.effectId, boots);
            if (level > 0) {
                damage *= Math.max(0.0, 1.0 - Math.min(20, (6 + level * level) * 2.5 / 3.0) / 50.0);
                damage = Math.max(0.0, Math.ceil(damage) - 1.0);
            }
        }
        if (damage <= 0.0) {
            this.text = null;
            return;
        }

        double health = aEg.thePlayer.getHealth();
        this.color = damage >= health ? 0xFF5555 : damage >= health * 0.6 ? 0xFFAA00
                : damage >= health * 0.3 ? 0xFFFF55 : 0x55FF55;
        StringBuilder builder = new StringBuilder();
        if (this.showDistance.wo()) {
            builder.append((int) distance).append('m');
        }
        if (this.showDamage.wo()) {
            if (builder.length() > 0) builder.append("  ");
            builder.append((int) damage).append(" dmg");
        }
        if (this.showRemainingHealth.wo()) {
            if (builder.length() > 0) builder.append("  ");
            builder.append(Math.max(0, (int) (health - damage))).append(" hp");
        }
        this.text = builder.length() == 0 ? null : builder.toString();
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (this.text == null || aEg.gameSettings.hideGUI) {
            return;
        }
        float x = (event.getScaledResolution().getScaledWidth() - FONT.getStringWidth(this.text)) / 2.0F;
        float y = event.getScaledResolution().getScaledHeight() / 2.0F - 15.0F;
        FONT.b(this.text, x + 1.0F, y + 1.0F, 0x66000000);
        FONT.b(this.text, x, y, this.color);
    };

    private boolean active() {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.thePlayer.rotationPitch < 55.0F) {
            return false;
        }
        if (this.disableWhileFlying.wo() && aEg.thePlayer.capabilities.isFlying) {
            return false;
        }
        return !this.onlyWhileSneaking.wo() || aEg.thePlayer.isSneaking();
    }

    private double distanceToGround(double x, double y, double z) {
        int blockX = MathHelper.floor_double(x);
        int blockZ = MathHelper.floor_double(z);
        int startY = MathHelper.floor_double(y) - 1;
        for (int offset = 0; offset < 48; offset++) {
            int blockY = startY - offset;
            Block block = aEg.theWorld.getBlockState(new BlockPos(blockX, blockY, blockZ)).getBlock();
            if (block != null && block.getMaterial().isSolid()) {
                return y - blockY - 1.0;
            }
        }
        return -1.0;
    }

    @Override
    public void onDisable() {
        this.text = null;
        this.fallFrom = 0.0;
    }
}
