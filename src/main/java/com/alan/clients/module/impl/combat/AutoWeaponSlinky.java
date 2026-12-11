package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MovingObjectPosition;

/**
 * AutoWeapon，移植自 Slinky C++：
 * 准星持续指向可攻击玩家 Activation time tick 后，切到 hotbar 第一把剑/斧；
 * 吃东西、按住攻击键（可选）、好友/队友/机器人、已持武器时不切。
 * 源的 Weapons 模块决定武器槽，这里用第一把剑优先、斧次之近似。
 */
@ModuleInfo(aliases = {"AutoWeapon - Slinky"}, description = "指向玩家后切武器（移植自 Slinky）", category = Category.COMBAT)
public final class AutoWeaponSlinky extends Module {

    private final NumberValue activationTime = new NumberValue("Activation time", this, 2.0, 0.0, 10.0, 1.0);
    private final BooleanValue requireMousePressed = new BooleanValue("Require mouse pressed", this, true);

    private int ticksSinceTarget;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (aEg.thePlayer.isUsingItem()
                || this.requireMousePressed.wo() && !aEg.gameSettings.cgK.isKeyDown()
                || aEg.objectMouseOver == null
                || aEg.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY
                || !(aEg.objectMouseOver.entityHit instanceof EntityPlayer)
                || FriendManager.isFriend(((EntityPlayer) (aEg.objectMouseOver.entityHit)).getName())
                || TeamsExhibition.isSameTeam(((EntityPlayer) (aEg.objectMouseOver.entityHit)))
                || Client.a.getBotManager().a(((EntityPlayer) (aEg.objectMouseOver.entityHit)))
                || this.holdingWeapon()) {
            this.ticksSinceTarget = 0;
            return;
        }
        int weaponSlot = this.findWeaponSlot();
        if (weaponSlot == -1 || weaponSlot == aEg.thePlayer.inventory.currentItem) {
            this.ticksSinceTarget = 0;
            return;
        }
        if (this.ticksSinceTarget <= this.activationTime.wo().intValue()) {
            this.ticksSinceTarget++;
            return;
        }
        aEg.thePlayer.inventory.currentItem = weaponSlot;
        aEg.playerController.syncCurrentPlayItem();
        this.ticksSinceTarget = 0;
    };

    private int findWeaponSlot() {
        int configured = WeaponsSlinky.findFirstWeaponSlot();
        if (configured != -1) {
            return configured;
        }
        int axe = -1;
        for (int i = 0; i < 9; i++) {
            net.minecraft.item.ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack == null) {
                continue;
            }
            if (stack.getItem() instanceof ItemSword) {
                return i;
            }
            if (stack.getItem() instanceof ItemAxe && axe == -1) {
                axe = i;
            }
        }
        return axe;
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return WeaponsSlinky.isWeapon(held) || held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    @Override
    public void onDisable() {
        this.ticksSinceTarget = 0;
    }
}