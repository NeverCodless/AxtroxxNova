package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.MoveEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.material.Material;

/**
 * NoWeb：玩家 MoveEvent 在 super.moveEntity 前触发，可只绕过水平蛛网减速。
 * 垂直位移仍按原版乘 0.05 并清零动量；中间强度按比例补偿水平位移。
 */
@ModuleInfo(aliases = {"NoWeb"}, description = "取消蛛网水平减速（OpenAugustus 参考）", category = Category.MOVEMENT)
public final class NoWeb extends Module {
    private final NumberValue strength = new NumberValue("Strength", this, 100.0, 0.0, 100.0, 1.0);

    @EventLink
    public final Listener<MoveEvent> onMove = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || !aEg.thePlayer.isInsideOfMaterial(Material.web)) {
            return;
        }
        float amount = this.strength.wo().floatValue() / 100.0F;
        if (amount <= 0.0F) {
            return;
        }
        float horizontalFactor = 0.25F + 0.75F * amount;
        event.setPosX(event.getPosX() * horizontalFactor);
        event.setPosZ(event.getPosZ() * horizontalFactor);
        event.setPosY(event.getPosY() * 0.05F);
        aEg.thePlayer.motionX *= horizontalFactor;
        aEg.thePlayer.motionY = 0.0;
        aEg.thePlayer.motionZ *= horizontalFactor;
        aEg.thePlayer.isInWeb = false;
    };
}
