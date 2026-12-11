package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.l;

/**
 * SilentMurder Timer，移植自 Augustus Timer 模式：
 * 攻击时只发 C09 切 Murder 武器，若当前 tick 是 1 则补到 2；
 * 下一 tick 发回原槽，并在需要时扣回 1 tick 平衡计时器。与 SilentMurder - Augustus（双模式）独立。
 */
@ModuleInfo(aliases = {"SilentMurder Timer - Augustus"}, description = "Timer 切武器（Augustus Timer 变体）", category = Category.COMBAT)
public final class SilentMurderTimerAugustus extends Module {

    private final NumberValue tickDelay = new NumberValue("Tick Delay", this, 10.0, 0.0, 20.0, 1.0);
    private final BooleanValue bypassBalance = new BooleanValue("Bypass balance checks", this, true);

    private int lastAttackTick = Integer.MIN_VALUE;
    private int previousSlot = -1;
    private boolean pendingBalanceSkip;
    private boolean usedTimerBoost;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.previousSlot = -1;
        int slot = this.findWeaponSlot();
        if (slot == -1 || slot == aEg.thePlayer.inventory.currentItem
                || aEg.thePlayer.ticksExisted - this.lastAttackTick <= this.tickDelay.wo().intValue()) {
            return;
        }
        this.lastAttackTick = aEg.thePlayer.ticksExisted;
        this.previousSlot = aEg.thePlayer.inventory.currentItem;
        PacketUtil.sendNoEvent(new l(slot));
        if (aEg.timer.elapsedTicks == 1) {
            aEg.timer.elapsedTicks = 2;
            this.usedTimerBoost = true;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (this.previousSlot != -1) {
            PacketUtil.sendNoEvent(new l(this.previousSlot));
            this.previousSlot = -1;
            if (this.usedTimerBoost && this.bypassBalance.wo()) {
                this.pendingBalanceSkip = true;
            }
            this.usedTimerBoost = false;
        }
        if (this.pendingBalanceSkip && aEg.timer.elapsedTicks > 0) {
            aEg.timer.elapsedTicks--;
            aEg.timer.bWm = 0.0F;
            this.pendingBalanceSkip = false;
        }
    };

    private int findWeaponSlot() {
        for (int i = 36; i < 45; i++) {
            ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(i).getStack();
            if (stack != null && (SilentMurderAugustus.WEAPONS.contains(stack.getItem()) || stack.getItem() instanceof ItemDye)) {
                return i - 36;
            }
        }
        return -1;
    }

    @Override
    public void onDisable() {
        if (this.previousSlot != -1) {
            PacketUtil.sendNoEvent(new l(this.previousSlot));
        }
        this.previousSlot = -1;
        this.pendingBalanceSkip = false;
        this.usedTimerBoost = false;
    }
}