package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MovingObjectPosition;

/**
 * AutoAnduril，移植自 Myau：
 * 间隔性地把主手切到带 “Anduril” 名字的剑，保持 N tick 再切回去，用来自动触发格挡。
 * 与原版差异：不依赖 InvWalk，开界面时直接跳过。
 */
@ModuleInfo(aliases = {"AutoAnduril"}, description = "自动切换 Anduril（移植自 Myau）", category = Category.COMBAT)
public final class AutoAnduril extends Module {

    private final NumberValue interval = new NumberValue("Interval", this, 40.0, 0.0, 100.0, 1.0);
    private final NumberValue hold = new NumberValue("Hold", this, 1.0, 0.0, 20.0, 1.0);
    private final BooleanValue speedCheck = new BooleanValue("Speed Check", this, false);

    private int previousSlot = -1;
    private int activeSlot = -1;
    private int intervalTicks = -1;
    private int holdTicks = -1;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 玩家自己换槽了就放弃接管，避免把他手动选的槽位再抢回去
        if (this.previousSlot != -1 && this.activeSlot != -1
                && aEg.thePlayer.inventory.currentItem != this.activeSlot) {
            this.reset();
            return;
        }

        if (this.intervalTicks > 0) {
            this.intervalTicks--;
        } else if (this.intervalTicks == 0) {
            if (!this.hasSpeed() && this.canSwap()) {
                int slot = this.andurilSlot();
                int current = aEg.thePlayer.inventory.currentItem;
                if (slot != -1 && slot != current) {
                    this.previousSlot = current;
                    this.activeSlot = slot;
                    this.switchTo(slot);
                    this.intervalTicks = -1;
                    this.holdTicks = this.hold.wo().intValue();
                    return;
                }
            }
            this.intervalTicks = this.interval.wo().intValue();
            this.holdTicks = -1;
        }

        if (this.holdTicks > 0) {
            this.holdTicks--;
        } else if (this.holdTicks == 0) {
            if (this.previousSlot != -1 && this.canSwap()) {
                this.switchTo(this.previousSlot);
            }
            this.previousSlot = -1;
            this.activeSlot = -1;
            this.holdTicks = -1;
            this.intervalTicks = this.interval.wo().intValue();
        }
    };

    private void switchTo(int slot) {
        if (aEg.playerController == null) {
            return;
        }
        aEg.thePlayer.inventory.currentItem = slot;
        aEg.playerController.syncCurrentPlayItem();
    }

    private boolean canSwap() {
        if (aEg.currentScreen != null) {
            return false;
        }
        // 正在挖方块 / 正在吃东西拉弓时不要抢主手
        // 此 jar 里攻击键是 cgK、使用键是 cgI（keyBindAttack/keyBindUseItem 被混淆）
        if (aEg.objectMouseOver != null
                && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                && aEg.gameSettings.cgK.isKeyDown()) {
            return false;
        }
        ItemStack current = aEg.thePlayer.inventory.getStackInSlot(aEg.thePlayer.inventory.currentItem);
        if (current != null) {
            if (current.getItem() instanceof net.minecraft.item.ItemBlock && aEg.gameSettings.cgI.isKeyDown()) {
                return false;
            }
            if (!(current.getItem() instanceof ItemSword) && aEg.thePlayer.isUsingItem()) {
                return false;
            }
        }
        return true;
    }

    private boolean hasSpeed() {
        if (!this.speedCheck.wo()) {
            return false;
        }
        PotionEffect effect = aEg.thePlayer.getActivePotionEffect(Potion.moveSpeed);
        return effect != null && effect.getAmplifier() > 0;
    }

    /** 名字里带 anduril 的剑，找不到返回 -1。 */
    private int andurilSlot() {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack != null && stack.getItem() instanceof ItemSword && stack.hasDisplayName()
                    && stack.getDisplayName().toLowerCase().contains("anduril")) {
                return slot;
            }
        }
        return -1;
    }

    private void reset() {
        this.previousSlot = -1;
        this.activeSlot = -1;
        this.intervalTicks = this.interval.wo().intValue();
        this.holdTicks = -1;
    }

    @Override
    public void onEnable() {
        this.reset();
    }

    @Override
    public void onDisable() {
        if (this.previousSlot != -1 && aEg.thePlayer != null && aEg.playerController != null) {
            this.switchTo(this.previousSlot);
        }
        this.previousSlot = -1;
        this.activeSlot = -1;
        this.intervalTicks = -1;
        this.holdTicks = -1;
    }
}
