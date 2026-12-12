package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;

/**
 * Clip，移植自 Augustus：
 * 用 Intave 系瞬移卡。Intave2 取消确认交易包，IntaveInstant 再叠加取消位置回拉包并拉满时间倍率。
 * Intave1 模式依赖 Nova 里不存在的 setResponseYOffset，故不提供。
 */
@ModuleInfo(aliases = {"Clip - Augustus"}, description = "Intave 瞬移卡（移植自 Augustus）", category = Category.MOVEMENT)
public final class ClipAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Intave2"))
            .add(new SubMode("IntaveInstant"))
            .setDefault("Intave2");
    private final BooleanValue autoDisable = new BooleanValue("AutoDisable", this, true);
    private final NumberValue time = new NumberValue("Time (ms)", this, 50.0, 0.0, 1000.0, 50.0);

    private long enabledAt;
    /** 记录启用时是否改过全局 timer：中途切模式后 onDisable 条件会不成立，必须靠这个还原。 */
    private boolean timerBoosted;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        String current = this.mode.wo().getName();
        if (event.getPacket() instanceof S08PacketPlayerPosLook && "IntaveInstant".equals(current)) {
            event.setCancelled(true);
        }
        if (event.getPacket() instanceof S32PacketConfirmTransaction
                && ("Intave2".equals(current) || "IntaveInstant".equals(current))) {
            event.setCancelled(true);
        }
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (!this.autoDisable.wo() || System.currentTimeMillis() - this.enabledAt < this.time.wo().longValue()) {
            return;
        }
        this.toggle();
    };

    @Override
    public void onEnable() {
        this.enabledAt = System.currentTimeMillis();
        this.timerBoosted = false;
        if ("IntaveInstant".equals(this.mode.wo().getName()) && aEg.timer != null) {
            aEg.timer.dzD = 100.0F;
            this.timerBoosted = true;
        }
    }

    @Override
    public void onDisable() {
        if (this.timerBoosted && aEg.timer != null) {
            aEg.timer.dzD = 1.0F;
        }
        this.timerBoosted = false;
    }
}
