package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MovingObjectPosition;

/**
 * TriggerBot，移植自 NightX：
 * 准星压在目标身上时按设定的 CPS 自动攻击。
 * 原版在 Render3D 里跑（受帧率影响），这里改到 PreUpdate，按 tick 计时更稳定。
 */
@ModuleInfo(aliases = {"TriggerBot"}, description = "准星触发自动攻击（移植自 NightX）", category = Category.COMBAT)
public final class TriggerBot extends Module {

    private final NumberValue minCps = new NumberValue("Min CPS", this, 10.0, 1.0, 20.0, 1.0);
    private final NumberValue maxCps = new NumberValue("Max CPS", this, 12.0, 1.0, 20.0, 1.0);
    private final BooleanValue onlyWeapon = new BooleanValue("Only Weapon", this, false);
    private final BooleanValue teams = new BooleanValue("Teams", this, true);
    private final BooleanValue botCheck = new BooleanValue("Bot Check", this, true);

    private long nextAttack;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        // 吃东西/拉弓时不抢攻击
        if (aEg.thePlayer.isUsingItem()) {
            return;
        }
        if (this.onlyWeapon.wo()) {
            ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword)) {
                return;
            }
        }
        if (System.currentTimeMillis() < this.nextAttack) {
            return;
        }

        MovingObjectPosition mouseOver = aEg.objectMouseOver;
        if (mouseOver == null || mouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY) {
            return;
        }
        Entity entity = mouseOver.entityHit;
        if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer
                || ((EntityLivingBase) (entity)).isDead || ((EntityLivingBase) (entity)).getHealth() <= 0.0F) {
            return;
        }
        if (FriendManager.isFriend(((EntityLivingBase) (entity)).getName())) {
            return;
        }
        if (this.teams.wo() && aEg.thePlayer.getTeam() != null && aEg.thePlayer.getTeam() == ((EntityLivingBase) (entity)).getTeam()) {
            return;
        }
        if (this.botCheck.wo() && Client.a.getBotManager().a(((EntityLivingBase) (entity)))) {
            return;
        }

        double min = Math.max(1.0, this.minCps.wo().doubleValue());
        double max = Math.max(min, this.maxCps.wo().doubleValue());
        double cps = min + ThreadLocalRandom.current().nextDouble() * (max - min);
        this.nextAttack = System.currentTimeMillis() + (long) (1000.0 / cps);

        aEg.playerController.attackEntity(aEg.thePlayer, ((EntityLivingBase) (entity)));
        aEg.thePlayer.swingItem();
    };

    @Override
    public void onEnable() {
        this.nextAttack = 0L;
    }

    @Override
    public void onDisable() {
        this.nextAttack = 0L;
    }
}
