package com.alan.clients.module.impl.player;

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
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/**
 * CombatPearl，移植自 Augustus（核心逻辑）：
 * 血量低于阈值且最后攻击目标距离较远时，向当前视线方向掷出末影珍珠拉开距离；掷后恢复原槽。
 * 说明：Augustus 原版针对“敌方珍珠”的 ProjectileSimulator 预测拦截部分未复刻（依赖私有模拟器）。
 */
@ModuleInfo(aliases = {"CombatPearl - Augustus"}, description = "低血距远掷珍珠（移植自 Augustus）", category = Category.PLAYER)
public final class CombatPearlAugustus extends Module {

    private final NumberValue minHealth = new NumberValue("Min Health", this, 4.0, 0.0, 20.0, 0.5);
    private final NumberValue minDistance = new NumberValue("Min Distance", this, 10.0, 0.0, 30.0, 1.0);
    private final NumberValue cooldown = new NumberValue("Cooldown (ms)", this, 600.0, 0.0, 3000.0, 50.0);
    // 静默切槽：用 C09 临时切到珍珠槽再 C08 掷出，不改变本地 currentItem（服务端看到的槽位与本地一致）
    // 默认关闭：Nova 无参考的 SilentSlotManager，此处为近似实现，保持原真实切槽行为为默认
    private final BooleanValue silentSlotSwitching = new BooleanValue("Silent Slot Switching", this, false);

    private EntityLivingBase lastTarget;
    private long lastThrown;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> this.lastTarget = event.getLiving();

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastThrown < this.cooldown.wo().longValue()) {
            return;
        }
        EntityLivingBase target = this.lastTarget;
        if (target == null || target.isDead) {
            return;
        }
        if (aEg.thePlayer.getHealth() >= this.minHealth.wo().floatValue()) {
            return;
        }
        if (aEg.thePlayer.getDistanceToEntity(target) < this.minDistance.wo().floatValue()) {
            return;
        }
        int pearlSlot = this.findPearlSlot();
        if (pearlSlot == -1) {
            return;
        }
        if (this.silentSlotSwitching.wo()) {
            // 静默：只发 C09 切槽包 + C08 放置包，本地 currentItem 不变
            ItemStack pearl = aEg.thePlayer.inventory.getStackInSlot(pearlSlot);
            if (pearl != null && pearl.getItem() == Items.ender_pearl) {
                PacketUtil.sendNoEvent(new net.minecraft.network.play.client.l(pearlSlot));
                PacketUtil.sendNoEvent(new net.minecraft.network.play.client.C08PacketPlayerBlockPlacement(pearl));
                this.lastThrown = now;
            }
            return;
        }
        int previousSlot = aEg.thePlayer.inventory.currentItem;
        aEg.thePlayer.inventory.currentItem = pearlSlot;
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held != null && held.getItem() == Items.ender_pearl && aEg.playerController != null) {
            aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
            this.lastThrown = now;
        }
        aEg.thePlayer.inventory.currentItem = previousSlot;
    };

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
        this.lastTarget = null;
        this.lastThrown = 0L;
    }
}