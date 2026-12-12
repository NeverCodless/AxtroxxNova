package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.network.play.server.S07PacketRespawn;

/**
 * AutoPlay，移植自 Augustus（命令模式子集）：
 * 死亡后重生（收到 S07 且死前血量为 0）时，按所选服务器/模式延迟发送对应 /play 命令，自动开下一局。
 * 用“死前死亡标记”门控，避免维度切换/首次进入误触发；命令模式取自参考实现
 * （Hypixel 普通/疯狂、UniversoCraft 空岛、Gamster 空岛/床战）。原版菜单点击类模式
 * （Minemen/Gomme/Kitpvp 等，依赖 Chest GUI 点击与静默切槽）未复刻。
 */
@ModuleInfo(aliases = {"AutoPlay - Augustus"}, description = "死亡后按模式自动 /play 开下一局（移植自 Augustus 命令子集）", category = Category.PLAYER)
public final class AutoPlayAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("None"))
            .add(new SubMode("Hypixel Normal"))
            .add(new SubMode("Hypixel Insane"))
            .add(new SubMode("UniversoCraft Skywars"))
            .add(new SubMode("Gamster SkyWars Solo"))
            .add(new SubMode("Gamster BedWars Solo"))
            .setDefault("None");
    private final NumberValue delay = new NumberValue("Delay", this, 1500.0, 0.0, 5000.0, 100.0);

    private volatile boolean wasDead;
    private volatile String pending;
    private volatile long runAt;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.wasDead = false;
            this.pending = null;
            return;
        }
        if (aEg.thePlayer.getHealth() <= 0.0F) {
            this.wasDead = true;
        }
        if (this.pending != null && System.currentTimeMillis() >= this.runAt) {
            String command = this.pending;
            this.pending = null;
            aEg.thePlayer.sendChatMessage(command);
        }
    };

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (!(event.getPacket() instanceof S07PacketRespawn)) {
            return;
        }
        // 重生包在 Netty 线程到达；wasDead/pending/runAt 在主线程(PreUpdate)读写，回主线程避免竞态
        MainThreadUtil.run(() -> {
            if (aEg.thePlayer == null || !this.wasDead) {
                return;
            }
            this.wasDead = false;
            String command = this.commandForMode();
            if (command == null) {
                return;
            }
            this.pending = command;
            this.runAt = System.currentTimeMillis() + this.delay.wo().longValue();
        });
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    private String commandForMode() {
        String current = this.mode.wo().getName();
        if (current.equals("Hypixel Normal")) {
            return "/play solo_normal";
        }
        if (current.equals("Hypixel Insane")) {
            return "/play solo_insane";
        }
        if (current.equals("UniversoCraft Skywars")) {
            return "/skywars random";
        }
        if (current.equals("Gamster SkyWars Solo")) {
            return "/play sw-solo";
        }
        if (current.equals("Gamster BedWars Solo")) {
            return "/play bw-solo";
        }
        return null;
    }

    private void reset() {
        this.wasDead = false;
        this.pending = null;
        this.runAt = 0L;
    }

    @Override
    public void onEnable() {
        this.reset();
    }

    @Override
    public void onDisable() {
        this.reset();
    }
}
