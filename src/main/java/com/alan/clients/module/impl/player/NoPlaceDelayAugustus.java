package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.item.ItemBlock;

/**
 * NoPlaceDelay，移植自 Augustus：
 * 右键放置方块时跳过 4 tick 客户端冷却，按一次立刻可以下一次。
 */
@ModuleInfo(aliases = {"NoPlaceDelay - Augustus"}, description = "无放置冷却（移植自 Augustus）", category = Category.PLAYER)
public final class NoPlaceDelayAugustus extends Module {

    private final BooleanValue onlyBlocks = new BooleanValue("Only Blocks", this, true);

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (this.onlyBlocks.wo() && (aEg.thePlayer == null
                || aEg.thePlayer.getCurrentEquippedItem() == null
                || !(aEg.thePlayer.getCurrentEquippedItem().getItem() instanceof ItemBlock))) {
            return;
        }
        aEg.rightClickDelayTimer = 0;
    };
}
