package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.potion.Potion;

/**
 * Criticals NoGround，移植自 Augustus NoGround 模式：
 * 攻击后的下一张 C03 把 onGround 改 false，可加 Floating Y 抬升。
 * 与 Criticals - Augustus（三模式合体）、Criticals Lag - Augustus 是独立变体。
 */
@ModuleInfo(aliases = {"Criticals NoGround - Augustus"}, description = "NoGround 暴击（Augustus 变体）", category = Category.COMBAT)
public final class CriticalsNoGroundAugustus extends Module {

    private final BooleanValue onlyWhileJumpKeyPressed = new BooleanValue("Only while jump key pressed", this, false);
    private final BooleanValue onlyWhileKillAuraTarget = new BooleanValue("Only while KillAura target", this, false);
    private final BooleanValue criticalsInAir = new BooleanValue("Criticals in air", this, true);
    private final BooleanValue criticalsOnGround = new BooleanValue("Criticals on ground", this, true);
    private final BooleanValue onlyOnHit = new BooleanValue("Only on hit", this, true);
    private final NumberValue floating = new NumberValue("Floating", this, 0.0, 0.0, 1.0, 0.01);

    private volatile boolean pending;
    private long pendingAt;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        this.pending = true;
        this.pendingAt = System.currentTimeMillis();
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        // 攻击后 500ms 仍没等到 C03，视为本次攻击已结束，避免污染后续移动包
        if (this.pending && System.currentTimeMillis() - this.pendingAt > 500L) {
            this.pending = false;
        }
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (!(event.dq() instanceof C03PacketPlayer)
                || !this.shouldCrit()
                || this.onlyOnHit.wo() && !this.pending) {
            return;
        }
        ((C03PacketPlayer) (event.dq())).setOnGround(false);
        if (this.floating.wo().doubleValue() != 0.0) {
            ((C03PacketPlayer) (event.dq())).setY(((C03PacketPlayer) (event.dq())).getY() + this.floating.wo().doubleValue());
        }
        this.pending = false;
    };

    private boolean shouldCrit() {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.playerController.isHittingBlock
                || aEg.thePlayer.isOnLadder() || aEg.thePlayer.isInWater()
                || aEg.thePlayer.isPotionActive(Potion.blindness) || aEg.thePlayer.ridingEntity != null) {
            return false;
        }
        if (this.onlyWhileJumpKeyPressed.wo() && !aEg.thePlayer.movementInput.jump) {
            return false;
        }
        KillAura aura = this.e(KillAura.class);
        if (this.onlyWhileKillAuraTarget.wo() && (aura == null || !aura.isEnabled() || aura.jE == null)) {
            return false;
        }
        return aEg.thePlayer.onGround ? this.criticalsOnGround.wo() : this.criticalsInAir.wo();
    }

    @Override
    public void onDisable() {
        this.pending = false;
        this.pendingAt = 0L;
    }
}