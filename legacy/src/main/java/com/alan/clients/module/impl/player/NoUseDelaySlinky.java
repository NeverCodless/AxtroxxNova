package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * NoUseDelay，移植自 Slinky（src/logic/utility/no_use_delay.cpp）。
 * 按住右键时，原版物品一用完就又立刻开始用下一个。这里记录本次使用的总 tick 数，
 * 倒计时归零那一 tick 松开使用键，让你能马上做别的事。Allow Desync 时客户端一显示用完就松开。
 */
@ModuleInfo(aliases = {"NoUseDelay - Slinky"}, description = "物品用完后立刻停止使用（移植自 Slinky）", category = Category.PLAYER)
public final class NoUseDelaySlinky extends Module {

    private final BooleanValue allowDesync = new BooleanValue("allow_desync", this, false);

    private int remainingTicks;
    private int lastSlot = -1;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null) {
            this.remainingTicks = 0;
            return;
        }
        KeyBinding useKey = aEg.gameSettings.cgI;
        int slot = aEg.thePlayer.inventory.currentItem;
        // 换槽等于换了一次使用：重置并归还按键，避免上一件物品的倒计时串到新物品
        if (slot != this.lastSlot) {
            this.remainingTicks = 0;
            this.lastSlot = slot;
            KeyBinding.setKeyBindState(useKey.getKeyCode(), isPhysicallyDown(useKey.getKeyCode()));
        }
        // 读 pressed 状态：本模块自己 setKeyBindState(false) 会立刻反映在这里，
        // 用物理鼠标状态判断的话松手那 tick 会读不到
        if (!useKey.isKeyDown()) {
            return;
        }
        int useTicksLeft = aEg.thePlayer.itemInUseCount;
        if (useTicksLeft <= 0) {
            // 这次使用已经被打断（换手/受击/被服务端取消）：清掉倒计时，下一次重新计
            this.remainingTicks = 0;
            return;
        }
        if (this.remainingTicks <= 0) {
            // 新的一次使用：以总 tick 数为倒计时
            this.remainingTicks = useTicksLeft;
            return;
        }
        this.remainingTicks--;
        if (this.remainingTicks != 0 && !(useTicksLeft == 0 && this.allowDesync.wo())) {
            return;
        }
        KeyBinding.setKeyBindState(useKey.getKeyCode(), false);
    };

    // 键码 < 0 是鼠标键；右键使用键默认就是 -99
    private static boolean isPhysicallyDown(int keyCode) {
        if (keyCode < 0) {
            return Mouse.isButtonDown(keyCode + 100);
        }
        return Keyboard.isKeyDown(keyCode);
    }

    @Override
    public void onDisable() {
        this.remainingTicks = 0;
        this.lastSlot = -1;
        if (aEg.gameSettings != null) {
            KeyBinding useKey = aEg.gameSettings.cgI;
            KeyBinding.setKeyBindState(useKey.getKeyCode(), isPhysicallyDown(useKey.getKeyCode()));
        }
    }
}