package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.network.play.client.C03PacketPlayer;

/**
 * NoFall，移植自 RavenB4：
 * Spoof/NoGround 改 C03 的 onGround；Precision 落地前对齐整格；Extra 发一次 C03 并短暂降速；
 * Position 发下沉 20 格再回位的三包。源的 Single/NoGroundB 与 Cages opened 豁免未复刻。
 */
@ModuleInfo(aliases = {"NoFall - RavenB4"}, description = "多种摔落保护（移植自 RavenB4）", category = Category.COMBAT)
public final class NoFallRavenB4 extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Spoof")).add(new SubMode("NoGround")).add(new SubMode("Extra"))
            .add(new SubMode("Precision")).add(new SubMode("Position")).setDefault("Spoof");
    private final NumberValue minimumFallDistance = new NumberValue("Minimum Fall Distance", this, 3.0, 0.0, 10.0, 0.5);
    private final BooleanValue disableAdventure = new BooleanValue("Disable adventure", this, true);

    private boolean timerSlowed;
    private int extraTicks;
    private boolean positionSent;

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!(event.dq() instanceof C03PacketPlayer) || !this.active() || !this.falling()) {
            return;
        }
        switch (this.mode.wo().getName()) {
            case "NoGround": ((C03PacketPlayer) (event.dq())).setOnGround(false); break;
            case "Precision": {
                double floor = Math.floor(aEg.thePlayer.posY);
                double frac = Math.abs(aEg.thePlayer.posY - floor);
                if (frac <= 0.07 || frac >= 0.93) {
                    ((C03PacketPlayer) (event.dq())).setY(floor);
                    ((C03PacketPlayer) (event.dq())).setOnGround(true);
                }
            
                break;
            }
            case "Extra": case "Position": {
            
                break;
            }
            default: ((C03PacketPlayer) (event.dq())).setOnGround(true); break;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        String current = this.mode.wo().getName();
        // 切模式/进创造后不能把 0.75 的 timer 永久留在客户端
        if (this.timerSlowed && (!"Extra".equals(current) || !this.active())) {
            aEg.timer.dzD = 1.0F;
            this.timerSlowed = false;
            this.extraTicks = 0;
        }
        if ("Extra".equals(current)) {
            if (this.active() && this.falling() && !this.timerSlowed) {
                PacketUtil.sendNoEvent(new C03PacketPlayer(true));
                aEg.thePlayer.fallDistance = 0.0F;
                aEg.timer.dzD = 0.75F;
                this.timerSlowed = true;
                this.extraTicks = 5;
            } else if (this.timerSlowed && --this.extraTicks <= 0) {
                aEg.timer.dzD = 1.0F;
                this.timerSlowed = false;
            }
        } else if ("Position".equals(current)) {
            if (!this.positionSent && this.active() && this.falling()) {
                PacketUtil.sendNoEvent(new C03PacketPlayer(false));
                PacketUtil.sendNoEvent(new C03PacketPlayer.C04PacketPlayerPosition(
                        aEg.thePlayer.posX, aEg.thePlayer.posY - 20.0, aEg.thePlayer.posZ, true));
                PacketUtil.sendNoEvent(new C03PacketPlayer.C04PacketPlayerPosition(
                        aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ, aEg.thePlayer.onGround));
                this.positionSent = true;
            } else if (aEg.thePlayer.onGround) {
                this.positionSent = false;
            }
        }
    };

    private boolean active() {
        return !aEg.thePlayer.capabilities.allowFlying && !aEg.thePlayer.capabilities.isCreativeMode
                && (!this.disableAdventure.wo() || aEg.thePlayer.capabilities.allowEdit);
    }

    private boolean falling() {
        return aEg.thePlayer.fallDistance >= this.minimumFallDistance.wo().floatValue();
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        if (this.timerSlowed) {
            aEg.timer.dzD = 1.0F;
        }
        this.timerSlowed = false;
        this.extraTicks = 0;
        this.positionSent = false;
    };

    @Override
    public void onDisable() {
        if (this.timerSlowed && aEg.thePlayer != null) {
            aEg.timer.dzD = 1.0F;
        }
        this.timerSlowed = false;
        this.extraTicks = 0;
        this.positionSent = false;
    }
}