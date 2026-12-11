package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;
import com.alan.clients.value.impl.SubMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S45PacketTitle;
import net.minecraft.network.play.server.c;

/**
 * AutoRegister，移植自 Augustus（对齐参考实现）：
 * 聊天包或标题里出现 /register、/reg 或 /login 提示时，延迟 Delay 毫秒后用配置密码发送对应命令。
 * 密码支持 Custom 或 Generated（sha256(用户名) 的 base64 前 12 位，与 Augustus 一致）。
 * 参考实现里 /reg 与标题包提示都会触发；旧版只认聊天里的 /register，本轮补齐。
 * 收包在 Netty 线程，只登记待发命令；真正 sendChatMessage 放到主线程 PreUpdate。
 * 私有密码模式（Private/Private2）依赖客户端账号哈希，未复刻（已在 Nova 记录）。
 */
@ModuleInfo(aliases = {"AutoRegister - Augustus"}, description = "自动注册/登录（移植自 Augustus）", category = Category.PLAYER)
public final class AutoRegisterAugustus extends Module {

    private final ModeValue passwordMode = new ModeValue("Password Mode", this)
            .add(new SubMode("Custom"))
            .add(new SubMode("Generated"))
            .setDefault("Custom");
    private final StringValue password = new StringValue("Password", this, "Hallo1337");
    private final NumberValue delay = new NumberValue("Delay", this, 700.0, 0.0, 4000.0, 50.0);
    private final BooleanValue autoRegister = new BooleanValue("Auto Register", this, true);
    private final BooleanValue autoLogin = new BooleanValue("Auto Login", this, true);
    // 本地聊天提示（对齐参考 PrintOnLogin/PrintOnRegister）；不回显密码，避免泄露
    private final BooleanValue printOnLogin = new BooleanValue("Print On Login", this, false);
    private final BooleanValue printOnRegister = new BooleanValue("Print On Register", this, false);

    private volatile String pending;
    private volatile long runAt;
    private String lastCommand;
    private long lastSentAt;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        String msg = this.extractText(event.getPacket());
        if (msg == null) {
            return;
        }
        String lower = msg.toLowerCase();
        boolean register = this.autoRegister.wo() && (lower.contains("/register") || lower.contains("/reg "));
        boolean login = this.autoLogin.wo() && lower.contains("/login");
        if (!register && !login) {
            return;
        }
        String pass = this.resolvePassword();
        if (pass == null || pass.isEmpty()) {
            return;
        }
        String command = register ? "/register " + pass + " " + pass : "/login " + pass;
        long now = System.currentTimeMillis();
        // lastCommand/lastSentAt/pending 在主线程(PreUpdate)读写，这里回主线程再判定与入队，避免与 Netty 线程竞态
        MainThreadUtil.run(() -> {
            if (command.equals(this.lastCommand) && now - this.lastSentAt < 2000L) {
                return;
            }
            if (command.equals(this.pending)) {
                return;
            }
            this.pending = command;
            this.runAt = now + this.delay.wo().longValue();
            if (register && this.printOnRegister.wo()) {
                ChatUtil.b("[AutoRegister] 正在注册（%d ms 后发送）", this.delay.wo().intValue());
            } else if (login && this.printOnLogin.wo()) {
                ChatUtil.b("[AutoRegister] 正在登录（%d ms 后发送）", this.delay.wo().intValue());
            }
        });
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        String command = this.pending;
        if (command != null && System.currentTimeMillis() >= this.runAt) {
            this.pending = null;
            this.lastCommand = command;
            this.lastSentAt = System.currentTimeMillis();
            aEg.thePlayer.sendChatMessage(command);
        }
    };

    private String extractText(Packet<?> packet) {
        if (packet instanceof c) {
            c chat = (c) packet;
            return chat.getChatComponent() == null ? null : chat.getChatComponent().getUnformattedText();
        }
        if (packet instanceof S45PacketTitle) {
            S45PacketTitle title = (S45PacketTitle) packet;
            return title.getMessage() == null ? null : title.getMessage().getUnformattedText();
        }
        return null;
    }

    private String resolvePassword() {
        if (!this.passwordMode.wo().getName().equals("Generated")) {
            return this.password.wo();
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(aEg.getSession().getUsername().getBytes(StandardCharsets.UTF_8));
            String encoded = Base64.getEncoder().encodeToString(hash);
            return encoded.length() > 12 ? encoded.substring(0, 12) : encoded;
        } catch (Exception exception) {
            return this.password.wo();
        }
    }

    @Override
    public void onEnable() {
        this.pending = null;
        this.runAt = 0L;
    }

    @Override
    public void onDisable() {
        this.pending = null;
        this.runAt = 0L;
    }
}
