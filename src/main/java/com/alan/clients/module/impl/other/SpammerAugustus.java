package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.math.MathUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.BoundsNumberValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.StringValue;
import com.alan.clients.value.impl.SubMode;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.gui.GuiGameOver;

/**
 * Spammer，移植自 Augustus：
 * 按随机 tick 间隔轮换发送多条消息，支持 #player（随机在线玩家名）与 #random（随机后缀）占位符；
 * Random Mode 决定 #random 的内容（随机数字 / 随机字母数字）。
 * 参考的 DynamicSettingList 动态消息列表在 Nova 值系统无等价物，改为固定条数的消息列表（Message 1..N）；
 * 参考的客户端内置命令屏蔽（Aqua/IRC/Reply/msg）与 shuffleMode 联动依赖其命令管理器，这里只屏蔽以 "/" 开头的内容。
 */
@ModuleInfo(aliases = {"Spammer - Augustus"}, description = "随机刷屏（移植自 Augustus）", category = Category.PLAYER)
public final class SpammerAugustus extends Module {

    private static final String ALPHANUMERIC = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    private final BoundsNumberValue tickDelay = new BoundsNumberValue("Tick Delay", this, 20.0, 40.0, 0.0, 200.0, 1.0);
    private final ModeValue randomMode = new ModeValue("Random Mode", this)
            .add(new SubMode("RandomNumbers")).add(new SubMode("RandomAlphanumeric"))
            .setDefault("RandomAlphanumeric");
    private final BooleanValue stopIfAlone = new BooleanValue("Stop If Alone", this, true);
    private final BooleanValue inInventory = new BooleanValue("In Inventory", this, false);
    private final StringValue message1 = new StringValue("Message 1", this, "meow");
    private final StringValue message2 = new StringValue("Message 2", this, "meow meow");
    private final StringValue message3 = new StringValue("Message 3", this, "meow meow meow");

    private int tickCounter;
    private int currentDelay;
    private int messageIndex;
    private final List<String> usedNames = new ArrayList<>();

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        this.tickCounter++;
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.thePlayer.isDead
                || aEg.currentScreen instanceof GuiGameOver || aEg.thePlayer.ticksExisted <= 10) {
            return;
        }
        if (!this.inInventory.wo() && aEg.currentScreen != null) {
            return;
        }
        if (this.tickCounter <= this.currentDelay) {
            return;
        }
        if (this.stopIfAlone.wo() && this.isAlone()) {
            return;
        }
        this.tickCounter = 0;
        this.currentDelay = this.randomDelay();
        this.sendNextMessage();
    };

    private int randomDelay() {
        return (int) MathUtil.l(this.tickDelay.wo().doubleValue(), this.tickDelay.wA().doubleValue());
    }

    private void sendNextMessage() {
        List<String> messages = this.messages();
        if (messages.isEmpty()) {
            return;
        }
        String raw = messages.get(this.messageIndex % messages.size());
        this.messageIndex++;
        String text = raw;
        if (text.contains("#random")) {
            text = text.replace("#random", this.randomSuffix());
        }
        if (text.contains("#player")) {
            text = text.replace("#player", this.pickRandomPlayerName());
        }
        if (text.startsWith("/")) {
            // 参考会屏蔽客户端内置命令，这里保守地不发送以 "/" 开头的指令
            return;
        }
        aEg.thePlayer.sendChatMessage(text);
    }

    private List<String> messages() {
        List<String> list = new ArrayList<>(3);
        this.addIfSet(list, this.message1.wo());
        this.addIfSet(list, this.message2.wo());
        this.addIfSet(list, this.message3.wo());
        return list;
    }

    private void addIfSet(List<String> list, String value) {
        if (value != null && !value.isEmpty()) {
            list.add(value);
        }
    }

    private String randomSuffix() {
        if ("RandomNumbers".equals(this.randomMode.wo().getName())) {
            long value = ThreadLocalRandom.current().nextLong(1_000_000_000L, 100_000_000_000_000L);
            return Long.toString(value);
        }
        int length = ThreadLocalRandom.current().nextInt(8, 16);
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHANUMERIC.charAt(ThreadLocalRandom.current().nextInt(ALPHANUMERIC.length())));
        }
        return sb.toString();
    }

    private String pickRandomPlayerName() {
        if (aEg.getNetHandler() == null) {
            return "";
        }
        List<String> names = new ArrayList<>();
        for (NetworkPlayerInfo info : aEg.getNetHandler().getPlayerInfoMap()) {
            if (info != null && info.getGameProfile() != null && info.getGameProfile().getName() != null) {
                names.add(info.getGameProfile().getName());
            }
        }
        if (names.isEmpty()) {
            return "";
        }
        // 优先挑没用过的名字，用过一轮再回退到全列表
        List<String> fresh = new ArrayList<>();
        for (String name : names) {
            if (!this.usedNames.contains(name)) {
                fresh.add(name);
            }
        }
        String picked;
        if (!fresh.isEmpty()) {
            picked = fresh.get(ThreadLocalRandom.current().nextInt(fresh.size()));
        } else {
            picked = names.get(ThreadLocalRandom.current().nextInt(names.size()));
            this.usedNames.clear();
        }
        this.usedNames.add(picked);
        return picked;
    }

    private boolean isAlone() {
        if (aEg.getNetHandler() == null) {
            return true;
        }
        int others = 0;
        for (NetworkPlayerInfo info : aEg.getNetHandler().getPlayerInfoMap()) {
            if (info != null && info.getGameProfile() != null) {
                String name = info.getGameProfile().getName();
                if (name != null && !name.equalsIgnoreCase(aEg.getSession().getUsername())) {
                    others++;
                }
            }
        }
        return others == 0;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.tickCounter = 0;
        this.currentDelay = this.randomDelay();
        this.messageIndex = 0;
        this.usedNames.clear();
    };

    @Override
    public void onEnable() {
        this.tickCounter = 0;
        this.currentDelay = this.randomDelay();
        this.messageIndex = 0;
        this.usedNames.clear();
    }

    @Override
    public void onDisable() {
        this.tickCounter = 0;
        this.usedNames.clear();
    }
}
