package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;

/**
 * TPAura，移植自 RavenB4：
 * 每 tick 找范围内第一个玩家，把自己瞬移到对方随机偏移位置并直接攻击；
 * 每次受击（hurtTime==maxHurtTime）重新随机偏移。与 Augustus 的路径步进 TPAura 不同。
 */
@ModuleInfo(aliases = {"TPAura - RavenB4"}, description = "随机偏移瞬移攻击（移植自 RavenB4）", category = Category.COMBAT)
public final class TPAuraRavenB4 extends Module {

    private final NumberValue range = new NumberValue("Range", this, 6.0, 1.0, 30.0, 0.5);
    private final BooleanValue weaponOnly = new BooleanValue("Weapon Only", this, true);

    private double offX;
    private double offY;
    private double offZ;

    @Override
    public void onEnable() {
        this.newOffset();
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (aEg.thePlayer.maxHurtTime > 0 && aEg.thePlayer.hurtTime == aEg.thePlayer.maxHurtTime) {
            this.newOffset();
        }
        if (this.weaponOnly.wo() && !this.holdingWeapon()) {
            return;
        }
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.isDead || player.getDistanceToEntity(aEg.thePlayer) > this.range.wo().doubleValue()
                    || Client.a.getBotManager().a(player)) {
                continue;
            }
            aEg.thePlayer.setPosition(player.posX + this.offX, player.posY + this.offY, player.posZ + this.offZ);
            aEg.playerController.attackEntity(aEg.thePlayer, player);
            break;
        }
    };

    private void newOffset() {
        this.offX = ThreadLocalRandom.current().nextInt(-15, 16) / 10.0;
        this.offY = ThreadLocalRandom.current().nextInt(10, 16) / 10.0;
        this.offZ = ThreadLocalRandom.current().nextInt(-15, 16) / 10.0;
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }
}