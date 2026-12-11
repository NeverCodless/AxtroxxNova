package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.player.PlayerUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;

/**
 * AutoBlock 公用底座：有目标时自动格挡。
 * Packet：先发 C07 解除再发 C08 格挡，服务端认可；Fake：只改本地状态，不发包（更隐蔽）。
 */
public abstract class AutoBlockBase extends Module {

    protected ModeValue mode;
    protected NumberValue range;
    protected boolean blocking;

    protected AutoBlockBase(String defaultMode, double rangeDefault) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Packet")).add(new SubMode("Fake")).setDefault(defaultMode);
        this.range = new NumberValue("Range", this, rangeDefault, 1.0, 6.0, 0.1);
    }

    private EntityLivingBase target() {
        try {
            KillAura killAura = Client.a.g().c(KillAura.class);
            return killAura == null ? null : killAura.jE;
        } catch (Throwable throwable) {
            return null;
        }
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        boolean sword = held != null && held.getItem() instanceof ItemSword;
        EntityLivingBase target = this.target();
        boolean shouldBlock = sword && target != null
                && PlayerUtil.v(target) <= this.range.wo().doubleValue();

        if (!shouldBlock) {
            if (this.blocking) {
                PacketUtil.send(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM,
                        BlockPos.ORIGIN, EnumFacing.DOWN));
                aEg.thePlayer.stopUsingItem();
                this.blocking = false;
            }
            return;
        }

        if ("Fake".equals(this.mode.wo().getName())) {
            aEg.thePlayer.setItemInUse(held, held.getMaxItemUseDuration());
            this.blocking = true;
            return;
        }

        // 只在开始格挡时发一次包，持续每 tick 发包会被 Grim 判定为 BadPackets
        if (this.blocking) {
            aEg.thePlayer.setItemInUse(held, held.getMaxItemUseDuration());
            return;
        }

        // Packet 模式：格挡中先解除再重新发包，避免服务端把攻击判定成"使用物品"
        PacketUtil.send(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM,
                BlockPos.ORIGIN, EnumFacing.DOWN));
        aEg.thePlayer.stopUsingItem();
        PacketUtil.send(new C08PacketPlayerBlockPlacement(held));
        aEg.thePlayer.setItemInUse(held, held.getMaxItemUseDuration());
        this.blocking = true;
    };

    @Override
    public void onDisable() {
        if (this.blocking && aEg.thePlayer != null) {
            PacketUtil.send(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM,
                    BlockPos.ORIGIN, EnumFacing.DOWN));
            aEg.thePlayer.stopUsingItem();
        }
        this.blocking = false;
    }
}
