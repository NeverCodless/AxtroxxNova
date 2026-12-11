package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;

/**
 * AutoExtinguish，移植自 Augustus：
 * 着火且无抗火时自动放水；火灭后切桶收水并恢复原槽位。
 */
@ModuleInfo(aliases = {"AutoExtinguish - Augustus"}, description = "着火自动放水（移植自 Augustus）", category = Category.PLAYER)
public final class AutoExtinguishAugustus extends Module {

    private int stage;
    private int previousSlot = -1;
    private long placedAt;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.playerController == null || aEg.currentScreen != null) {
            this.reset();
            return;
        }
        boolean burning = aEg.thePlayer.isBurning()
                && !aEg.thePlayer.isPotionActive(Potion.fireResistance);
        if (this.stage == 1) {
            if (burning) {
                if (System.currentTimeMillis() - this.placedAt > 1500L) {
                    this.reset();
                }
                return;
            }
            int bucket = this.findSlot(Items.bucket);
            if (bucket != -1) {
                aEg.thePlayer.inventory.currentItem = bucket;
                MovingObjectPosition target = this.waterTarget();
                if (target != null) {
                    this.use(target);
                }
            }
            this.reset();
            return;
        }
        if (!burning) {
            return;
        }
        int water = this.findSlot(Items.water_bucket);
        if (water == -1) {
            return;
        }
        this.previousSlot = aEg.thePlayer.inventory.currentItem;
        aEg.thePlayer.inventory.currentItem = water;
        MovingObjectPosition target = this.waterTarget();
        if (target != null && this.use(target)) {
            this.stage = 1;
            this.placedAt = System.currentTimeMillis();
        } else {
            this.restoreSlot();
        }
    };

    private MovingObjectPosition waterTarget() {
        float originalPitch = aEg.thePlayer.rotationPitch;
        try {
            aEg.thePlayer.rotationPitch = 90.0F;
            MovingObjectPosition hit = aEg.thePlayer.rayTrace(aEg.playerController.getBlockReachDistance(), 1.0F);
            return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                    && hit.sideHit == EnumFacing.UP ? hit : null;
        } finally {
            aEg.thePlayer.rotationPitch = originalPitch;
        }
    }

    private boolean use(MovingObjectPosition hit) {
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || !aEg.playerController.onPlayerRightClick(aEg.thePlayer, aEg.theWorld,
                held, hit.getBlockPos(), hit.sideHit, hit.hitVec)) {
            return false;
        }
        aEg.thePlayer.swingItem();
        return true;
    }

    private int findSlot(net.minecraft.item.Item item) {
        for (int i = 0; i < InventoryPlayer.getHotbarSize(); i++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() == item) {
                return i;
            }
        }
        return -1;
    }

    private void restoreSlot() {
        if (this.previousSlot != -1 && aEg.thePlayer != null) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
        }
        this.previousSlot = -1;
    }

    private void reset() {
        this.restoreSlot();
        this.stage = 0;
        this.placedAt = 0L;
    }

    @Override
    public void onDisable() {
        this.reset();
    }
}
