package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;

/**
 * ExplosionModifier，移植自 Augustus：
 * 附近 5 格内发生爆炸后 200ms 内，缩放服务端随后下发的自身速度包（S12），用于控制爆炸/爆炸连带的击退。
 * 只改包内 motion 字段（收包线程安全），不写玩家状态；限制 entityID 为自身，避免把其它实体的速度一起缩放导致画面回拉。
 * 原版还直接缩放 S27 爆炸包的 motion，但本混淆 jar 的 S27 只有取值（func_149149_c/d/e）无 setter，无法安全改写；
 * 这段按规则记录后省略。
 */
@ModuleInfo(aliases = {"ExplosionModifier - Augustus"}, description = "爆炸后缩放击退（移植自 Augustus 核心）", category = Category.MOVEMENT)
public final class ExplosionModifierAugustus extends Module {

    private final NumberValue xzMultiplier = new NumberValue("XZ Multiplier", this, 1.0, 0.0, 10.0, 0.1);
    private final NumberValue yMultiplier = new NumberValue("Y Multiplier", this, 1.0, 0.0, 10.0, 0.1);
    private final BooleanValue modifyAfterExplosion = new BooleanValue("Modify After Explosion", this, true);

    private long lastExplosion;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        Packet<?> packet = event.getPacket();
        if (packet instanceof S27PacketExplosion) {
            S27PacketExplosion explosion = (S27PacketExplosion) packet;
            if (aEg.thePlayer.getDistance(explosion.getX(), explosion.getY(), explosion.getZ()) < 5.0) {
                this.lastExplosion = System.currentTimeMillis();
            }
            return;
        }
        if (!(packet instanceof S12PacketEntityVelocity) || !this.modifyAfterExplosion.wo()) {
            return;
        }
        if (this.lastExplosion == 0L || System.currentTimeMillis() - this.lastExplosion > 200L) {
            return;
        }
        S12PacketEntityVelocity velocity = (S12PacketEntityVelocity) packet;
        if (velocity.getEntityID() != aEg.thePlayer.getEntityId()) {
            return;
        }
        velocity.motionX = (int) (velocity.motionX * this.xzMultiplier.wo().doubleValue());
        velocity.motionY = (int) (velocity.motionY * this.yMultiplier.wo().doubleValue());
        velocity.motionZ = (int) (velocity.motionZ * this.xzMultiplier.wo().doubleValue());
    };

    @Override
    public void onDisable() {
        this.lastExplosion = 0L;
    }
}
