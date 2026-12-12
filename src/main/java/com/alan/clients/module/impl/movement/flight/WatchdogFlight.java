package com.alan.clients.module.impl.movement.flight;

import com.alan.clients.Client;
import com.alan.clients.component.impl.player.BlinkComponent;
import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.module.impl.movement.Flight;
import com.alan.clients.module.impl.movement.LongJump;
import com.alan.clients.module.impl.player.AntiFireBall;
import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.motion.PostStrafeEvent;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.motion.StrafeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.Mode;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.component.impl.player.PacketlessDamageComponent;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.init.Items;
import net.minecraft.item.ItemFireball;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;
import net.minecraft.potion.Potion;
import net.minecraft.util.MathHelper;
import rip.vantage.commons.util.time.StopWatch;

public class WatchdogFlight extends Mode<Flight> {
    private int previousSlot = -1;
    private volatile int boostTicks = -1;
    private volatile boolean velocityReceived;
    public static volatile boolean active;
    private boolean placedFireball;
    private int stage;
    private boolean waitingForVelocity;
    private AntiFireBall antiFireBall;
    // Netty 线程 add、主线程 replay/clear，避免 CME
    private final List<Packet<?>> packets = new CopyOnWriteArrayList<>();
    StopWatch stopwatch = new StopWatch();
    private volatile boolean pendingVelocity;
    private boolean replayingPackets;
    private boolean boosting;
    int startSlot = -1;
    double speed = 0.0;
    private int hurtTicks;
    @EventLink(value = 1)
    public final Listener<PacketReceiveEvent> receive = var1x -> {
        if (!this.replayingPackets) {
            if (aEg.thePlayer != null && aEg.theWorld != null) {
                if (var1x.getPacket() instanceof S12PacketEntityVelocity) {
                    if (((S12PacketEntityVelocity)var1x.getPacket()).getEntityID() != aEg.thePlayer.getEntityId()) {
                        return;
                    }

                    if (this.waitingForVelocity) {
                        this.boostTicks = 0;
                        this.velocityReceived = true;
                        this.waitingForVelocity = false;
                        active = true;
                    }
                }

                                Object axtroxx$patternSwitch0 = (var1x.getPacket());
                if (axtroxx$patternSwitch0 instanceof S12PacketEntityVelocity) {
                    S12PacketEntityVelocity s12packetentityvelocity = (S12PacketEntityVelocity) axtroxx$patternSwitch0;
                    if (!var1x.isCancelled() && s12packetentityvelocity.getEntityID() == aEg.thePlayer.getEntityId() && !this.boosting) {
                            // 原来这里读取 motion 再原样写回（等于 no-op），但在 Netty 线程上写玩家
                            // 属于跨线程访问，直接删掉不影响行为
                            var1x.setCancelled();
                            this.pendingVelocity = true;
                            this.packets.add(s12packetentityvelocity);
                        } else if (!var1x.isCancelled() && s12packetentityvelocity.getEntityID() == aEg.thePlayer.getEntityId()) {
                            var1x.setCancelled();
                        }
                }                else if (axtroxx$patternSwitch0 instanceof S32PacketConfirmTransaction) {
                    S32PacketConfirmTransaction s32packetconfirmtransaction = (S32PacketConfirmTransaction) axtroxx$patternSwitch0;
                    if (this.pendingVelocity) {
                            this.packets.add(s32packetconfirmtransaction);
                            var1x.setCancelled();
                        }
                }                else if (false) {
                }
                
            }
        }
    };
    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = var1x -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (var1x.dq() instanceof C08PacketPlayerBlockPlacement
            && ((C08PacketPlayerBlockPlacement)var1x.dq()).getStack() != null
            && ((C08PacketPlayerBlockPlacement)var1x.dq()).getStack().getItem() instanceof ItemFireball) {
            this.waitingForVelocity = true;
        }
    };
    @EventLink
    public final Listener<StrafeEvent> onStrafeMedium = var0 -> {
        if (aEg.thePlayer.ae == 1) {
            double d0 = (
                    MathHelper.wrapAngleTo180_double(
                            Math.toDegrees(MoveUtil.direction(aEg.thePlayer.pl, aEg.thePlayer.moveForward, aEg.thePlayer.moveStrafing))
                        )
                        + 360.0
                )
                % 360.0
                % 90.0
                / 90.0;
            double d1 = 1.05 + 0.549 * (1.0 - 4.0 * d0 * (1.0 - d0));
            if (!aEg.thePlayer.isPotionActive(Potion.moveSpeed)) {
                MoveUtil.strafe(d1);
            } else {
                MoveUtil.strafe(d1);
            }
        }

        if (aEg.thePlayer.ae == 20) {
            aEg.gameSettings.keyBindJump.isPressed();
        }

        if (aEg.thePlayer.tR > 3 && aEg.thePlayer.tR < 33) {
            MoveUtil.strafe();
        }

        MoveUtil.useDiagonalSpeed();
        if (aEg.thePlayer.tR == 31) {
            aEg.gameSettings.keyBindJump.isKeyDown();
        }

        if (aEg.thePlayer.tR == 32) {
            aEg.gameSettings.keyBindJump.isKeyDown();
        }

        if (aEg.thePlayer.tR == 33) {
            aEg.gameSettings.keyBindJump.isKeyDown();
        }
    };
    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = var1x -> {
        if (!this.pendingVelocity && aEg.thePlayer.tR < 7) {
            aEg.thePlayer.crd = true;
        }

        if (aEg.thePlayer.tR < 2 && aEg.gameSettings.keyBindJump.isPressed()) {
            aEg.gameSettings.keyBindJump.setPressed(false);
        }

        if (this.e(LongJump.class).autoDisable.wo() && !PacketlessDamageComponent.bd() && aEg.thePlayer.onGround && this.hurtTicks >= 999) {
            ;
        }

        if (aEg.thePlayer.onGround) {
            aEg.thePlayer.tR = 0;
        }

        if ((aEg.thePlayer.ae != 0 || !aEg.thePlayer.isPotionActive(Potion.moveSpeed)) && aEg.thePlayer.ae == 0) {
        }

        if (aEg.thePlayer.ae > 4 && aEg.thePlayer.ae < 20 && this.boosting && aEg.gameSettings.keyBindJump.isKeyDown() && !this.e(KillAura.class).isEnabled()) {
            aEg.thePlayer.motionY = 0.35;
            MoveUtil.strafe();
        } else if (aEg.thePlayer.ae > 0 && aEg.thePlayer.ae < 21 && this.boosting) {
            aEg.thePlayer.motionY = 0.005;
            MoveUtil.strafe();
        } else {
            aEg.thePlayer.motionY += 0.028;
        }

        if (aEg.thePlayer.onGround && this.boosting) {
            this.e(Flight.class).toggle();
        }

        if (aEg.thePlayer.onGround && this.hurtTicks >= 999) {
            ;
        }

        if (this.hurtTicks >= 999 && this.pendingVelocity && aEg.thePlayer.tR == 0) {
            double d0 = (
                    MathHelper.wrapAngleTo180_double(
                            Math.toDegrees(MoveUtil.direction(aEg.thePlayer.pl, aEg.thePlayer.moveForward, aEg.thePlayer.moveStrafing))
                        )
                        + 360.0
                )
                % 360.0
                % 90.0
                / 90.0;
            this.speed = 1.05 + 0.35 * (1.0 - 4.0 * d0 * (1.0 - d0));
            if (!aEg.thePlayer.isPotionActive(Potion.moveSpeed)) {
                MoveUtil.strafe(this.speed);
            } else {
                MoveUtil.strafe(this.speed);
            }
        }

        if (this.hurtTicks >= 999 && this.pendingVelocity) {
            MoveUtil.strafe(this.speed);
        }

        if (aEg.thePlayer.tR == 1) {
            aEg.thePlayer.isPotionActive(Potion.moveSpeed);
        }

        aEg.thePlayer.isPotionActive(Potion.moveSpeed);
        MoveUtil.speed();
        if (this.stage == 0) {
            RotationComponent.d(false);
            RotationComponent.setRotations(new Vector2f(aEg.thePlayer.pl - 180.0F, 89.0F), 10.0, MovementFix.OFF);
            int i = this.getFireballSlot();
            if (i != -1 && i != aEg.thePlayer.inventory.currentItem) {
                this.previousSlot = aEg.thePlayer.inventory.currentItem;
                aEg.thePlayer.inventory.currentItem = i;
                // 只改本地槽位服务端不知道，紧接着的 C08 会被按旧槽校验
                if (aEg.playerController != null) {
                    aEg.playerController.syncCurrentPlayItem();
                }
            }
        }

        if (this.stage == 1) {
            if (!this.placedFireball) {
                PacketUtil.send(new C08PacketPlayerBlockPlacement(aEg.thePlayer.getHeldItem()));
                this.placedFireball = true;
                if (this.antiFireBall != null && this.antiFireBall.isEnabled()) {
                    this.antiFireBall.cooldownMs = 1500;
                    this.antiFireBall.cooldownStopWatch.aX();
                }
            }
        } else if (this.stage == 2 && this.previousSlot != -1) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
            this.previousSlot = -1;
            if (aEg.playerController != null) {
                aEg.playerController.syncCurrentPlayItem();
            }
        }

        if (this.boostTicks > 1) {
            this.toggle();
        } else {
            if (this.velocityReceived) {
                active = true;
                this.boostTicks++;
            }

            if (this.stage < 3) {
                this.stage++;
            }

            if (this.velocityReceived) {
                if (this.boostTicks > 1) {
                    active = this.velocityReceived = false;
                    this.boostTicks = 0;
                    return;
                }

                active = true;
                this.boostTicks++;
            }

            MoveUtil.useDiagonalSpeed();
        }
    };
    @EventLink(value = 4)
    public final Listener<PostStrafeEvent> onStrafe = var1x -> {
        if (aEg.thePlayer.hurtTime > 0) {
            this.hurtTicks = 999;
        }

        if (this.pendingVelocity && aEg.thePlayer.tR == 7) {
            aEg.thePlayer.ae = 0;
            this.boosting = true;
            this.pendingVelocity = false;
            this.replayingPackets = true;
            new Vector2d(aEg.thePlayer.motionX, aEg.thePlayer.motionZ);
            BlinkComponent.dispatch();
            MoveUtil.strafe();
            this.packets.forEach(PacketUtil::receive);
            aEg.thePlayer.motionY = 0.005;
            MoveUtil.strafe(1.59F);
            this.packets.clear();
            this.replayingPackets = false;
        }
    };
    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = var1x -> {};

    public WatchdogFlight(String var1, Flight flight) {
        super(var1, flight);
    }

    @Override
    public void onEnable() {
        // 主菜单/切服时 thePlayer 为空：直接解引用会让启用失败并被 Module.setEnabled 回滚
        if (aEg.thePlayer == null) {
            return;
        }
        // 先完成所有校验再改持久字段：校验失败/抛异常时不能残留 crd=true
        Scaffold scaffold = this.e(Scaffold.class);
        if (scaffold != null && scaffold.isEnabled()) {
            scaffold.toggle();
        }

        this.antiFireBall = Client.a.g().c(AntiFireBall.class);
        this.hurtTicks = 0;
        if (this.getFireballSlot() == -1) {
            ChatUtil.b("Could not find Fireball");
            this.toggle();
        } else {
            aEg.thePlayer.crd = true;
            aEg.thePlayer.motionX *= -1.0;
            aEg.thePlayer.motionZ *= -1.0;
            active = true;
            this.stage = 0;
            this.pendingVelocity = false;
            this.replayingPackets = false;
            this.startSlot = aEg.thePlayer.inventory.currentItem;
            this.boosting = false;
            this.boostTicks = 0;
        }
    }

    private int getThrowableSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack itemstack = aEg.thePlayer.inventory.getStackInSlot(i);
            if (itemstack != null && itemstack.getItem() == Items.bow) {
                return i;
            }
        }

        for (int j = 0; j < 9; j++) {
            ItemStack itemstack1 = aEg.thePlayer.inventory.getStackInSlot(j);
            if (itemstack1 != null && itemstack1.getItem() == Items.fishing_rod) {
                return j;
            }
        }

        for (int k = 0; k < 9; k++) {
            ItemStack itemstack2 = aEg.thePlayer.inventory.getStackInSlot(k);
            if (itemstack2 != null && itemstack2.getItem() == Items.egg || itemstack2 != null && itemstack2.getItem() == Items.snowball) {
                return k;
            }
        }

        return -1;
    }

    @Override
    public void onDisable() {
        BlinkComponent.dispatch();
        if (aEg.thePlayer != null && aEg.thePlayer.onGround) {
            MoveUtil.stop();
        }

        this.packets.forEach(PacketUtil::receive);
        this.packets.clear();
        // 之前先写 startSlot 又用 previousSlot 覆盖，且都不发 C09；只还原一次并同步槽位
        if (aEg.thePlayer != null && this.previousSlot != -1) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
            if (aEg.playerController != null) {
                aEg.playerController.syncCurrentPlayItem();
            }
        } else if (aEg.thePlayer != null && this.startSlot != -1) {
            aEg.thePlayer.inventory.currentItem = this.startSlot;
            if (aEg.playerController != null) {
                aEg.playerController.syncCurrentPlayItem();
            }
        }

        this.boostTicks = this.previousSlot = -1;
        this.velocityReceived = active = this.placedFireball = false;
        // crd 是持久字段（onEnable/更新里写 true），关闭必须复位，否则永久禁止自动下蹲/掉落
        if (aEg.thePlayer != null) {
            aEg.thePlayer.crd = false;
        }
        // 更新里会强制松开跳跃键，关闭时按物理输入还原
        if (aEg.gameSettings != null && aEg.gameSettings.keyBindJump != null) {
            aEg.gameSettings.keyBindJump.setPressed(net.minecraft.client.settings.GameSettings.isKeyDown(aEg.gameSettings.keyBindJump));
        }
    }

    private int getFireballSlot() {
        int i = -1;

        for (int j = 0; j < 9; j++) {
            ItemStack itemstack = aEg.thePlayer.inventory.getStackInSlot(j);
            if (itemstack != null && itemstack.getItem() == Items.fire_charge) {
                i = j;
                break;
            }
        }

        return i;
    }

    private void strafeBoost() {
        MoveUtil.strafe(1.768F);
    }
}
