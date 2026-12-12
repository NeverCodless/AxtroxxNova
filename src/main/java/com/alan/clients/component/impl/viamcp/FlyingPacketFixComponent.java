package com.alan.clients.component.impl.viamcp;

import com.alan.clients.component.Component;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.module.impl.movement.LongJump;
import com.alan.clients.module.impl.movement.TerrainSpeed;
import com.alan.clients.module.impl.player.Breaker;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import de.florianmichael.vialoadingbase.ViaLoadingBase;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C07PacketPlayerDigging.Action;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C0EPacketClickWindow;
import net.minecraft.network.play.client.C16PacketClientStatus.EnumState;
import net.minecraft.network.play.client.C16PacketClientStatus;

public final class FlyingPacketFixComponent extends Component {
    public static volatile double il = 0.0;
    private boolean im;
    @EventLink(value = 0)
    public final Listener<PacketSendEvent> onPacketSend = var1 -> {
        // 发送事件在 Netty 线程，断线瞬间 thePlayer 可能为 null
        if (aEg.thePlayer == null) {
            return;
        }
        TerrainSpeed terrainspeed = this.e(TerrainSpeed.class);
        if (aEg.thePlayer.ticksExisted < 2) {
            il = 0.0;
        }

        if ((
                ViaLoadingBase.getInstance().getTargetVersion().newerThan(ProtocolVersion.v1_8)
                    || terrainspeed != null && "Bloxd".equals(terrainspeed.mode.wo().getName())
                        && terrainspeed.isEnabled() && !this.e(LongJump.class).isEnabled()
            )
            && var1.dq() instanceof C03PacketPlayer) {
            if ("Bloxd".equals(terrainspeed.mode.wo().getName())
                && terrainspeed.isEnabled()
                && !this.e(LongJump.class).isEnabled()
                && !((C03PacketPlayer) (var1.dq())).isMoving()
                && aEg.thePlayer.Zl > 2) {
                il++;
                var1.setCancelled();
            }

            il = il - (aEg.timer.dzD - 1.6);
            if (!((C03PacketPlayer) (var1.dq())).isMoving() && !((C03PacketPlayer) (var1.dq())).isRotating() && ((C03PacketPlayer) (var1.dq())).aO == this.im) {
                var1.setCancelled();
            }

            this.im = ((C03PacketPlayer) (var1.dq())).aO;
        }

        if (ViaLoadingBase.getInstance().getTargetVersion().newerThan(ProtocolVersion.v1_8)) {
            Packet packet = var1.dq();
            if (packet instanceof C07PacketPlayerDigging
                && ((C07PacketPlayerDigging) (packet)).getStatus() != Action.ABORT_DESTROY_BLOCK
                && ((C07PacketPlayerDigging) (packet)).getStatus() != Action.START_DESTROY_BLOCK
                && ((C07PacketPlayerDigging) (packet)).getStatus() != Action.STOP_DESTROY_BLOCK
                && ((C07PacketPlayerDigging) (packet)).getStatus() != Action.RELEASE_USE_ITEM) {
            }

            if (Breaker.targetBlock != null) {
                this.e(Breaker.class).attackWhileBreaking.wo();
            }

            if (!(packet instanceof C0EPacketClickWindow)
                && (!(packet instanceof C16PacketClientStatus) || ((C16PacketClientStatus)packet).getStatus() != EnumState.OPEN_INVENTORY_ACHIEVEMENT)) {
                boolean flag = packet instanceof net.minecraft.network.play.client.q;
            }

            if (packet instanceof C02PacketUseEntity
                && ((C02PacketUseEntity) (packet)).getAction() == net.minecraft.network.play.client.C02PacketUseEntity.Action.ATTACK
                && (!(il < 10.0) || this.e(KillAura.class).isEnabled())
                && il < 1.0) {
                this.e(KillAura.class).isEnabled();
            }
        }
    };
    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = var1 -> {
        if (!this.e(KillAura.class).isEnabled()) {
            double d0;
            int i = (d0 = il - 10.0) == 0.0 ? 0 : (d0 < 0.0 ? -1 : 1);
        } else if (il < 1.0) {
        }
    };

    public FlyingPacketFixComponent() {
    }
}
