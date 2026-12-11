package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.math.MathUtil;
import com.alan.clients.value.impl.BoundsNumberValue;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.network.play.server.S07PacketRespawn;

/**
 * Save Move Keys，移植自 Augustus（对齐参考实现）：
 * 打开 GUI（背包/暂停等）时快照前/后/左/右/跳跃五个键的按下状态与 pressTime，
 * 关闭 GUI 后等 `Load Key Delay`（区间随机，tick）再恢复，
 * 避免某些服务端/版本在 GUI 关闭后把仍按住的移动键丢成未按下导致“卡住不走”。
 * 只在物理键仍按住时恢复，防止键已松开却被重新粘死；换世界（S07）时清空快照。
 */
@ModuleInfo(aliases = {"Save Move Keys - Augustus"}, description = "关闭GUI后恢复移动按键（移植自 Augustus）", category = Category.MOVEMENT)
public final class SaveMoveKeysAugustus extends Module {

    private final BoundsNumberValue loadKeyDelay = new BoundsNumberValue("Load Key Delay", this, 1.0, 3.0, 0.0, 5.0, 1.0);

    private final boolean[] savedPressed = new boolean[5];
    private final int[] savedPressTime = new int[5];
    private boolean lastOpen;
    private boolean restoring;
    private int ticks;
    private int restoreAt;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings == null) {
            this.reset();
            return;
        }
        boolean open = aEg.currentScreen != null;
        if (open) {
            // 参考实现在 GUI 打开期间保存键状态
            this.snapshot();
        } else {
            if (this.lastOpen && !this.restoring) {
                this.restoring = true;
                this.ticks = 0;
                // wv() 已是区间随机值，不能当下界再传给 MathUtil.l；用 wo()(下界) 与 wA()(上界) 取均匀随机
                this.restoreAt = (int) MathUtil.l(this.loadKeyDelay.wo().intValue(), this.loadKeyDelay.wA().intValue());
            }
            if (this.restoring) {
                if (++this.ticks >= this.restoreAt) {
                    this.restore();
                    this.restoring = false;
                }
            }
        }
        this.lastOpen = open;
    };

    @EventLink
    public final Listener<PacketReceiveEvent> onReceive = event -> {
        if (event.getPacket() instanceof S07PacketRespawn) {
            this.reset();
        }
    };

    private KeyBinding[] binds() {
        return new KeyBinding[]{
            aEg.gameSettings.keyBindForward,
            aEg.gameSettings.keyBindLeft,
            aEg.gameSettings.keyBindBack,
            aEg.gameSettings.keyBindRight,
            aEg.gameSettings.keyBindJump
        };
    }

    private void snapshot() {
        KeyBinding[] bindings = this.binds();
        for (int i = 0; i < bindings.length; i++) {
            this.savedPressed[i] = bindings[i].isPressed();
            this.savedPressTime[i] = bindings[i].pressTime;
        }
    }

    private void restore() {
        KeyBinding[] bindings = this.binds();
        for (int i = 0; i < bindings.length; i++) {
            // 物理键仍按住才恢复，避免松开后又被粘死
            if (GameSettings.isKeyDown(bindings[i])) {
                bindings[i].setPressed(this.savedPressed[i]);
                bindings[i].pressTime = this.savedPressTime[i];
            }
        }
    }

    private void reset() {
        this.restoring = false;
        this.ticks = 0;
        this.lastOpen = false;
        this.restoreAt = 0;
    }

    @Override
    public void onDisable() {
        this.reset();
    }
}
