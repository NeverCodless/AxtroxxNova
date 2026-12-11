package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.potion.Potion;

/**
 * Criticals Custom，移植自 Augustus CustomPacket 模式：
 * 按 Interval 节流，一次攻击依次发最多 4 个带随机 YAdd 的 C04/C06，onGround 逐包可配。
 * 与 Criticals - Augustus、Packet/NoGround/Lag 变体独立。
 */
@ModuleInfo(aliases = {"Criticals Custom - Augustus"}, description = "自定义 Y 偏移暴击包（Augustus Custom 变体）", category = Category.COMBAT)
public final class CriticalsCustomAugustus extends Module {

    private final BooleanValue useC06 = new BooleanValue("Use C06", this, false);
    private final NumberValue interval = new NumberValue("Interval", this, 3.0, 0.0, 10.0, 1.0);
    private final BooleanValue sendFirst = new BooleanValue("Send First", this, true);
    private final BooleanValue onGroundFirst = new BooleanValue("OnGround First", this, false);
    private final NumberValue yAddFirst = new NumberValue("YAdd First", this, 0.001, 0.001, 1.0, 0.001);
    private final BooleanValue sendSecond = new BooleanValue("Send Second", this, true);
    private final BooleanValue onGroundSecond = new BooleanValue("OnGround Second", this, false);
    private final NumberValue yAddSecond = new NumberValue("YAdd Second", this, 0.001, 0.001, 1.0, 0.001);
    private final BooleanValue sendThird = new BooleanValue("Send Third", this, true);
    private final BooleanValue onGroundThird = new BooleanValue("OnGround Third", this, false);
    private final NumberValue yAddThird = new NumberValue("YAdd Third", this, 0.001, 0.001, 1.0, 0.001);
    private final BooleanValue sendFourth = new BooleanValue("Send Fourth", this, true);
    private final BooleanValue onGroundFourth = new BooleanValue("OnGround Fourth", this, false);
    private final NumberValue yAddFourth = new NumberValue("YAdd Fourth", this, 0.001, 0.001, 1.0, 0.001);

    private int attackIntervalCounter = -1;

    @Override
    public void onEnable() {
        this.attackIntervalCounter = -1;
    }

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (event.isCancelled()) {
            return;
        }
        this.attackIntervalCounter++;
        if (!this.shouldCrit() || this.attackIntervalCounter < this.interval.wo().doubleValue()) {
            return;
        }
        this.attackIntervalCounter = -1;
        if (this.sendFirst.wo()) {
            this.sendOffsetPacket(this.randomYAdd(this.yAddFirst.wo().doubleValue()), this.onGroundFirst.wo());
        }
        if (this.sendSecond.wo()) {
            this.sendOffsetPacket(this.randomYAdd(this.yAddSecond.wo().doubleValue()), this.onGroundSecond.wo());
        }
        if (this.sendThird.wo()) {
            this.sendOffsetPacket(this.randomYAdd(this.yAddThird.wo().doubleValue()), this.onGroundThird.wo());
        }
        if (this.sendFourth.wo()) {
            this.sendOffsetPacket(this.randomYAdd(this.yAddFourth.wo().doubleValue()), this.onGroundFourth.wo());
        }
    };

    private double randomYAdd(double max) {
        return max <= 0.001 ? 0.001 : 0.001 + ThreadLocalRandom.current().nextDouble() * (max - 0.001);
    }

    private void sendOffsetPacket(double yAdd, boolean onGround) {
        if (this.useC06.wo()) {
            PacketUtil.sendNoEvent(new C03PacketPlayer.C06PacketPlayerPosLook(
                    aEg.thePlayer.posX, aEg.thePlayer.posY + yAdd, aEg.thePlayer.posZ,
                    aEg.thePlayer.pl, aEg.thePlayer.rotationPitch, onGround));
        } else {
            PacketUtil.sendNoEvent(new C03PacketPlayer.C04PacketPlayerPosition(
                    aEg.thePlayer.posX, aEg.thePlayer.posY + yAdd, aEg.thePlayer.posZ, onGround));
        }
    }

    private boolean shouldCrit() {
        return aEg.thePlayer != null && aEg.theWorld != null && !aEg.playerController.isHittingBlock
                && !aEg.thePlayer.isOnLadder() && !aEg.thePlayer.isInWater()
                && !aEg.thePlayer.isPotionActive(Potion.blindness) && aEg.thePlayer.ridingEntity == null
                && !aEg.thePlayer.isPotionActive(Potion.jump);
    }
}