package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;

/**
 * AutoBow，移植自 Hydrogen：
 * 弓拉满后自动松手，并补发 RELEASE_USE_ITEM，避免客户端停了服务端还在拉弓。
 * Hydrogen 用 >20 tick 判断，这里保持同样的满蓄力阈值。
 */
@ModuleInfo(aliases = {"AutoBow - Hydrogen"}, description = "弓满蓄力自动释放（移植自 Hydrogen）", category = Category.COMBAT)
public final class AutoBowHydrogen extends Module {

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || held.getItem() != Items.bow) {
            return;
        }
        if (!aEg.thePlayer.isUsingItem() || aEg.thePlayer.getItemInUseDuration() < 20) {
            return;
        }
        // 先停本地使用状态，再通知服务端，顺序与原版松手一致
        aEg.thePlayer.stopUsingItem();
        PacketUtil.send(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM,
                BlockPos.ORIGIN, EnumFacing.DOWN));
    };
}
