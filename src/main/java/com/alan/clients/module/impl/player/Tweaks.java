package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.settings.GameSettings;

/**
 * Tweaks，移植自 NightX 的 Sneak-Speed：
 * 按住潜行键时按周期松开/按下，减少潜行减速带来的移动损失。
 * 只在玩家真实按住潜行键时接管，模块本身不会强制玩家潜行。
 */
@ModuleInfo(aliases = {"Tweaks"}, description = "潜行脉冲减少减速（移植自 NightX）", category = Category.PLAYER)
public final class Tweaks extends Module {

    private final NumberValue sneakSpeed = new NumberValue("Sneak Speed", this, 0.0, 0.0, 20.0, 1.0);

    private int tick;
    private boolean forced;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        // 物理键没按住就不接管，否则会造成无输入自动潜行
        if (!GameSettings.isKeyDown(aEg.gameSettings.keyBindSneak)) {
            this.reset();
            return;
        }
        int delay = this.sneakSpeed.wo().intValue();
        int hold = 1 + delay;
        int total = 2 + delay;
        boolean press = this.tick % total < hold;
        aEg.gameSettings.keyBindSneak.setPressed(press);
        this.forced = true;
        this.tick++;
    };

    private void reset() {
        if (this.forced) {
            // 之前是我们按下的，恢复成物理键的真实状态（物理键仍按住时不能强置 false）
            if (aEg.gameSettings != null && aEg.gameSettings.keyBindSneak != null) {
                aEg.gameSettings.keyBindSneak.setPressed(GameSettings.isKeyDown(aEg.gameSettings.keyBindSneak));
            }
            this.forced = false;
        }
        this.tick = 0;
    }

    @Override
    public void onEnable() {
        this.tick = 0;
        this.forced = false;
    }

    @Override
    public void onDisable() {
        if (aEg.thePlayer != null) {
            this.reset();
        }
    }
}
