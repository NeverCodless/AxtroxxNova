package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.network.play.client.C02PacketUseEntity;

/**
 * NoEntityInteract，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 取消对指定类别实体的右键交互包（村民/物品展示框/盔甲架/其他），
 * 只拦 INTERACT 与 INTERACT_AT，不影响攻击。
 * 注意：这是发包层取消——客户端本地仍会有一次右键动画，但服务端不会响应。
 */
@ModuleInfo(aliases = {"NoEntityInteract - FDPClient"}, description = "屏蔽对指定实体的右键（移植自 FDPClient）", category = Category.PLAYER)
public final class NoEntityInteractFDPClient extends Module {

    private final BooleanValue villagers = new BooleanValue("Villagers", this, true);
    private final BooleanValue itemFrames = new BooleanValue("Item Frames", this, true);
    private final BooleanValue armorStands = new BooleanValue("Armor Stands", this, true);
    private final BooleanValue others = new BooleanValue("Others", this, false);
    private final BooleanValue onlySneaking = new BooleanValue("Only When Sneaking", this, false);

    @EventLink
    public final Listener<PacketSendEvent> onSend = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!(event.dq() instanceof C02PacketUseEntity)
                || (((C02PacketUseEntity) (event.dq())).getAction() != C02PacketUseEntity.Action.INTERACT
                && ((C02PacketUseEntity) (event.dq())).getAction() != C02PacketUseEntity.Action.INTERACT_AT)) {
            return;
        }
        if (this.onlySneaking.wo() && !aEg.thePlayer.isSneaking()) {
            return;
        }
        Entity entity = ((C02PacketUseEntity) (event.dq())).getEntityFromWorld(aEg.theWorld);
        if (entity == null) {
            return;
        }
        if (this.shouldCancel(entity)) {
            event.setCancelled(true);
        }
    };

    private boolean shouldCancel(Entity entity) {
        if (entity instanceof EntityVillager) {
            return this.villagers.wo();
        }
        if (entity instanceof EntityItemFrame) {
            return this.itemFrames.wo();
        }
        if (entity instanceof EntityArmorStand) {
            return this.armorStands.wo();
        }
        return this.others.wo();
    }
}