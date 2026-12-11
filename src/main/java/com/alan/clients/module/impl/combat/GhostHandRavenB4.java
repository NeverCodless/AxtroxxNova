package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.RayCastUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.input.Mouse;

/**
 * GhostHand，移植自 RavenB4：
 * 准星指向实体时按选项改为指向其身后的方块，便于隔实体放置/挖掘。
 * 支持 AllowMining/Placing、禁用武器、仅工具、仅潜行、忽略 Bot。
 */
@ModuleInfo(aliases = {"GhostHand - RavenB4"}, description = "隔实体选中方块（移植自 RavenB4）", category = Category.COMBAT)
public final class GhostHandRavenB4 extends Module {

    private final BooleanValue allowMining = new BooleanValue("Allow mining", this, false);
    private final BooleanValue allowPlacing = new BooleanValue("Allow placing", this, false);
    private final BooleanValue disableWithWeapon = new BooleanValue("Disable with weapon", this, true);
    private final BooleanValue disableOnBots = new BooleanValue("Disable on bots", this, true);
    private final BooleanValue onlyTools = new BooleanValue("Only while holding tools", this, false);
    private final BooleanValue onlySneaking = new BooleanValue("Only while sneaking", this, false);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || aEg.objectMouseOver == null
                || aEg.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY) {
            return;
        }
        if (!this.allowMining.wo() && Mouse.isButtonDown(0)
                || !this.allowPlacing.wo() && Mouse.isButtonDown(1)
                || this.disableWithWeapon.wo() && this.holdingWeapon()
                || this.onlyTools.wo() && !this.holdingTool()
                || this.onlySneaking.wo() && !aEg.thePlayer.isSneaking()
                || this.disableOnBots.wo() && Client.a.getBotManager().a(aEg.objectMouseOver.entityHit)) {
            return;
        }
        MovingObjectPosition hit = RayCastUtil.c(new Vector2f(aEg.thePlayer.pl, aEg.thePlayer.rotationPitch),
                aEg.playerController.getBlockReachDistance());
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            aEg.objectMouseOver = hit;
        }
    };

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    private boolean holdingTool() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && held.getItem() instanceof ItemTool;
    }
}