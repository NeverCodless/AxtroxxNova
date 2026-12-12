package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemSword;

/**
 * AutoBlock Fake，移植自 RavenB4 的假格挡动画思路：
 * 持剑且附近有目标时，只改 itemInUseCount 让第三人称看起来在格挡，不按右键、不扣包。
 * 与 AutoBlock - RavenB4（真实格挡）/ AutoBlock Combat - Slinky（扣包+假动作）独立。
 */
@ModuleInfo(aliases = {"AutoBlock Fake - RavenB4"}, description = "假格挡动画（RavenB4 变体）", category = Category.COMBAT)
public final class AutoBlockFakeRavenB4 extends Module {

    private final NumberValue range = new NumberValue("Range", this, 4.5, 1.0, 8.0, 0.1);
    private final NumberValue maxHurtTime = new NumberValue("Max hurt time", this, 500.0, 0.0, 1000.0, 50.0);
    private final BooleanValue requireTarget = new BooleanValue("Require target", this, true);

    private int counter = 72000;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.resetAnimation();
            return;
        }
        boolean sword = aEg.thePlayer.getHeldItem() != null && aEg.thePlayer.getHeldItem().getItem() instanceof ItemSword;
        boolean target = !this.requireTarget.wo() || this.hasTarget();
        boolean hurtOk = aEg.thePlayer.hurtTime <= (int)Math.ceil(this.maxHurtTime.wo().doubleValue() / 50.0);
        if (!sword || !target || !hurtOk || aEg.thePlayer.isUsingItem()) {
            this.resetAnimation();
            return;
        }
        this.counter = Math.max(0, this.counter - 1);
        aEg.thePlayer.itemInUseCount = this.counter;
    };

    private boolean hasTarget() {
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.isEnabled() && aura.jE != null
                && aura.jE.getDistanceSqToEntity(aEg.thePlayer) <= this.range.wo().doubleValue() * this.range.wo().doubleValue()) {
            return true;
        }
        double rangeSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || entity == aEg.thePlayer
                    || ((EntityLivingBase) (entity)).isDead
                    || ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer) > rangeSq) {
                continue;
            }
            // 队友/好友/机器人不该触发假格挡
            if (entity instanceof net.minecraft.entity.player.EntityPlayer
                    && (com.alan.clients.util.social.FriendManager.isFriend(entity.getName())
                        || com.alan.clients.util.player.PlayerUtil.sameTeam((EntityLivingBase) entity)
                        || com.alan.clients.module.impl.combat.TeamsAugustus.isTeammate((EntityLivingBase) entity))) {
                continue;
            }
            if (com.alan.clients.Client.a != null && com.alan.clients.Client.a.getBotManager().a(entity)) {
                continue;
            }
            return true;
        }
        return false;
    }

    private void resetAnimation() {
        this.counter = 72000;
        if (aEg.thePlayer != null && !aEg.thePlayer.isUsingItem()) {
            aEg.thePlayer.itemInUseCount = 0;
        }
    }

    @Override
    public void onDisable() {
        this.resetAnimation();
    }
}