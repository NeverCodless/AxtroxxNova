package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.math.MathUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.BoundsNumberValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.StringValue;
import com.alan.clients.value.impl.SubMode;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.Entity;
import net.minecraft.network.play.server.c;

/**
 * KillMessage，移植自 Augustus：
 * 聊天里出现“自己被击杀 + 击杀者名字”时，延迟后在公屏回一句嘲讽。
 * 参考用 Sequence 判断“自己/对手谁先出现”，Delay 为随机区间，Random 模式循环四种文案。
 * 参考的 DynamicSettingList 多行自定义文案在 Nova 值系统里没有等价物，Custom 改为单条文本；
 * 收包在 Netty 线程，只登记待发名单，真正 sendChatMessage 放到主线程 Tick。
 */
@ModuleInfo(aliases = {"KillMessage - Augustus"}, description = "被击杀后自动发送嘲讽（移植自 Augustus）", category = Category.PLAYER)
public final class KillMessageAugustus extends Module {

    private final ModeValue sequence = new ModeValue("Sequence", this)
            .add(new SubMode("Irrelevant")).add(new SubMode("YourFirst")).add(new SubMode("OpponentFirst"))
            .setDefault("YourFirst");
    private final ModeValue messageMode = new ModeValue("Kill Message Mode", this)
            .add(new SubMode("Augustus")).add(new SubMode("L")).add(new SubMode("GG")).add(new SubMode("GG AC"))
            .add(new SubMode("Hahaha")).add(new SubMode("Spectate")).add(new SubMode("Random")).add(new SubMode("Custom"))
            .setDefault("Augustus");
    private final StringValue custom = new StringValue("Custom Message", this, "killed by Axtroxx!",
            () -> "Custom".equals(this.messageMode.wo().getName()));
    private final BoundsNumberValue delay = new BoundsNumberValue("Delay (ms)", this, 500, 2000, 0, 4000, 0);
    private final BooleanValue inInventory = new BooleanValue("In Inventory", this, false);

    private final Map<String, Long> pending = new ConcurrentHashMap<>();
    private long lastSend;
    private int randomIndex = 1;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacket = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!(event.getPacket() instanceof c)) {
            return;
        }
        net.minecraft.util.IChatComponent component = ((c) event.getPacket()).getChatComponent();
        if (component == null) {
            return;
        }
        String text = component.getUnformattedText();
        String ownName = aEg.thePlayer.getName();
        if (text == null || ownName == null || !text.contains(ownName)) {
            return;
        }
        // 聊天包在 Netty 线程，遍历实体/改待发表放到主线程
        MainThreadUtil.run(() -> this.scan(text, ownName));
    };

    private void scan(String text, String ownName) {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        String[] words = text.split(" ");
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            String name = entity.getName();
            if (entity == aEg.thePlayer || name == null || name.isEmpty() || !text.contains(name)) {
                continue;
            }
            // 参考的顺序判定：看聊天里自己名字与对手名字谁先出现
            if (!this.ordered(text, words, ownName, name)) {
                continue;
            }
            long at = System.currentTimeMillis() + (long) MathUtil.l(this.delay.wo().doubleValue(), this.delay.wA().doubleValue());
            this.pending.put(name, at);
        }
    }

    private boolean ordered(String text, String[] words, String ownName, String name) {
        boolean ownFirst = "YourFirst".equals(this.sequence.wo().getName());
        for (String word : words) {
            if (ownFirst) {
                if (word.contains(ownName)) {
                    break;
                }
                if (word.contains(name)) {
                    return false;
                }
            } else {
                if (word.contains(ownName)) {
                    return false;
                }
                if (word.contains(name)) {
                    break;
                }
            }
        }
        return true;
    }

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || this.pending.isEmpty()) {
            return;
        }
        // In Inventory=false 时只在没有打开界面时发；为 true 则界面里也发
        if (!this.inInventory.wo() && aEg.currentScreen != null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Map.Entry<String, Long> entry : this.pending.entrySet()) {
            if (entry.getValue() > now) {
                continue;
            }
            if (now - this.lastSend < (long) MathUtil.l(this.delay.wo().doubleValue(), this.delay.wA().doubleValue())) {
                continue;
            }
            this.pending.remove(entry.getKey());
            this.sendKillMessage(entry.getKey());
            this.lastSend = now;
            break;
        }
    };

    private void sendKillMessage(String name) {
        String text;
        switch (this.messageMode.wo().getName()) {
            case "L":
                text = "L " + name;
                break;
            case "GG":
                text = "gg " + name;
                break;
            case "GG AC":
                text = "gg ac user " + name;
                break;
            case "Hahaha":
                text = "hahahahahaha " + name;
                break;
            case "Spectate":
                text = "Wie ist es so zu spectaten " + name + "?";
                break;
            case "Random":
                text = this.randomMessage(name);
                break;
            case "Custom":
                text = this.custom.wo() + " " + name;
                break;
            default:
                text = name + " killed by " + aEg.getSession().getUsername() + "! Learn to cheat Autoclicker User";
        }
        aEg.thePlayer.sendChatMessage(text);
    }

    private String randomMessage(String name) {
        switch (this.randomIndex) {
            case 1:
                this.randomIndex = 2;
                return "L " + name;
            case 2:
                this.randomIndex = 3;
                return "gg " + name;
            case 3:
                this.randomIndex = 4;
                return "gg ac user " + name;
            default:
                this.randomIndex = 1;
                return "HAHAHAHAHHAHA " + name;
        }
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.pending.clear();
        this.lastSend = 0L;
    };

    @Override
    public void onEnable() {
        this.pending.clear();
        this.lastSend = 0L;
        this.randomIndex = 1;
    }

    @Override
    public void onDisable() {
        this.pending.clear();
    }
}
