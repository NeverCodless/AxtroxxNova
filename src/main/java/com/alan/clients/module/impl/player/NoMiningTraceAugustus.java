package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.MouseOverEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * NoMiningTrace，移植自 Augustus：
 * 正在挖方块时，让准星射线忽略挡在前面的实体，从而“隔着实体会一直挖到方块”（队友/怪站在方块前不再打断挖掘）。
 * 实现：挂在 getMouseOver 派发的 MouseOverEvent 上——该事件若在监听里设置了命中结果，会直接覆盖 objectMouseOver 并跳过原版实体检测。
 * 仅在 playerController.isHittingBlock() 为真（已经在挖方块）时介入；平时攻击实体不受影响。
 * 参考还有“按武器过滤/右键也生效”等开关，这里保留核心开关 `Only Pickaxes`（仅镐子生效）。
 */
@ModuleInfo(aliases = {"NoMiningTrace - Augustus"}, description = "挖方块时准星忽略实体（移植自 Augustus）", category = Category.PLAYER)
public final class NoMiningTraceAugustus extends Module {

    private final BooleanValue onlyPickaxes = new BooleanValue("Only Pickaxes When Left-Clicking", this, false);

    @EventLink
    public final Listener<MouseOverEvent> onMouseOver = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 只在你已经在挖方块时介入；否则普通攻击/交互保持原版实体检测
        if (!aEg.playerController.getIsHittingBlock()) {
            return;
        }
        if (this.onlyPickaxes.wo()) {
            ItemStack held = aEg.thePlayer.getHeldItem();
            // 本 deobf 无 ItemPickaxe 类，用 unlocalized 名判定镐子
            if (held == null || !held.getItem().getUnlocalizedName().toLowerCase().contains("pickaxe")) {
                return;
            }
        }
        Vec3 eyes = aEg.thePlayer.getPositionEyes(1.0F);
        Vec3 look = aEg.thePlayer.getLook(1.0F);
        double range = event.dA();
        Vec3 end = eyes.addVector(look.xCoord * range, look.yCoord * range, look.zCoord * range);
        MovingObjectPosition hit = aEg.theWorld.rayTraceBlocks(eyes, end, false, true, false);
        if (hit != null) {
            // 设置命中会覆盖 objectMouseOver 并短路原版实体射线
            event.a(hit);
        }
    };
}
