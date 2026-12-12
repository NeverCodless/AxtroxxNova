package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.potion.Potion;

/**
 * JumpReset，移植自 LeaderClient：
 * 收到击退包（S12 速度 / S27 爆炸）且 hurtTime>=7 时按概率标记，
 * 下一 tick 若在地面、按着前进、疾跑中、无跳跃药水且不在水/岩浆/蜘蛛网里，直接置 movementInput.jump。
 * 与 Raven 变体（按空格键、带落地保护）触发源和条件都不同。
 */
@ModuleInfo(aliases = {"JumpReset - LeaderClient"}, description = "受击跳跃重置击退（移植自 LeaderClient）", category = Category.COMBAT)
public final class JumpResetLeaderClient extends Module {

    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 20.0, 100.0, 1.0);

    private volatile boolean jumpFlag;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        boolean knockback = event.getPacket() instanceof S27PacketExplosion
                || event.getPacket() instanceof S12PacketEntityVelocity
                && ((S12PacketEntityVelocity) (event.getPacket())).getEntityID() == aEg.thePlayer.getEntityId();
        if (!knockback) {
            return;
        }
        MainThreadUtil.run(() -> {
            if (!this.isEnabled() || aEg.thePlayer == null) {
                return;
            }
            if (aEg.thePlayer.hurtTime >= 7
                    && ThreadLocalRandom.current().nextInt(1, 101) <= this.chance.wo().intValue()) {
                this.jumpFlag = true;
            }
        });
    };

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !this.jumpFlag) {
            return;
        }
        this.jumpFlag = false;
        if (aEg.thePlayer.onGround
                && GameSettings.isKeyDown(aEg.gameSettings.keyBindForward)
                && !aEg.thePlayer.isPotionActive(Potion.jump)
                && !aEg.thePlayer.isInWater() && !aEg.thePlayer.isInLava() && !aEg.thePlayer.isInWeb
                && aEg.thePlayer.isSprinting()) {
            aEg.thePlayer.movementInput.jump = true;
        }
    };

    @Override
    public void onDisable() {
        this.jumpFlag = false;
    }
}