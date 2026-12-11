package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.ServerJoinEvent;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.util.MainThreadUtil;

/** 忽略服务端的简化调试标记，只改本地玩家状态与 GameSettings，不发包。 */
@ModuleInfo(aliases = {"FullDebugInfo"}, description = "强制显示完整 F3 调试信息（OpenAugustus 参考）", category = Category.RENDER)
public final class FullDebugInfo extends Module {
    private boolean restorePlayerDebug;
    private boolean restoreLocalDebug;
    private boolean hasRestoreValue;
    private boolean applied;

    @EventLink
    public final Listener<ServerJoinEvent> onServerJoin = event -> {
        this.hasRestoreValue = false;
        this.applied = false;
    };

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings == null) {
            return;
        }
        if (aEg.thePlayer.hasReducedDebug() || aEg.gameSettings.reducedDebugInfo) {
            if (!this.applied) {
                this.restorePlayerDebug = aEg.thePlayer.hasReducedDebug();
                this.restoreLocalDebug = aEg.gameSettings.reducedDebugInfo;
                this.hasRestoreValue = true;
            }
            // F3 同时检查这两个标记，只改 GameSettings 仍会被服务端简化。
            aEg.thePlayer.setReducedDebug(false);
            aEg.gameSettings.reducedDebugInfo = false;
            this.applied = true;
        }
    };

    @Override
    public void onEnable() {
        if (aEg.thePlayer != null && aEg.gameSettings != null) {
            this.restorePlayerDebug = aEg.thePlayer.hasReducedDebug();
            this.restoreLocalDebug = aEg.gameSettings.reducedDebugInfo;
            this.hasRestoreValue = true;
            this.applied = false;
        }
    }

    @Override
    public void onDisable() {
        MainThreadUtil.run(() -> {
            if (!this.isEnabled() && aEg.thePlayer != null && aEg.gameSettings != null && this.hasRestoreValue) {
                aEg.thePlayer.setReducedDebug(this.restorePlayerDebug);
                aEg.gameSettings.reducedDebugInfo = this.restoreLocalDebug;
            }
            this.applied = false;
        });
    }
}
