package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;

/**
 * AutoType，移植自 Hydrogen：
 * 打开时把预设文本当聊天发出去（命令也行）；开启 Health 后改为低血量才发，
 * 并且只在“从高血量掉到阈值以下”时发一次，避免原版每 tick 刷屏。
 */
@ModuleInfo(aliases = {"AutoType - Hydrogen"}, description = "自动发送预设文本/命令（移植自 Hydrogen）", category = Category.PLAYER)
public final class AutoTypeHydrogen extends Module {

    private final StringValue text = new StringValue("Text", this, "/spawn");
    private final BooleanValue healthTrigger = new BooleanValue("Health Trigger", this, false);
    private final NumberValue healthValue = new NumberValue("Health Value", this, 4.0, 1.0, 20.0, 0.5);

    private boolean pending;
    private boolean alerted;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!this.healthTrigger.wo()) {
            // 普通模式：只在开启后的第一个 tick 发一次，然后自动关闭
            if (this.pending) {
                this.pending = false;
                aEg.thePlayer.sendChatMessage(this.text.wo());
                this.setEnabled(false);
            }
            return;
        }
        float health = aEg.thePlayer.getHealth();
        float threshold = this.healthValue.wo().floatValue();
        if (health < threshold && !this.alerted) {
            this.alerted = true;
            aEg.thePlayer.sendChatMessage(this.text.wo());
        } else if (health >= threshold) {
            // 回到安全血量后重置，下一轮低血再触发
            this.alerted = false;
        }
    };

    @Override
    public void onEnable() {
        this.pending = true;
        this.alerted = false;
    }

    @Override
    public void onDisable() {
        this.pending = false;
    }
}
