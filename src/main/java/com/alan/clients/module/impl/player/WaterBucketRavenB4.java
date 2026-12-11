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
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;

/**
 * Water Bucket，移植自 RavenB4：
 * 下落达到阈值时向脚下上方方块面放水，落地后可选收回水源。
 * Silent aim 只在计算射线时临时俯视，不改客户端可见视角。
 */
@ModuleInfo(aliases = {"Water Bucket - RavenB4"}, description = "摔落自动放水（移植自 RavenB4）", category = Category.PLAYER)
public final class WaterBucketRavenB4 extends Module {

    private final NumberValue minimumFallDistance = new NumberValue("Minimum fall distance", this, 3.0, 1.0, 20.0, 0.5);
    private final BooleanValue pickupWater = new BooleanValue("Pickup water", this, true);
    private final BooleanValue silentAim = new BooleanValue("Silent aim", this, true);
    private final BooleanValue switchToItem = new BooleanValue("Switch to item", this, true);

    private int stage;
    private long placedAt;
    private int previousSlot = -1;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.playerController == null
                || aEg.currentScreen != null) {
            this.reset();
            return;
        }
        if (this.stage == 1) {
            this.tickPlaced();
            return;
        }
        if (this.stage != 0) {
            this.stage = 0;
            return;
        }
        if (aEg.thePlayer.capabilities.isFlying || aEg.thePlayer.capabilities.isCreativeMode
                || aEg.thePlayer.onGround || aEg.thePlayer.isInWater()
                || aEg.thePlayer.fallDistance < this.minimumFallDistance.wo().floatValue()
                || !this.silentAim.wo() && aEg.thePlayer.rotationPitch < 77.0F) {
            return;
        }
        int slot = this.waterSlot();
        if (slot == -1) {
            return;
        }
        MovingObjectPosition target = this.target();
        if (target == null) {
            return;
        }
        if (this.switchToItem.wo() && slot != aEg.thePlayer.inventory.currentItem) {
            this.previousSlot = aEg.thePlayer.inventory.currentItem;
            aEg.thePlayer.inventory.currentItem = slot;
            // 切槽必须同步 C09，否则服务端仍按旧槽处理放水/收回
            aEg.playerController.syncCurrentPlayItem();
        }
        if (this.use(target)) {
            this.stage = 1;
            this.placedAt = System.currentTimeMillis();
        }
    };

    private void tickPlaced() {
        if (!aEg.thePlayer.onGround) {
            if (System.currentTimeMillis() - this.placedAt > 1000L) {
                this.reset();
            }
            return;
        }
        if (this.pickupWater.wo() && this.holding(Items.bucket)) {
            MovingObjectPosition target = this.target();
            if (target != null) {
                this.use(target);
            }
        }
        this.restoreSlot();
        this.reset();
    }

    private MovingObjectPosition target() {
        float originalPitch = aEg.thePlayer.rotationPitch;
        try {
            if (this.silentAim.wo()) {
                aEg.thePlayer.rotationPitch = 90.0F;
            }
            MovingObjectPosition hit = aEg.thePlayer.rayTrace(aEg.playerController.getBlockReachDistance(), 1.0F);
            if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                    && hit.sideHit == EnumFacing.UP) {
                return hit;
            }
            return null;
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
        // 参考同时发一次 useItem，确保服务端登记物品使用
        aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
        return true;
    }

    private boolean holding(Item item) {
        ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && held.getItem() == item;
    }

    private int waterSlot() {
        for (int i = 0; i < InventoryPlayer.getHotbarSize(); i++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() == Items.water_bucket) {
                return i;
            }
        }
        return -1;
    }

    private void restoreSlot() {
        if (this.previousSlot != -1 && this.previousSlot < InventoryPlayer.getHotbarSize()) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
            aEg.playerController.syncCurrentPlayItem();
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
