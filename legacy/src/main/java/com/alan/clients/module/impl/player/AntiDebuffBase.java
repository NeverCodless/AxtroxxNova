package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.network.play.server.af;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * AntiDebuff 公用底座：拦截服务端下发的负面药水效果包（S1D / 混淆名 af）。
 * All    = 所有负面效果；Combat = 只拦减速/虚弱/中毒/失明这类打架相关的。
 * Remove Existing 会在开启时把本地已有的负面效果从状态栏清掉（仅客户端视觉）。
 */
public abstract class AntiDebuffBase extends Module {

    protected ModeValue mode;
    protected BooleanValue removeExisting;

    protected AntiDebuffBase(String defaultMode, boolean removeExistingDefault) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("All"))
                .add(new SubMode("Combat"))
                .add(new SubMode("Blindness"))
                .add(new SubMode("Nausea"))
                .add(new SubMode("Slowness"))
                .setDefault(defaultMode);
        this.removeExisting = new BooleanValue("Remove Existing", this, removeExistingDefault);
    }

    private static final Set<Integer> BAD = new HashSet<>();
    private static final Set<Integer> COMBAT = new HashSet<>();
    private static final Set<Integer> BLINDNESS = Set.of(Potion.blindness.id);
    private static final Set<Integer> NAUSEA = Set.of(Potion.confusion.id);
    private static final Set<Integer> SLOWNESS = Set.of(Potion.moveSlowdown.id);

    static {
        BAD.add(Potion.moveSlowdown.id);
        BAD.add(Potion.digSlowdown.id);
        BAD.add(Potion.weakness.id);
        BAD.add(Potion.poison.id);
        BAD.add(Potion.wither.id);
        BAD.add(Potion.blindness.id);
        BAD.add(Potion.hunger.id);
        BAD.add(Potion.confusion.id);
        BAD.add(Potion.harm.id);

        COMBAT.add(Potion.moveSlowdown.id);
        COMBAT.add(Potion.weakness.id);
        COMBAT.add(Potion.poison.id);
        COMBAT.add(Potion.blindness.id);
        COMBAT.add(Potion.confusion.id);
    }

    private static Set<Integer> blocked(String mode) {
        return switch (mode) {
            case "Combat" -> COMBAT;
            case "Blindness" -> BLINDNESS;
            case "Nausea" -> NAUSEA;
            case "Slowness" -> SLOWNESS;
            default -> BAD;
        };
    }

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || !(event.getPacket() instanceof af packet)) {
            return;
        }
        if (packet.getEntityId() != aEg.thePlayer.getEntityId()) {
            return;
        }
        Set<Integer> blocked = blocked(this.mode.wo().getName());
        if (blocked.contains(packet.getEffectId())) {
            event.setCancelled(true);
        }
    };

    @Override
    public void onEnable() {
        if (!this.removeExisting.wo() || aEg.thePlayer == null) {
            return;
        }
        // 先快照再删，避免遍历时改集合
        for (PotionEffect effect : new java.util.ArrayList<>(aEg.thePlayer.getActivePotionEffects())) {
            if (blocked(this.mode.wo().getName()).contains(effect.getPotionID())) {
                aEg.thePlayer.removePotionEffect(effect.getPotionID());
            }
        }
    }
}
