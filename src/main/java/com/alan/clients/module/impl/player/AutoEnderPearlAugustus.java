package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * AutoEnderPearl，移植自 Augustus：
 * 玩家向虚空下落且没有落点时自动丢末影珍珠，使用后自动恢复原槽位。
 */
@ModuleInfo(aliases = {"AutoEnderPearl - Augustus"}, description = "虚空下落自动丢珍珠（移植自 Augustus）", category = Category.PLAYER)
public final class AutoEnderPearlAugustus extends Module {

    private final NumberValue minimumFallDistance = new NumberValue("Minimum fall distance", this, 3.0, 1.0, 20.0, 0.5);
    private final BooleanValue onlyIfFallingIntoVoid = new BooleanValue("Only if falling into void", this, true);
    private final BooleanValue autoDisable = new BooleanValue("Auto disable", this, true);

    private long thrownAt;
    private boolean thrown;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (this.thrown) {
            if (now - this.thrownAt > 3000L || aEg.thePlayer.onGround) {
                this.thrown = false;
            }
            return;
        }
        if (!this.shouldThrow()) {
            return;
        }
        int pearlSlot = this.findPearlSlot();
        if (pearlSlot == -1) {
            return;
        }
        int previousSlot = aEg.thePlayer.inventory.currentItem;
        aEg.thePlayer.inventory.currentItem = pearlSlot;
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held != null && held.getItem() == Items.ender_pearl
                && aEg.playerController != null) {
            // sendUseItem 内部会 syncCurrentPlayItem(C09)，无需手动同步槽位
            aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
            this.thrown = true;
            this.thrownAt = now;
            if (this.autoDisable.wo()) {
                this.toggle();
            }
        }
        aEg.thePlayer.inventory.currentItem = previousSlot;
    };

    private boolean shouldThrow() {
        if (aEg.thePlayer.onGround) {
            return false;
        }
        if (!this.onlyIfFallingIntoVoid.wo()) {
            return true;
        }
        if (aEg.thePlayer.fallDistance < this.minimumFallDistance.wo().floatValue()) {
            return false;
        }
        MovingObjectPosition hit = aEg.theWorld.rayTraceBlocks(
                new Vec3(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ),
                // 固定向下探 64 格：覆盖高空时 y<0 的地面/虚空，比只探到 y=0 更准
                new Vec3(aEg.thePlayer.posX, aEg.thePlayer.posY - 64.0, aEg.thePlayer.posZ),
                true);
        return hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK;
    }

    private int findPearlSlot() {
        for (int i = 0; i < InventoryPlayer.getHotbarSize(); i++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() == Items.ender_pearl) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void onDisable() {
        this.thrown = false;
        this.thrownAt = 0L;
    }
}
