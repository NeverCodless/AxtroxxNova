package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C0CPacketInput;
import net.minecraft.util.Vec3;

/**
 * VehicleJump，移植自 NightX：
 * 上船后发一次“下船”输入，离船瞬间给自己一个横向/纵向加速。
 */
@ModuleInfo(aliases = {"VehicleJump"}, description = "载具弹射（移植自 NightX）", category = Category.MOVEMENT)
public final class VehicleJump extends Module {

    private static final String MODE_BOOST = "Boost";
    private static final String MODE_LAUNCH = "Launch";

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode(MODE_BOOST)).add(new SubMode(MODE_LAUNCH)).setDefault(MODE_BOOST);
    private final NumberValue hBoost = new NumberValue("H Boost", this, 2.0, 0.0, 6.0, 0.1);
    private final NumberValue vBoost = new NumberValue("V Boost", this, 2.0, 0.0, 6.0, 0.1);
    private final NumberValue launchRadius = new NumberValue("Launch Radius", this, 4.0, 3.0, 10.0, 0.5,
            () -> MODE_LAUNCH.equals(this.mode.wo().getName()));
    private final NumberValue delay = new NumberValue("Delay", this, 200.0, 100.0, 500.0, 10.0);
    private final BooleanValue autoDestroy = new BooleanValue("Auto Destroy", this, false);

    private boolean wasRiding;
    private long rideStart;
    private boolean launched;
    private long lastDestroy;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (aEg.thePlayer.onGround && !aEg.thePlayer.isRiding()) {
            this.launched = false;
        }

        if (aEg.thePlayer.isRiding() && !this.launched) {
            if (!this.wasRiding) {
                this.rideStart = System.currentTimeMillis();
            }
            if (System.currentTimeMillis() - this.rideStart >= this.delay.wo().doubleValue()) {
                this.launched = true;
                // 发“下船”输入，原版会在此后若干 tick 把玩家放下来
                PacketUtil.sendNoEvent(new C0CPacketInput(
                        aEg.thePlayer.moveStrafing, aEg.thePlayer.moveForward, false, true));
            }
        } else if (this.launched && !aEg.thePlayer.isRiding()) {
            double radians = Math.toRadians(aEg.thePlayer.cameraYaw);
            if (MODE_LAUNCH.equals(this.mode.wo().getName())) {
                aEg.thePlayer.motionX += this.hBoost.wo().doubleValue() * 0.1 * -Math.sin(radians);
                aEg.thePlayer.motionZ += this.hBoost.wo().doubleValue() * 0.1 * Math.cos(radians);
                aEg.thePlayer.motionY += this.vBoost.wo().doubleValue() * 0.1;
                if (!this.hasBoatNearby()) {
                    this.launched = false;
                }
            } else {
                aEg.thePlayer.motionX = this.hBoost.wo().doubleValue() * -Math.sin(radians);
                aEg.thePlayer.motionZ = this.hBoost.wo().doubleValue() * Math.cos(radians);
                aEg.thePlayer.motionY = this.vBoost.wo().doubleValue();
                this.launched = false;
            }
            this.rideStart = System.currentTimeMillis();
        }

        this.wasRiding = aEg.thePlayer.isRiding();

        if (this.autoDestroy.wo() && !aEg.thePlayer.isRiding()
                && System.currentTimeMillis() - this.lastDestroy > 1500L) {
            for (Entity entity : aEg.theWorld.loadedEntityList) {
                if (entity instanceof EntityBoat && aEg.thePlayer.getDistanceToEntity(entity) < 3.0F) {
                    PacketUtil.sendNoEvent(new C02PacketUseEntity(entity, new Vec3(0.5, 0.5, 0.5)));
                    PacketUtil.sendNoEvent(new C02PacketUseEntity(entity, C02PacketUseEntity.Action.INTERACT));
                    this.lastDestroy = System.currentTimeMillis();
                }
            }
        }
    };

    private boolean hasBoatNearby() {
        double radius = this.launchRadius.wo().doubleValue();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (entity instanceof EntityBoat && aEg.thePlayer.getDistanceToEntity(entity) < radius) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onEnable() {
        this.wasRiding = false;
        this.launched = false;
        this.rideStart = 0L;
        this.lastDestroy = 0L;
    }

    @Override
    public void onDisable() {
        this.wasRiding = false;
        this.launched = false;
    }
}
