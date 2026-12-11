package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.util.MovingObjectPosition;

/**
 * KnockbackDelay，移植自 Myau（简化版）：
 * 只延迟真正会推动玩家的击退包（S12 速度、S27 爆炸），到点后再交给原版处理。
 * Myau 会把几乎所有入站包一起扣住；这个版本不碰聊天/伤害/传送等关键包，
 * 因为此 jar 里 S19（伤害状态）、S2F（窗口槽位）等类被混淆成单字母，无法安全识别。
 */
@ModuleInfo(aliases = {"KnockbackDelay"}, description = "延迟击退（移植自 Myau）", category = Category.COMBAT)
public final class KnockbackDelay extends Module {

    private static final int MAX_QUEUE = 200;

    private final NumberValue airDelay = new NumberValue("Air Delay", this, 90.0, 0.0, 1000.0, 10.0);
    private final NumberValue groundDelay = new NumberValue("Ground Delay", this, 0.0, 0.0, 1000.0, 10.0);
    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final BooleanValue onlySwords = new BooleanValue("Only Sword", this, false);
    private final BooleanValue requireTarget = new BooleanValue("Require Target", this, false);

    private final Queue<Timed> packets = new ConcurrentLinkedQueue<>();
    private final Queue<Timed> pendingAdd = new ConcurrentLinkedQueue<>();

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        Packet<?> raw = event.getPacket();
        if (raw instanceof S12PacketEntityVelocity) {
            // 只处理作用在自己身上的击退
            if (((S12PacketEntityVelocity) (raw)).getEntityID() != aEg.thePlayer.getEntityId()) {
                return;
            }
        } else if (!(raw instanceof S27PacketExplosion)) {
            return;
        }
        if (this.packets.size() >= MAX_QUEUE) {
            return;
        }
        // 当前状态对应的延迟为 0 时直接放行，不制造多余的 1 tick 延迟
        double effective = aEg.thePlayer.onGround
                ? this.groundDelay.wo().doubleValue()
                : this.airDelay.wo().doubleValue();
        if (effective <= 0.0) {
            return;
        }
        if (!this.shouldDelay()) {
            return;
        }
        // 网络线程只做入队与取消，出货在主线程
        event.setCancelled(true);
        this.pendingAdd.add(new Timed(raw, System.currentTimeMillis()));
    };

    private boolean shouldDelay() {
        if (Math.random() * 100.0 > this.chance.wo().doubleValue()) {
            return false;
        }
        if (this.onlySwords.wo()) {
            ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword)) {
                return false;
            }
        }
        if (this.requireTarget.wo()) {
            return aEg.objectMouseOver != null
                    && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY;
        }
        return true;
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.flush();
            return;
        }
        this.packets.addAll(this.pendingAdd);
        this.pendingAdd.clear();

        long delay = (long) (aEg.thePlayer.onGround ? this.groundDelay.wo().doubleValue() : this.airDelay.wo().doubleValue());
        if (delay <= 0L) {
            this.flush();
            return;
        }
        long now = System.currentTimeMillis();
        Timed timed;
        while ((timed = this.packets.peek()) != null) {
            if (now - timed.time < delay) {
                break;
            }
            this.packets.poll();
            this.process(timed.packet);
        }
    };

    @SuppressWarnings("unchecked")
    private void process(Packet<?> packet) {
        if (aEg.getNetHandler() == null) {
            return;
        }
        try {
            ((Packet<INetHandlerPlayClient>) packet).processPacket(aEg.getNetHandler());
        } catch (Exception ignored) {
            // 过期实体/世界已切换时原版处理会抛错，丢掉这一包即可
        }
    }

    private void flush() {
        this.packets.addAll(this.pendingAdd);
        this.pendingAdd.clear();
        Timed timed;
        while ((timed = this.packets.poll()) != null) {
            this.process(timed.packet);
        }
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.flush();

    @Override
    public void onDisable() {
        this.flush();
    }

    private static final class Timed {
        private final Packet<?> packet;
        private final long time;

        private Timed(Packet<?> packet, long time) {
            this.packet = packet;
            this.time = time;
        }
    }
}
