package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.render.NotificationComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.sound.SoundUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;

/**
 * DeathNotify：附近玩家死亡时通知一次。
 * OpenAugustus BeverageNotify 的 DeadPlayers/NotifyDelay 思路，改为独立重写。
 */
@ModuleInfo(aliases = {"DeathNotify"}, description = "附近玩家死亡通知（OpenAugustus 参考）", category = Category.PLAYER)
public final class DeathNotify extends Module {
    private final NumberValue range = new NumberValue("Range", this, 32.0, 1.0, 128.0, 1.0);
    private final NumberValue cooldown = new NumberValue("Cooldown", this, 4000.0, 0.0, 30000.0, 500.0);
    private final BooleanValue chat = new BooleanValue("Chat", this, true);
    private final BooleanValue sound = new BooleanValue("Sound", this, false);
    private final Map<Integer, DeathState> states = new HashMap<>();
    private int tick;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.tick++;
        long now = System.currentTimeMillis();
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer) {
                continue;
            }
            DeathState state = states.computeIfAbsent(player.getEntityId(), ignored -> new DeathState());
            state.lastSeen = this.tick;
            float previous = state.health;
            float health = player.getHealth();
            state.health = health;
            if (previous > 0.0F && health <= 0.0F && now - state.lastNotify >= this.cooldown.wo().longValue()) {
                double distance = aEg.thePlayer.getDistanceToEntity(player);
                if (distance <= this.range.wo().doubleValue()) {
                    state.lastNotify = now;
                    String message = player.getName() + " died (" + (int)distance + "m)";
                    NotificationComponent.a("Death Notify", message, 2500);
                    if (this.chat.wo()) {
                        ChatUtil.b("§c" + message);
                    }
                    if (this.sound.wo()) {
                        SoundUtil.playSound("random.orb", 1.0F, 1.0F);
                    }
                }
            }
        }
        // 用最后出现 tick 清理离场实体，避免每 tick 创建 HashSet
        states.values().removeIf(state -> this.tick - state.lastSeen > 1);
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> states.clear();

    @Override
    public void onDisable() {
        states.clear();
    }

    private static final class DeathState {
        private float health = -1.0F;
        private long lastNotify;
        private int lastSeen;
    }
}