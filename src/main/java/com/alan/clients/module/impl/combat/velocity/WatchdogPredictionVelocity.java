package com.alan.clients.module.impl.combat.velocity;

import com.alan.clients.component.impl.player.BlinkComponent;
import com.alan.clients.component.impl.player.LastConnectionComponent;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.module.impl.combat.Velocity;
import com.alan.clients.module.impl.movement.Flight;
import com.alan.clients.module.impl.movement.LongJump;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MoveInputEvent;
import com.alan.clients.newevent.impl.motion.JumpEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.Mode;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import de.florianmichael.vialoadingbase.ViaLoadingBase;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.component.impl.combat.TargetComponent;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S14PacketEntity;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;
import net.minecraft.network.play.server.S3BPacketScoreboardObjective;
import net.minecraft.network.play.server.S3CPacketUpdateScore;
import net.minecraft.network.play.server.S3EPacketTeams;
import net.minecraft.network.play.server.a;
import net.minecraft.network.play.server.bq;
import net.minecraft.network.play.server.z;
import net.minecraft.network.status.server.S01PacketPong;

public class WatchdogPredictionVelocity extends Mode<Velocity> {
    public final NumberValue velocityToLetThrough = new NumberValue("Velocity to let through", this, 0.3, 0, 0.6, 0.01);
    private final BooleanValue preventGhosting = new BooleanValue("Prevent Ghosting", this, true);
    public static volatile boolean dj = false;
    public static boolean releasing;
    private int tR;
    // 收包线程（Netty）会 add，主线程 stream/clear：普通 ArrayList 并发会抛 CME 或丢包
    private final java.util.concurrent.ConcurrentLinkedQueue<Packet<?>> heldPackets = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private volatile float velocityYaw;
    private double velocityX;
    private double velocityZ;
    private volatile boolean shouldJump;
    private int jumpCount;
    @EventLink(value = 2)
    public final Listener<PacketReceiveEvent> onPacketReceive = var1x -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (!releasing && (!this.e(LongJump.class).isEnabled() || aEg.thePlayer.tR >= 29) && !this.e(Flight.class).isEnabled() && aEg.thePlayer.ticksExisted >= 50) {
                        Object axtroxx$patternSwitch0 = (var1x.getPacket());
            if (axtroxx$patternSwitch0 instanceof S12PacketEntityVelocity) {
                S12PacketEntityVelocity s12packetentityvelocity = (S12PacketEntityVelocity) axtroxx$patternSwitch0;
                if (s12packetentityvelocity.getEntityID() == aEg.thePlayer.getEntityId() && !var1x.isCancelled()) {
                        if (s12packetentityvelocity.getEntityID() == aEg.thePlayer.getEntityId() && s12packetentityvelocity.motionY > 0
                            || aEg.thePlayer.ae <= 14
                            || aEg.thePlayer.cqL <= 1) {
                            this.shouldJump = true;
                        }

                        if (!aEg.thePlayer.onGround && aEg.thePlayer.Zl > 4) {
                            dj = true;
                            double d0 = s12packetentityvelocity.getMotionX() / 8000.0;
                            double d1 = s12packetentityvelocity.getMotionZ() / 8000.0;
                            this.velocityYaw = (float)Math.toDegrees(Math.atan2(d1, d0));
                            if (this.velocityYaw < -180.0F) {
                                this.velocityYaw += 360.0F;
                            }

                            if (this.velocityYaw > 180.0F) {
                                this.velocityYaw -= 360.0F;
                            }

                            this.heldPackets.add(s12packetentityvelocity);
                            var1x.setCancelled();
                            this.velocityX = d0;
                            this.velocityZ = d1;
                        }
                    }
            }            else if (axtroxx$patternSwitch0 instanceof S32PacketConfirmTransaction) {
                S32PacketConfirmTransaction s32packetconfirmtransaction = (S32PacketConfirmTransaction) axtroxx$patternSwitch0;
                if (dj) {
                        var1x.setCancelled();
                        this.heldPackets.add(s32packetconfirmtransaction);
                    }
            }            else if (axtroxx$patternSwitch0 instanceof a) {
                a a = (a) axtroxx$patternSwitch0;
                if (dj) {
                        var1x.setCancelled();
                        this.heldPackets.add(a);
                    }
            }            else if (axtroxx$patternSwitch0 instanceof z) {
                z z = (z) axtroxx$patternSwitch0;
            }            else if (axtroxx$patternSwitch0 instanceof S14PacketEntity) {
                S14PacketEntity s14packetentity = (S14PacketEntity) axtroxx$patternSwitch0;
            }            else if (false) {
                if (var1x.getPacket() instanceof S3BPacketScoreboardObjective
                        || var1x.getPacket() instanceof S3CPacketUpdateScore
                        || var1x.getPacket() instanceof bq
                        || var1x.getPacket() instanceof S3EPacketTeams) {
                        return;
                    }
                Packet packet = var1x.getPacket();
                String s = packet.getClass().getName();
                if (dj && s.startsWith("net.minecraft.network.play.server.")) {
                        var1x.setCancelled();
                        this.heldPackets.add(packet);
                    }
            }
            
        }
    };
    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = var0 -> {
        if (BlinkComponent.enabled) {
            dj = true;
        }

        if (!TargetComponent.f(7.0).isEmpty()) {
            ;
        }
    };
    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdateMedium = var1x -> {
        if (dj) {
            ;
        }

        if (this.e(KillAura.class).lV.wo().getName().equals("Watchdog 1.8")
            && !ViaLoadingBase.getInstance().getTargetVersion().newerThanOrEqualTo(ProtocolVersion.v1_13)
            && LastConnectionComponent.ip != null
            && LastConnectionComponent.ip.contains("hypixel")
            && aEg.thePlayer.ticksExisted % 5 == 0) {
            ChatUtil.b("don't use this velocity with this autoblock instead use legit or any other mode");
        }

        if (dj || aEg.thePlayer.Zl == 1) {
            float f = aEg.thePlayer.pl % 360.0F;
            if (f < -180.0F) {
                f += 360.0F;
            }

            if (f > 180.0F) {
                f -= 360.0F;
            }

            float f1 = Math.abs(f - this.velocityYaw);
            float f2 = 15.0F;
            if (!aEg.thePlayer.onGround && (!(Math.random() > 0.98) || !this.preventGhosting.wo())) {
                if (f1 <= f2 || f1 >= 360.0F - f2) {
                    releasing = true;
                    dj = false;
                    this.heldPackets.stream().filter(var0 -> !(var0 instanceof S01PacketPong)).forEach(PacketUtil::receive);
                    this.heldPackets.clear();
                    releasing = false;
                    this.tR = 0;
                } else if (aEg.thePlayer.tR > 13) {
                    releasing = true;
                    dj = false;
                    this.heldPackets.stream().filter(var0 -> !(var0 instanceof S01PacketPong)).forEach(PacketUtil::receive);
                    this.heldPackets.clear();
                    releasing = false;
                }
            } else {
                if (aEg.thePlayer.tR > 3 && aEg.gameSettings.keyBindJump.isKeyDown() && this.preventGhosting.wo()) {
                    double d0;
                    int i = (d0 = Math.hypot(aEg.thePlayer.crI, aEg.thePlayer.crK) - this.velocityToLetThrough.wo().doubleValue()) == 0.0 ? 0 : (d0 < 0.0 ? -1 : 1);
                }

                releasing = true;
                dj = false;
                this.heldPackets.stream().filter(var0 -> !(var0 instanceof S01PacketPong)).forEach(PacketUtil::receive);
                this.heldPackets.clear();
                releasing = false;
            }
        }
    };
    @EventLink
    public final Listener<JumpEvent> onJump = var1x -> this.jumpCount++;
    @EventLink
    public final Listener<MoveInputEvent> onMoveInput = var1x -> {
        if (this.shouldJump) {
            if (!ViaLoadingBase.getInstance().getTargetVersion().newerThan(ProtocolVersion.v1_12_1) || !aEg.thePlayer.isJumping) {
                var1x.setJump(true);
            }

            this.shouldJump = false;
        }

        if (dj || releasing) {
            this.shouldJump = false;
        }

        if (!dj) {
            ;
        }
    };

    public WatchdogPredictionVelocity(String var1, Velocity velocity) {
        super(var1, velocity);
    }

    @Override
    public void onDisable() {
        // 模块会 setCancelled 扣留 S12/S32 等包；关闭必须补发，否则服务端永久少收（位置/交易不同步）
        while (!this.heldPackets.isEmpty()) {
            PacketUtil.receive(this.heldPackets.poll());
        }
        // dj/releasing 是静态标志，被 LegitReach/LagBreak 读取；关闭后必须复位，
        // 否则其它模块会永久认为"速度包还在被扣"，BackTrack/LagBreak 不再生效
        dj = false;
        releasing = false;
    }
}
