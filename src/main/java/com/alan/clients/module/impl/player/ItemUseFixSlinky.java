package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.RightClickEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;

/**
 * ItemUseFix，移植自 Slinky（src/logic/utility/item_use_fix.cpp）。
 * 原版在挖方块时不会处理右键使用（isHittingBlock 短路）。
 * 这里在右键被处理前清掉该标记，处理完后的下一 tick 还原，让你能边挖边吃东西/格挡。
 */
@ModuleInfo(aliases = {"ItemUseFix - Slinky"}, description = "挖方块时也能使用物品（移植自 Slinky）", category = Category.PLAYER)
public final class ItemUseFixSlinky extends Module {

    private boolean cleared;
    private boolean wasHitting;

    @EventLink
    public final Listener<RightClickEvent> onRightClick = event -> {
        if (event.isCancelled() || aEg.playerController == null || aEg.thePlayer == null) {
            return;
        }
        if (aEg.playerController.isHittingBlock) {
            this.wasHitting = true;
            aEg.playerController.isHittingBlock = false;
            this.cleared = true;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.cleared) {
            return;
        }
        this.cleared = false;
        // 原版 rightClickMouse 只在 isHittingBlock 为 true 时整个跳过右键处理；
        // 它自己不会改这个字段，所以处理完直接还原为清除前的值即可。
        if (aEg.playerController != null) {
            aEg.playerController.isHittingBlock = this.wasHitting;
        }
    };

    @Override
    public void onDisable() {
        if (this.cleared && aEg.playerController != null) {
            aEg.playerController.isHittingBlock = this.wasHitting;
        }
        this.cleared = false;
    }
}