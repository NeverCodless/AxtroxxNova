package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.potion.Potion;

/**
 * Criticals Packet，移植自 Augustus Packet 模式：
 * 攻击时补一个 6e-15 抬升位置包 + C03(false)，让服务端判为下落暴击。
 * 与 Criticals - Augustus（三模式）、NoGround/Lag 变体独立。
 */
@ModuleInfo(aliases = {"Criticals Packet - Augustus"}, description = "Packet 暴击（Augustus Packet 变体）", category = Category.COMBAT)
public final class CriticalsPacketAugustus extends Module {

    private final BooleanValue onlyWhileJumpKeyPressed = new BooleanValue("Only while jump key pressed", this, false);
    private final BooleanValue onlyWhileKillAuraTarget = new BooleanValue("Only while KillAura target", this, false);
    private final BooleanValue criticalsInAir = new BooleanValue("Criticals in air", this, true);
    private final BooleanValue criticalsOnGround = new BooleanValue("Criticals on ground", this, true);

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (event.isCancelled() || !this.shouldCrit()) {
            return;
        }
        PacketUtil.sendNoEvent(new C03PacketPlayer.C04PacketPlayerPosition(
                aEg.thePlayer.posX, aEg.thePlayer.posY + 6.0E-15, aEg.thePlayer.posZ, false));
        PacketUtil.sendNoEvent(new C03PacketPlayer(false));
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
}