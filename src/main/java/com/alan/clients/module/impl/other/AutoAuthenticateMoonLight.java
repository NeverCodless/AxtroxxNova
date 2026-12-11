package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;

/**
 * AutoAuthenticate，移植自 MoonLight：
 * 收到 /login、/register 提示后按延迟自动发送密码，登录服/盗版服挂机用。
 * MoonLight 在包事件里直接发聊天，这里包事件只记录命令（Netty 线程），
 * 发送放到主线程 PreUpdate，避免跨线程操作网络会话。
 */
@ModuleInfo(aliases = {"AutoAuthenticate - MoonLight"}, description = "自动登录/注册（移植自 MoonLight）", category = Category.PLAYER)
public final class AutoAuthenticateMoonLight extends Module {

    private final StringValue password = new StringValue("Password", this, "12341234");
    private final NumberValue delay = new NumberValue("Delay", this, 1000.0, 100.0, 5000.0, 100.0);

    // 网络线程写入，主线程消费
    private volatile String pendingCommand;
    private volatile long runAt;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        // 此 jar 的聊天包是混淆名 c，S02PacketChat 不存在
        if (!(event.getPacket() instanceof net.minecraft.network.play.server.c)
                || ((net.minecraft.network.play.server.c) (event.getPacket())).getChatComponent() == null) {
            return;
        }
        String pass = this.password.wo();
        if (pass == null || pass.trim().isEmpty()) {
            return;
        }
        String msg = ((net.minecraft.network.play.server.c) (event.getPacket())).getChatComponent().getUnformattedText();
        if (msg == null) {
            return;
        }
        msg = msg.toLowerCase();
        // 提示里出现几次密码占位符就重复几次密码（/register <pass> <pass>）。
        // 原版把 password 和 pass 都数一遍，会把一个 password 数成两次；这里优先数完整词。
        int count = countMatches(msg, "password");
        if (count == 0) {
            // 按完整词匹配 pass，避免 "pass verification"/"bypass" 之类误触发
            count = countWord(msg, "pass");
        }
        if (count == 0) {
            return;
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < count; i++) {
            builder.append(pass.trim()).append(' ');
        }
        String args = builder.toString().trim();
        if (msg.contains("/register ") || msg.contains("/reg ")) {
            this.schedule("/register " + args);
        } else if (msg.contains("/login ")) {
            this.schedule("/login " + args);
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        String command = this.pendingCommand;
        if (command != null && System.currentTimeMillis() >= this.runAt) {
            this.pendingCommand = null;
            aEg.thePlayer.sendChatMessage(command);
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    @Override
    public void onEnable() {
        this.reset();
    }

    @Override
    public void onDisable() {
        this.reset();
    }

    private void schedule(String command) {
        this.runAt = System.currentTimeMillis() + this.delay.wo().longValue();
        this.pendingCommand = command;
    }

    private void reset() {
        this.pendingCommand = null;
        this.runAt = 0L;
    }

    private static int countWord(String text, String word) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("\\b" + word + "\\b").matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private static int countMatches(String text, String word) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(word, index)) != -1) {
            count++;
            index += word.length();
        }
        return count;
    }
}