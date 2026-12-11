package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.input.Mouse;

/**
 * AutoTool，移植自 RavenB4：
 * 准星停留方块 HoverDelay tick 后，按 ItemTool.getStrVsBlock 选最快工具并切槽；
 * 支持鼠标/右键/潜行/手持工具/方块/交互方块过滤，离开方块后还原原槽。
 */
@ModuleInfo(aliases = {"AutoTool - RavenB4"}, description = "自动切换挖掘工具（移植自 RavenB4）", category = Category.COMBAT)
public final class AutoToolRavenB4 extends Module {

    private final NumberValue hoverDelay = new NumberValue("Hover Delay", this, 2.0, 0.0, 10.0, 1.0);
    private final BooleanValue disableOnInteractable = new BooleanValue("Disable on interactable", this, true);
    private final BooleanValue disableHoldingBlocks = new BooleanValue("Disable holding blocks", this, true);
    private final BooleanValue disableRightClick = new BooleanValue("Disable right click", this, true);
    private final BooleanValue enableHoldingTools = new BooleanValue("Enable holding tools", this, false);
    private final BooleanValue enableSneaking = new BooleanValue("Enable sneaking", this, false);
    private final BooleanValue requireMouseDown = new BooleanValue("Require mouse down", this, true);
    private final BooleanValue swapToPrevious = new BooleanValue("Swap to previous", this, true);

    private int previousSlot = -1;
    private int hoverTicks;
    private boolean swapped;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || this.disableHoldingBlocks.wo() && this.holdingBlock()
                || this.requireMouseDown.wo() && !Mouse.isButtonDown(0)
                || this.disableRightClick.wo() && Mouse.isButtonDown(1)
                || !this.modeAllowed()) {
            this.restore();
            return;
        }
        if (aEg.objectMouseOver == null || aEg.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            this.hoverTicks = 0;
            this.restore();
            return;
        }
        if (this.hoverTicks < this.hoverDelay.wo().intValue()) {
            this.hoverTicks++;
            return;
        }
        Block block = aEg.theWorld.getBlockState(aEg.objectMouseOver.getBlockPos()).getBlock();
        if (this.disableOnInteractable.wo() && aEg.theWorld.getTileEntity(aEg.objectMouseOver.getBlockPos()) != null) {
            this.restore();
            return;
        }
        int slot = this.bestToolSlot(block);
        if (slot == -1 || slot == aEg.thePlayer.inventory.currentItem) {
            this.restore();
            return;
        }
        if (!this.swapped && this.swapToPrevious.wo()) {
            this.previousSlot = aEg.thePlayer.inventory.currentItem;
        }
        aEg.thePlayer.inventory.currentItem = slot;
        aEg.playerController.syncCurrentPlayItem();
        this.swapped = true;
    };

    private boolean modeAllowed() {
        if (!this.enableHoldingTools.wo() && !this.enableSneaking.wo()) {
            return true;
        }
        return this.enableSneaking.wo() && aEg.thePlayer.isSneaking()
                || this.enableHoldingTools.wo() && this.holdingTool();
    }

    private int bestToolSlot(Block block) {
        int best = -1;
        float bestSpeed = 1.0F;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack == null || !(stack.getItem() instanceof ItemTool)) {
                continue;
            }
            float speed = ((ItemTool) (stack.getItem())).getStrVsBlock(stack, block);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                best = i;
            }
        }
        return best;
    }

    private boolean holdingBlock() {
        ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && held.getItem() instanceof ItemBlock;
    }

    private boolean holdingTool() {
        ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && held.getItem() instanceof ItemTool;
    }

    private void restore() {
        if (this.previousSlot != -1 && aEg.thePlayer != null
                && aEg.thePlayer.inventory.currentItem != this.previousSlot) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
            aEg.playerController.syncCurrentPlayItem();
        }
        this.previousSlot = -1;
        this.swapped = false;
        this.hoverTicks = 0;
    }

    @Override
    public void onDisable() {
        this.restore();
    }
}