package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.item.ItemBow;
import net.minecraft.network.play.client.C03PacketPlayer;
import org.lwjgl.input.Mouse;

/**
 * FastBow，移植自 Hydrogen：
 * 按住右键用弓时，一次性补发多个 C04 位置包把拉弓时间“走完”，然后直接松手。
 * 这属于会明显触发反作弊的玩法，默认包数压到 20，和原版一致。
 */
@ModuleInfo(aliases = {"FastBow - Hydrogen"}, description = "瞬间拉满弓（移植自 Hydrogen）", category = Category.COMBAT)
public final class FastBowHydrogen extends Module {

    private final NumberValue packets = new NumberValue("Packets", this, 20.0, 1.0, 40.0, 1.0);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.playerController == null) {
            return;
        }
        // GUI 里按右键不触发，避免整理背包时误发
        if (aEg.currentScreen != null || !Mouse.isButtonDown(1)) {
            return;
        }
        if (aEg.thePlayer.getHeldItem() == null
                || !(aEg.thePlayer.getHeldItem().getItem() instanceof ItemBow)
                || !aEg.thePlayer.onGround) {
            return;
        }
        int count = this.packets.wo().intValue();
        for (int i = 0; i < count; i++) {
            PacketUtil.send(new C03PacketPlayer.C04PacketPlayerPosition(
                    aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ, aEg.thePlayer.onGround));
        }
        aEg.playerController.onStoppedUsingItem(aEg.thePlayer);
    };
}
