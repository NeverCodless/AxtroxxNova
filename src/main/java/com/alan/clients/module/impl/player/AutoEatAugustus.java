package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;

/**
 * AutoEat，移植自 Augustus：
 * 饥饿值低于阈值时自动切到最佳食物并持续使用，结束后恢复原快捷栏槽位。
 */
@ModuleInfo(aliases = {"AutoEat - Augustus"}, description = "自动进食（移植自 Augustus）", category = Category.PLAYER)
public final class AutoEatAugustus extends Module {

    private final NumberValue hunger = new NumberValue("Hunger", this, 20.0, 0.0, 20.0, 1.0);
    private final BooleanValue useGapple = new BooleanValue("Use Gapple", this, false);
    // 参考的 NotWhileKillAura / NotWhileScaffold：与连杀/施工互斥，避免抢操作
    private final BooleanValue notWhileKillAura = new BooleanValue("Not While KillAura", this, false);
    private final BooleanValue notWhileScaffold = new BooleanValue("Not While Scaffold", this, true);

    private int foodSlot = -1;
    private int previousSlot = -1;
    private long lastUse;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings == null || aEg.currentScreen != null) {
            this.restore();
            return;
        }
        if (!this.shouldEat()) {
            this.restore();
            return;
        }
        if (this.foodSlot == -1) {
            this.foodSlot = this.findFoodSlot();
            if (this.foodSlot == -1) {
                return;
            }
            this.previousSlot = aEg.thePlayer.inventory.currentItem;
            aEg.thePlayer.inventory.currentItem = this.foodSlot;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemFood)) {
            this.restore();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastUse >= 100L) {
            this.lastUse = now;
            try {
                aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
                aEg.thePlayer.setItemInUse(held, 32);
            } catch (Throwable throwable) {
                // 使用失败时也要还原手持槽，避免玩家手上物品被留在食物槽
                this.restore();
                throw throwable;
            }
        }
    };

    private boolean shouldEat() {
        if (!(aEg.thePlayer.getFoodStats().getFoodLevel() < this.hunger.wo().intValue()
                && aEg.thePlayer.ticksExisted > 20)) {
            return false;
        }
        if (this.notWhileKillAura.wo()) {
            KillAura aura = this.e(KillAura.class);
            if (aura != null && aura.isEnabled() && aura.jE != null) {
                return false;
            }
        }
        if (this.notWhileScaffold.wo()) {
            Scaffold scaffold = this.e(Scaffold.class);
            if (scaffold != null && scaffold.isEnabled()) {
                return false;
            }
        }
        return true;
    }

    private int findFoodSlot() {
        int bestFood = -1;
        double bestFoodScore = -1.0;
        int gapple = -1;
        for (int i = 0; i < InventoryPlayer.getHotbarSize(); i++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(i);
            if (stack == null || !(stack.getItem() instanceof ItemFood)) {
                continue;
            }
            if (stack.getItem() == Items.golden_apple) {
                if (gapple == -1) gapple = i;
                continue;
            }
            double score = ((ItemFood) stack.getItem()).getHealAmount(stack) + stack.stackSize * 0.01;
            if (score > bestFoodScore) {
                bestFoodScore = score;
                bestFood = i;
            }
        }
        return bestFood != -1 ? bestFood : this.useGapple.wo() ? gapple : -1;
    }

    private void restore() {
        if (this.foodSlot != -1 && this.previousSlot != -1 && aEg.thePlayer != null) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
        }
        this.foodSlot = -1;
        this.previousSlot = -1;
    }

    @Override
    public void onDisable() {
        this.restore();
    }
}
